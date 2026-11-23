---
title: "feat: list state and state holder"
type: feat
date: 2026-11-23
---

## feat: list state and state holder - Standard

## Overview

Model the recipe list screen as a closed set of states, `Loading`, `Success` and `Error`, held by
`MainScreenViewModel`. The ViewModel combines the stored recipes, the favourites-only setting and
`GetCookbookStatsUseCase` into one read-only `StateFlow` built with `stateIn`. It accepts three
events: refresh, toggle favourite and change the filter. It imports no UI type.

Toggling a favourite needs a write the domain does not have yet, so this plan also adds
`RecipeRepository.setFavourite`. `RecipeDao.setFavourite` already exists and is tested.

## Problem Statement / Motivation

Today `MainScreenViewModel` only maps the stored recipes to `Success(recipes)` or
`Error(Throwable)`. Nothing triggers `refresh()`, so a fresh install shows an empty list. Nothing
reads the favourites-only setting or the stats, and there is no way to favourite a recipe. The
repository, the setting and the use case were each built by an earlier plan (see References) and
left unwired. This plan wires them into the one state the list screen will render.

## Decisions

Made by the user during planning:

| Decision | Choice |
|---|---|
| Where the favourites-only filter runs | In the ViewModel, in memory, over the full list. The full list is already observed for the stats, so there is no new DAO query. Stats always cover the whole cookbook. |
| A refresh fails while recipes are stored | `Success`, and the failure stays silent. `Error` is only for a failure with nothing stored. |
| The favourite write | `RecipeRepository.setFavourite(id: RecipeId, isFavourite: Boolean)`. `onToggleFavourite(recipe)` passes `!recipe.isFavourite`. |
| Unexpected storage exceptions (corrupt database, failed write) | Mapped to an error state. They do not crash the app. |
| Whether a refresh is running | `Success` carries `isRefreshing`, so a later pull-to-refresh can show and stop its spinner. |
| Recipes and stats out of step | Accepted. The use case keeps its own subscription, so `favouriteCount` can lag the list by one frame after a toggle. |
| Name of the content state | `Success`, as `AGENTS.md` names it. |

Defaults adopted from the codebase and the reviews (review these):

| Default | Reason |
|---|---|
| `Error` carries a UI-side `enum class RecipesError { OFFLINE, SERVER_ERROR, BAD_DATA, STORAGE }`, mapped from `DataError` with an exhaustive `when`. | `DataError` cannot express a storage failure, and the repository's contract keeps storage failures as exceptions. A UI enum keeps the state typed and leaves the domain unchanged. The screen plan needs different copy for offline and for a server error. |
| A read failure of any combined upstream is caught with the Flow `.catch` operator on the combined flow, giving `Error(STORAGE)`. | `.catch` only sees upstream failures and does not swallow the collector's cancellation. |
| The repository translates storage failures into `RecipeStorageException` (`domain/model`), by catching `androidx.sqlite.SQLiteException` and `IOException` around its database calls. The ViewModel catches only `RecipeStorageException`, so programming bugs still crash. With recipes stored, a refresh failure stays silent (`Success`). With nothing stored, it shows `Error(STORAGE)`. | No blanket catch and no shared `CoroutineExceptionHandler`. The data layer knows its own exception types, and the ViewModel knows only the domain one. The alternative, returning storage failures as `DataResult`, changes the domain contract, so it stays out of this plan. |
| `onFavouritesOnlyChange` catches `IOException` only. The state stays as stored. | `SettingsRepository.setFavouritesOnly` documents `IOException`. The setting flow drives the switch, so it snaps back on its own. |
| `init` calls a private `launchRefresh()` directly. `onRefresh()` returns early while the status is `Running`, and otherwise calls `launchRefresh()`. | If `init` called `onRefresh()`, its guard would block the first load, because the status starts as `Running`. The check and the status update in `onRefresh()` run together on the main thread, so no `Mutex` is needed. |
| A new ViewModel (also after process death) refreshes again. | The filter survives because it is persisted. |
| `MainScreen.kt` gets the smallest change that compiles. The `Success` branch renders `state.recipes`. The `Error` branch drops `state.throwable.message` and shows a new `R.string.recipes_error`. | Redesigning the screen is a separate plan. `MainScreenTest` targets the internal `MainScreen(recipes)` overload, so it is unaffected. |

## Proposed Solution

### The state

New file `ui/main/MainScreenUiState.kt`:

```kotlin
sealed interface MainScreenUiState {
  data object Loading : MainScreenUiState
  data class Success(
    val recipes: List<Recipe>,       // already filtered
    val stats: CookbookStats,        // whole cookbook
    val favouritesOnly: Boolean,
    val isRefreshing: Boolean,
  ) : MainScreenUiState
  data class Error(val error: RecipesError) : MainScreenUiState
}

enum class RecipesError { OFFLINE, SERVER_ERROR, BAD_DATA, STORAGE }
```

### How the state is derived

The ViewModel holds a private `MutableStateFlow<RefreshStatus>`, where `RefreshStatus` is a private
sealed interface: `Running`, `Idle`, `Failed(error: RecipesError)`. It starts as `Running`.
`combine(recipeRepository.recipes, settingsRepository.favouritesOnly, getCookbookStats(), status)`
maps as follows. "Stored" is the unfiltered list:

| Stored list | Status | State |
|---|---|---|
| empty | `Running` | `Loading` |
| empty | `Failed(e)` | `Error(e)` |
| empty | `Idle` | `Success(emptyList(), stats, favouritesOnly, isRefreshing = false)` (the server has no recipes) |
| not empty | any | `Success(filtered, stats, favouritesOnly, isRefreshing = status == Running)` |

`filtered` is `stored` when `favouritesOnly` is false, otherwise `stored.filter { it.isFavourite }`.
The combined flow then goes through `.catch { emit(Error(STORAGE)) }` and
`.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Loading)`.

### The events

| Function | Does |
|---|---|
| `onRefresh()` | If the status is `Running`, it returns. Otherwise it calls `launchRefresh()`. |
| `launchRefresh()` (private, also called from `init`) | Sets `Running`, then launches `refresh()`. `Success` gives `Idle`, `Failure(e)` gives `Failed(e.toRecipesError())`, and a thrown `RecipeStorageException` gives `Failed(STORAGE)`. |
| `onToggleFavourite(recipe: Recipe)` | Launches `recipeRepository.setFavourite(recipe.id, !recipe.isFavourite)`, catching `RecipeStorageException` and doing nothing else. Room re-emits on success, and the list and stats update. A failure does not change the refresh status. |
| `onFavouritesOnlyChange(favouritesOnly: Boolean)` | Launches `settingsRepository.setFavouritesOnly(favouritesOnly)`, catching `IOException`. |

Constructor: `@Inject constructor(recipeRepository: RecipeRepository, settingsRepository: SettingsRepository, getCookbookStats: GetCookbookStatsUseCase)`.
Hilt already provides all three, and `FakeRepositoryModule` replaces both repositories in
`androidTest`. `viewModelScope` uses `SupervisorJob() + Dispatchers.Main.immediate`, so a handler on
a direct `launch` receives that child's exception.

## Technical Considerations

- **Architecture:** this follows AGENTS.md rules 2 and 3: one `StateFlow`, a sealed `UiState`, events as functions, and only repository interfaces from `domain/repository`. The ViewModel imports `androidx.lifecycle` and `kotlinx.coroutines` only, with no Compose, `android.*` or `Context`.
- **Main safety:** `DefaultRecipeRepository.setFavourite` runs in `withContext(ioDispatcher)`, like `refresh()`. The ViewModel never picks a dispatcher.
- **Performance:** the list is filtered in memory on every emission. The cookbook holds tens of recipes, and stats already need the full list.
- **Security:** none. No new input crosses a trust boundary.
- **Known limits:**
  - On an empty database, `Success(empty)` can show for one frame between `refresh()` returning and Room re-emitting.
  - Stats can lag the list by one frame after a toggle.
  - Two quick taps on the same row both send the same value, so the second is lost.
  - A storage *read* error (`.catch`) ends the upstream. `stateIn` keeps showing `Error(STORAGE)` until every subscriber has been gone for 5 s and a new one arrives: a rotation does not recover it, and neither does `onRefresh()`.

## Implementation Phases

### Phase 1: Favourite write in the repository

- **Status:** Done
- **Scope:** Add `setFavourite(id: RecipeId, isFavourite: Boolean)` to `RecipeRepository`, implement it in `DefaultRecipeRepository` (on `ioDispatcher`, mapping `RecipeId` to `Long`), make `FakeRecipeDao.setFavourite` real, and extend the shared fakes with the hooks phase 2 needs. Tests go first.
- **Files touched:** `app/src/main/kotlin/com/example/cookbook/domain/repository/RecipeRepository.kt`, `app/src/main/kotlin/com/example/cookbook/data/repository/DefaultRecipeRepository.kt`, `app/src/test/kotlin/com/example/cookbook/data/local/FakeRecipeDao.kt`, `app/src/test/kotlin/com/example/cookbook/data/repository/DefaultRecipeRepositoryTest.kt`, `app/src/sharedTest/kotlin/com/example/cookbook/domain/repository/FakeRecipeRepository.kt`, `app/src/sharedTest/kotlin/com/example/cookbook/domain/repository/FakeSettingsRepository.kt`
- **Acceptance criteria:** `DefaultRecipeRepositoryTest.setFavourite_marksStoredRecipeAsFavourite` and `setFavourite_clearsTheFlag` pass, and the existing tests still pass.
- **Validation:** `./gradlew assembleDebug testDebugUnitTest`

Fake hooks, each documented in the fake's KDoc and off by default:

- `FakeRecipeRepository`:
  - `setFavourite` updates the stored list.
  - `refreshGate: CompletableDeferred<Unit>?`: when set, `refresh()` suspends until it completes.
  - `recipesAfterRefresh: List<Recipe>?`: when set, a successful `refresh()` stores it.
  - `refreshFailure: Throwable?`: `refresh()` throws it. `refreshResult` is a `DataResult` and cannot carry a thrown exception.
  - The existing `recipesFailure` and `refreshResult` stay.
- `FakeSettingsRepository`: `writeFailure: IOException?`. When set, `setFavouritesOnly` throws it and changes nothing.

### Phase 2: State, ViewModel and tests

- **Status:** Done
- **Scope:** Add `MainScreenUiState` and `RecipesError` in their own file, then rewrite `MainScreenViewModel` as described above. Update `MainScreen.kt` and `strings.xml` just enough to compile. Tests go first.
- **Files touched:** `app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenUiState.kt` (new), `app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenViewModel.kt`, `app/src/main/kotlin/com/example/cookbook/ui/main/MainScreen.kt`, `app/src/main/res/values/strings.xml`, `app/src/test/kotlin/com/example/cookbook/ui/main/MainScreenViewModelTest.kt`
- **Acceptance criteria:** every test in the table below passes, and neither the ViewModel nor the state file imports a UI type.
- **Validation:** `./gradlew assembleDebug testDebugUnitTest lint compileDebugAndroidTestKotlin`

## Tests

In `MainScreenViewModelTest`, using `runTest` and `MainDispatcherRule` (an `UnconfinedTestDispatcher`,
so the `init` launch runs eagerly). Each test collects `uiState` in `backgroundScope` with the
existing `collectInBackground` helper. A test that needs `Loading` sets `refreshGate` before it
creates the ViewModel. Fixtures: `pasta = sampleRecipe(1, "Pasta", isFavourite = true)` and `soup =
sampleRecipe(2, "Soup")`. The first three rows are the user's "done when".

| Test | Setup | Expected |
|---|---|---|
| `storedRecipes_afterLoading_showSuccess` | recipes `[pasta, soup]`, refresh succeeds | `Success([pasta, soup], CookbookStats(2, 1, 35.0), favouritesOnly = false, isRefreshing = false)` |
| `emptyStore_whenFirstRefreshFails_showsError` | no recipes, `refreshResult = Failure(OFFLINE)` | `Error(OFFLINE)` |
| `favouritesOnly_narrowsTheListButNotTheStats` | `[pasta, soup]`, then `onFavouritesOnlyChange(true)` | `Success([pasta], stats.totalRecipes == 2, favouritesOnly = true)` |
| `uiState_beforeCollection_isLoading` | any | `Loading` (renamed from today's `uiState_initiallyLoading`) |
| `emptyStore_whenFirstRefreshWritesRecipes_showsLoadingThenSuccess` | gate, `recipesAfterRefresh = [pasta]` | `Loading`. After the gate completes, `Success([pasta], …)` |
| `emptyServer_showsEmptySuccess` | no recipes, refresh succeeds | `Success([], CookbookStats(0, 0, 0.0), …)` |
| `storedRecipes_whenRefreshFails_staySuccess` | `[pasta]`, `Failure(SERVER_ERROR)` | `Success([pasta], …, isRefreshing = false)` |
| `storedRecipes_whileRefreshRuns_areRefreshing` | `[pasta]`, gate (the refresh from `init` is held) | `Success(…, isRefreshing = true)` |
| `refresh_afterError_retries` | `Failure(OFFLINE)`, then `refreshResult = Success`, `recipesAfterRefresh = [pasta]`, `onRefresh()` | `Success([pasta], …)` |
| `toggleFavourite_whileFiltered_removesTheRecipe` | `[pasta, soup]`, settings `true`, `onToggleFavourite(pasta)` | `Success([], stats.favouriteCount == 0, …)` |
| `filterChange_whenWriteFails_keepsTheState` | settings `writeFailure = IOException()`, `onFavouritesOnlyChange(true)` | no crash, state unchanged, `favouritesOnly = false`. A no-op would also pass, but `favouritesOnly_narrowsTheListButNotTheStats` proves the call is made. |
| `toggleFavourite_whenWriteFails_keepsTheRecipes` | `[pasta, soup]`, `setFavouriteFailure = RecipeStorageException(...)`, `onToggleFavourite(soup)` | no crash, `Success([pasta, soup], …, isRefreshing = false)` |
| `onRefresh_whileRunning_doesNotStartAnotherRefresh` | gate (the refresh from `init` is held), `onRefresh()` | `refreshCalls == 1` |
| `recipesReadFails_showsStorageError` | `recipesFailure = RecipeStorageException(...)` | `Error(STORAGE)` (the `.catch` path) |
| `emptyStore_whenRefreshThrows_showsStorageError` | `refreshFailure = RecipeStorageException(...)` | `Error(STORAGE)` (the `launchRefresh` path) |

`DefaultRecipeRepositoryTest`:

| Test | Expected |
|---|---|
| `setFavourite_marksStoredRecipeAsFavourite` | after `setFavourite(id, true)`, `recipes` emits it with `isFavourite = true` |
| `setFavourite_clearsTheFlag` | after setting `true` then `false`, it emits `isFavourite = false` |
| `setFavourite_unknownId_changesNothing` | one stored recipe, `setFavourite` with an unknown id, flag unchanged |
| `setFavourite_whenWriteFails_throwsRecipeStorageException` | `writeFailure = SQLiteException`, `setFavourite` throws `RecipeStorageException` |
| `refresh_whenDatabaseWriteFails_throwsRecipeStorageException` | `writeFailure = SQLiteException`, `refresh` throws `RecipeStorageException` |
| `recipes_whenReadFails_throwsRecipeStorageException` | `readFailure = IOException`, the flow throws `RecipeStorageException` |

## Success Criteria

```success-criteria
GOAL: MainScreenViewModel exposes one read-only StateFlow<MainScreenUiState> (Loading, Success with recipes, stats, filter and refreshing, Error with a typed reason), built with stateIn from the recipe repository, the favourites-only setting and GetCookbookStatsUseCase, and handles refresh, toggle favourite and filter change, covered by JVM tests on the fakes.

SUCCESS CRITERIA:
- The app builds, unit tests pass, lint is clean, and the androidTest sources compile against the new ViewModel | verify: ./gradlew assembleDebug testDebugUnitTest lint compileDebugAndroidTestKotlin
- Content after loading: stored recipes give Success with recipes, stats and the filter | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.ui.main.MainScreenViewModelTest.storedRecipes_afterLoading_showSuccess"
- Error when the first load fails with nothing stored | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.ui.main.MainScreenViewModelTest.emptyStore_whenFirstRefreshFails_showsError"
- The filter changes the list, and the stats keep covering the whole cookbook | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.ui.main.MainScreenViewModelTest.favouritesOnly_narrowsTheListButNotTheStats"
- Refresh and toggle favourite are tested, with a fake that succeeds and one that fails | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.ui.main.MainScreenViewModelTest.refresh_afterError_retries" --tests "com.example.cookbook.ui.main.MainScreenViewModelTest.toggleFavourite_whileFiltered_removesTheRecipe" --tests "com.example.cookbook.ui.main.MainScreenViewModelTest.emptyStore_whenRefreshThrows_showsStorageError" --tests "com.example.cookbook.ui.main.MainScreenViewModelTest.recipesReadFails_showsStorageError"
- The repository's favourite write is tested | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.data.repository.DefaultRecipeRepositoryTest.setFavourite_marksStoredRecipeAsFavourite" --tests "com.example.cookbook.data.repository.DefaultRecipeRepositoryTest.setFavourite_clearsTheFlag"
- The state holder and its state import no UI type and take no Context | verify: ! grep -nE "^import (androidx\.compose|android\.|androidx\.navigation3|androidx\.hilt\.lifecycle\.viewmodel\.compose)|\bContext\b" app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenViewModel.kt app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenUiState.kt
- The state is a sealed interface with the three states AGENTS.md names, in its own file | verify: grep -q "sealed interface MainScreenUiState" app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenUiState.kt && grep -q "data object Loading" app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenUiState.kt && grep -q "data class Success" app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenUiState.kt && grep -q "data class Error" app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenUiState.kt
- The ViewModel exposes one read-only StateFlow built with stateIn and WhileSubscribed(5_000), and no Mutable flow that is not private | verify: grep -q "val uiState: StateFlow<MainScreenUiState>" app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenViewModel.kt && grep -q "stateIn(" app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenViewModel.kt && grep -qE "WhileSubscribed\(5_?000\)" app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenViewModel.kt && ! grep -nE '^\s*(public |internal )?(val|var) .*Mutable' app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenViewModel.kt
- The three events are ViewModel functions | verify: grep -q "fun onRefresh()" app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenViewModel.kt && grep -q "fun onToggleFavourite(" app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenViewModel.kt && grep -q "fun onFavouritesOnlyChange(" app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenViewModel.kt
- No blanket try/catch and no isLoading or hasError flags | verify: ! grep -nE "catch \(\w+: *(kotlin\.)?(Exception|Throwable)\)|runCatching|isLoading|hasError" app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenViewModel.kt app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenUiState.kt
- The repository interface gains setFavourite with the RecipeId value class | verify: grep -q "suspend fun setFavourite(id: RecipeId, isFavourite: Boolean)" app/src/main/kotlin/com/example/cookbook/domain/repository/RecipeRepository.kt
- No mocking library and no Room schema change, tracked or new | verify: ! grep -riE "mockito|mockk" gradle/libs.versions.toml app/build.gradle.kts && git diff --quiet main -- app/schemas && test -z "$(git status --porcelain -- app/schemas)"
- On a device, the existing UI tests still pass with the new ViewModel | verify: manual 1. Start an emulator or connect a device. 2. Run `./gradlew connectedDebugAndroidTest`. 3. Confirm `MainActivityWithFakesTest` and `MainScreenTest` pass. 4. Write the result in the build notes.

NON-GOALS:
- Redesigning the list screen: the stats header, the filter switch, favourite buttons, pull-to-refresh, empty-state copy and an error retry button. `MainScreen.kt` only changes enough to compile
- Showing a refresh failure when recipes are stored (no snackbar, no one-shot event)
- Telling the user that a filter or favourite write failed
- Recovering from a storage read error without a new subscription
- Debouncing rapid double taps on a favourite
- Splitting MainScreen into route and stateless screen (AGENTS.md rule 1), which belongs to the screen plan
- Any DAO, schema or migration change

VERIFICATION COMMAND: ./gradlew assembleDebug testDebugUnitTest lint compileDebugAndroidTestKotlin && ! grep -nE "^import (androidx\.compose|android\.|androidx\.navigation3|androidx\.hilt\.lifecycle\.viewmodel\.compose)|\bContext\b" app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenViewModel.kt app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenUiState.kt && grep -q "sealed interface MainScreenUiState" app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenUiState.kt && grep -q "data object Loading" app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenUiState.kt && grep -q "data class Success" app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenUiState.kt && grep -q "data class Error" app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenUiState.kt && grep -q "val uiState: StateFlow<MainScreenUiState>" app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenViewModel.kt && grep -q "stateIn(" app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenViewModel.kt && grep -qE "WhileSubscribed\(5_?000\)" app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenViewModel.kt && ! grep -nE '^\s*(public |internal )?(val|var) .*Mutable' app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenViewModel.kt && grep -q "fun onRefresh()" app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenViewModel.kt && grep -q "fun onToggleFavourite(" app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenViewModel.kt && grep -q "fun onFavouritesOnlyChange(" app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenViewModel.kt && ! grep -nE "catch \(\w+: *(kotlin\.)?(Exception|Throwable)\)|runCatching|isLoading|hasError" app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenViewModel.kt app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenUiState.kt && grep -q "suspend fun setFavourite(id: RecipeId, isFavourite: Boolean)" app/src/main/kotlin/com/example/cookbook/domain/repository/RecipeRepository.kt && ! grep -riE "mockito|mockk" gradle/libs.versions.toml app/build.gradle.kts && git diff --quiet main -- app/schemas && test -z "$(git status --porcelain -- app/schemas)"
```

## Success Metrics

The next plan, the list screen, can render every case from `MainScreenUiState` with no ViewModel
change.

## Dependencies & Risks

- **`MainActivityWithFakesTest`:** the ViewModel now also injects `SettingsRepository` and the use case. `FakeRepositoryModule` already provides both repositories, and the use case has an `@Inject` constructor. `compileDebugAndroidTestKotlin` checks the test graph, and the manual device run checks the rest.
- **Changing the shared fakes:** they are used by the unit tests, the androidTest tests and `GetCookbookStatsUseCaseTest`. The new hooks default to "off", so existing tests are unaffected.
- **The narrow exception:** see the Decisions table. The ViewModel catches `RecipeStorageException` only. If review rejects the repository translating storage failures, the fallback is for the repository to return them as `DataResult`, which would be its own plan.

## Plan review notes

Applied: a private `launchRefresh()` so `init` cannot be blocked by the guard, one shared handler
instead of two, the handler documented as a deliberate exception, stronger `Mutable` and schema
checks, 17 ViewModel tests cut to 13, fewer fake hooks, the `MainScreen.kt` error branch named, and
the recovery limit spelled out. Scope check: no split. It is one state holder plus the one
repository write it needs.

Not applied:

- **Splitting `RefreshStatus` into two flows.** A single sealed status keeps the derivation table to one input.
- **`Error` carrying no reason.** The screen plan needs offline and server errors told apart, and the done-when test asserts the reason.
- **Call counters on the fakes.** The success-path tests prove the calls are made.

## References & Research

- Project rules: `AGENTS.md` (architecture rules 2, 3 and 4; coroutines; testing)
- Current ViewModel: `app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenViewModel.kt:15`
- Current screen and its `when`: `app/src/main/kotlin/com/example/cookbook/ui/main/MainScreen.kt:38`
- Repository contract: `app/src/main/kotlin/com/example/cookbook/domain/repository/RecipeRepository.kt:7`
- Setting contract: `app/src/main/kotlin/com/example/cookbook/domain/repository/SettingsRepository.kt:5`
- Stats use case: `app/src/main/kotlin/com/example/cookbook/domain/usecase/GetCookbookStatsUseCase.kt:15`
- DAO write and its tests: `app/src/main/kotlin/com/example/cookbook/data/local/RecipeDao.kt:57`, `app/src/androidTest/kotlin/com/example/cookbook/data/local/RecipeDaoTest.kt:79`
- Shared fakes: `app/src/sharedTest/kotlin/com/example/cookbook/domain/repository/`
- Sibling plans whose non-goals this plan picks up: `docs/plan/2026-11-17-feat-favourites-only-setting-plan.md`, `docs/plan/2026-11-17-feat-recipe-repository-refresh-plan.md`, `docs/plan/2026-11-18-feat-cookbook-stats-use-case-plan.md`, `docs/plan/2026-11-18-feat-wire-dependencies-plan.md`
- External research: skipped, because the local patterns and `AGENTS.md` cover everything this plan uses.
