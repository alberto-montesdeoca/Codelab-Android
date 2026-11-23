---
title: "feat: recipe detail and list-detail navigation"
type: feat
date: 2026-11-23
---

## feat: recipe detail and list-detail navigation - Standard

## Overview

Tapping a recipe opens a detail screen with its ingredients and steps. Destinations are typed,
serializable `NavKey`s on a back stack held as saveable state, and one `NavDisplay` in
`ui/navigation` decides what opens. Screens only report the selection through callbacks. On
compact and medium windows the detail covers the list, and Back returns to the same scroll
position. On expanded windows (tablet, unfolded foldable, desktop) a Material
`ListDetailSceneStrategy` shows the list and the detail side by side.

## Problem Statement / Motivation

The list shows titles but nothing opens: rows have no tap action, and `Navigation.kt` holds a
single `Main` key. The database already stores ingredients and steps in order, yet no repository
call or screen reads them. Users cannot see how to cook a recipe.

## Decisions

Made during planning:

| Decision | Choice |
|---|---|
| Wide layout | Two-pane list-detail on expanded windows through Navigation 3 Scenes (user choice). Add `androidx.compose.material3.adaptive:adaptive-navigation3` with no version: Compose BOM 2026.09.00 pins it at 1.3.0, the latest stable, and its POM's `navigation3-ui` 1.0.0 resolves up to our 1.2.1. Android's adaptive guidance requires the `SceneStrategy` approach, not `ListDetailPaneScaffold`. |
| Keys | `ui/navigation/NavigationKeys.kt`: `@Serializable data object RecipeListKey : NavKey` (renames `Main`) and `@Serializable data class RecipeDetailKey(val recipeId: Long) : NavKey`. The key stores the id's serialized form; `Navigation.kt` wraps it as `RecipeId(key.recipeId)` before handing it to a route, so the domain model gets no serialization annotation. The `Key` suffix avoids a clash with the domain `RecipeDetail`. |
| Back stack | `rememberNavBackStack(RecipeListKey)`, so it survives rotation and process death. Only `ui/navigation` reads or writes it. |
| One place decides | `Navigation.kt` holds `internal fun MutableList<NavKey>.openRecipe(id: RecipeId)`. It replaces a detail key at the top with the new one. Back from any detail therefore lands on the list, and a double tap never stacks two details: tapping the open recipe removes and re-adds an equal key in one event, which leaves the same list. Unit-tested on a plain `mutableListOf`. |
| Entry decorators | `rememberSaveableStateHolderNavEntryDecorator()` then `rememberViewModelStoreNavEntryDecorator()`. Passing `entryDecorators` replaces NavDisplay's default list, so both are listed, saveable first as the docs require. The first keeps the list's `rememberSaveable` state while the detail covers it; the second gives each `RecipeDetailKey` its own ViewModel. |
| Scene strategy | `val directive = remember(info) { calculatePaneScaffoldDirective(info) }` with `info = currentWindowAdaptiveInfoV2()` (the V1 function is deprecated in 1.3.0). Pass it to `rememberListDetailSceneStrategy(backNavigationBehavior = BackNavigationBehavior.PopUntilCurrentDestinationChange, directive = directive)`. The default `PopUntilScaffoldValueChange` disables Back in two-pane, because `[List]` and `[List, Detail]` give equal scaffold values, so Back would close the app. `@OptIn(ExperimentalMaterial3AdaptiveApi::class)` is required. |
| Back arrow | `val isTwoPane by rememberUpdatedState(directive.maxHorizontalPartitions > 1)`, from the same directive the strategy reads. It must be state: `rememberDecoratedNavEntries` caches entries with `remember(backStack.toList())`, so a plain `Boolean` captured by the detail entry would keep its creation-time value after a resize. `RecipeDetailRoute(onBack: (() -> Unit)?)` gets `null` in two-pane, as the adaptive guidance forbids a back arrow on a detail pane beside its list. The screen draws the arrow only when `onBack` is non-null. System Back always pops the top key. Medium widths (600–840dp) get one partition, so they are single-pane with an arrow. |
| Detail placeholder | `ListDetailSceneStrategy.listPane(detailPlaceholder = { RecipeDetailPlaceholder() })`: "Select a recipe to see its ingredients and steps." Visible only in two-pane. |
| Scroll position | Hoist `rememberLazyGridState()` to the top of `RecipeListScreen`, above `when (state)`. The saved index then restores even when the first frame after process death is `Loading`. Rows keep `key = { it.id.value }`. |
| Row tap | `RecipeListScreen(onRecipeClick: (RecipeId) -> Unit)`. The row's text column gets `Modifier.clickable(role = Role.Button, onClickLabel = "Open recipe")`; the favourite toggle stays a separate 48dp target that TalkBack reaches on its own. |
| Domain model | `domain/model/RecipeDetail.kt`: `data class RecipeDetail(val recipe: Recipe, val ingredients: List<String>, val steps: List<String>)`. `sampleRecipeDetail()` joins `sampleRecipe()` in `SampleRecipe.kt`. |
| Repository | `RecipeRepository.recipeDetail(id: RecipeId): Flow<RecipeDetail?>`. `null` means no stored recipe has that id. A failed read throws `RecipeStorageException`, as `recipes` does. |
| Detail read | `recipeDao.observeById(id.value).map { row -> row?.let { RecipeDetail(it.toDomain(), recipeDao.ingredientsFor(id.value).map { it.text }, recipeDao.stepsFor(id.value).map { it.text }) } }.catch { throw storageFailure(it) }`. It reuses the existing ordered suspend queries, so the DAO and the schema stay unchanged. Every write that touches lines also writes the `recipes` row in the same transaction (`saveServerRecipes` upserts it, `insertUserRecipe` inserts it, `delete` cascades), so `observeById` re-emits after each one and the lines are read after the commit. Room 3's `createFlow` does not drop repeated rows, so the `ON CONFLICT DO UPDATE` alone triggers the re-emit. Record this invariant in the method's KDoc; `RecipeDaoTest.observeById_reEmitsAfterServerSaveRewritesSteps` proves it on real Room. |
| Detail ViewModel | `@HiltViewModel(assistedFactory = RecipeDetailViewModel.Factory::class)` with `@AssistedInject constructor(@Assisted recipeId: Long, repository: RecipeRepository)`. The assisted parameter is a `Long` because Kotlin makes a constructor with a value-class parameter private plus a synthetic one, and mangles a factory method that takes one; Dagger handles neither. The ViewModel wraps the id into `RecipeId` at once. The route calls `hiltViewModel<RecipeDetailViewModel, RecipeDetailViewModel.Factory>(creationCallback = { it.create(recipeId.value) })`. |
| Detail state | `sealed interface RecipeDetailUiState { Loading; Success(detail: RecipeDetail); Error(error: RecipeDetailError) }` with `enum class RecipeDetailError { NOT_FOUND, STORAGE }`. The state follows the database live, so a refresh or a deletion shows up in an open detail. |
| Detail layout | `Scaffold` with a `TopAppBar` titled with the recipe, then a `LazyColumn`: a summary line ("Italian · 35 min · 4 servings"), an "Ingredients" heading, one item per ingredient, a "Steps" heading, and numbered steps ("1. Boil the water"). Items keyed `"ingredient-$index"` and `"step-$index"`. Headings carry `semantics { heading() }`. |
| Package | New `ui/detail/` with `RecipeDetailRoute.kt`, `RecipeDetailScreen.kt` (screen, placeholder, previews), `RecipeDetailViewModel.kt` and `RecipeDetailUiState.kt`. The list stays in `ui/main`. |

Defaults adopted from the flow review:

| Default | Reason |
|---|---|
| In two-pane, Back from `[List, Detail]` clears the detail and shows the placeholder; a second Back closes the app. | System Back pops one key, as on compact. Requires `PopUntilCurrentDestinationChange` (see Scene strategy). |
| NOT_FOUND shows a message. The compact back arrow or, in two-pane, the list beside it is the way out. | An automatic pop would make a restored stale key vanish without explanation. |
| The list ViewModel becomes entry-scoped. Its `init` refresh still runs once, because the list entry never leaves the stack and resizing keeps entry ViewModel stores. | The ViewModel-store decorator keys stores by entry content key, not by scene. |

## Proposed Solution

### Navigation (`ui/navigation/Navigation.kt`)

```kotlin
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun MainNavigation(modifier: Modifier = Modifier) {
  val backStack = rememberNavBackStack(RecipeListKey)
  val windowInfo = currentWindowAdaptiveInfoV2()
  val directive = remember(windowInfo) { calculatePaneScaffoldDirective(windowInfo) }
  val listDetail = rememberListDetailSceneStrategy<NavKey>(
    backNavigationBehavior = BackNavigationBehavior.PopUntilCurrentDestinationChange,
    directive = directive,
  )
  val isTwoPane by rememberUpdatedState(directive.maxHorizontalPartitions > 1)

  NavDisplay(
    backStack = backStack,
    modifier = modifier,
    onBack = { backStack.removeLastOrNull() },
    entryDecorators = listOf(
      rememberSaveableStateHolderNavEntryDecorator(),
      rememberViewModelStoreNavEntryDecorator(),
    ),
    sceneStrategies = listOf(listDetail),
    entryProvider = entryProvider {
      entry<RecipeListKey>(
        metadata = ListDetailSceneStrategy.listPane(detailPlaceholder = { RecipeDetailPlaceholder() }),
      ) {
        RecipeListRoute(onRecipeClick = { id -> backStack.openRecipe(id) })
      }
      entry<RecipeDetailKey>(metadata = ListDetailSceneStrategy.detailPane()) { key ->
        RecipeDetailRoute(
          recipeId = RecipeId(key.recipeId),
          onBack = if (isTwoPane) null else { { backStack.removeLastOrNull() } },
        )
      }
    },
  )
}

internal fun MutableList<NavKey>.openRecipe(id: RecipeId) {
  if (lastOrNull() is RecipeDetailKey) removeAt(lastIndex)
  add(RecipeDetailKey(id.value))
}
```

An independent check against the 1.3.0 sources and `android docs` confirmed these names:
`rememberListDetailSceneStrategy` (with `backNavigationBehavior` and `directive`),
`ListDetailSceneStrategy.listPane(detailPlaceholder)` and `detailPane()`,
`BackNavigationBehavior.PopUntilCurrentDestinationChange` (in
`androidx.compose.material3.adaptive.navigation`), `calculatePaneScaffoldDirective`,
`currentWindowAdaptiveInfoV2`, and `PaneScaffoldDirective.maxHorizontalPartitions`.

### Data

- `DefaultRecipeRepository.recipeDetail(id)` as in the Decisions table.
- `FakeRecipeDao` (test): two settable maps, `ingredientTexts` and `stepTexts` keyed by recipe id, that `ingredientsFor` and `stepsFor` return as entities. The four line writes stay stubs, and the KDoc keeps saying ordering and invalidation belong to the real DAO tests.
- `RecipeDaoTest` (androidTest): `observeById_reEmitsAfterServerSaveRewritesSteps` on in-memory Room with the bundled driver.
- `FakeRecipeRepository` (sharedTest): `recipeDetail(id)` maps the stored list to the matching recipe plus lines set by `setDetailLines(id, ingredients, steps)`. A new `recipeDetailFailure` makes it throw.

### Detail UI

- `RecipeDetailViewModel`: `repository.recipeDetail(id).map { it?.let(::Success) ?: Error(NOT_FOUND) }.catch { if (it !is RecipeStorageException) throw it; emit(Error(STORAGE)) }.stateIn(viewModelScope, WhileSubscribed(5_000), Loading)`. No event functions.
- `RecipeDetailRoute(recipeId, onBack, modifier, viewModel = hiltViewModel(...))` collects with `collectAsStateWithLifecycle()`.
- `RecipeDetailScreen(state, onBack: (() -> Unit)?, modifier)` is stateless. Loading shows a progress indicator labelled "Loading recipe". Errors show "This recipe is no longer available." (NOT_FOUND) or "This recipe could not be read from this device." (STORAGE).
- `RecipeDetailPlaceholder(modifier)` lives in the same file.
- Previews: loading, content, not found, storage error, placeholder.

### List changes

- `RecipeListScreen`: `onRecipeClick` parameter, hoisted grid state, clickable text column.
- `RecipeListRoute(onRecipeClick, modifier, viewModel)` passes it through.
- Previews and `RecipeListScreenScreenshotTest` pass `onRecipeClick = {}`. Their images do not change.

### Other files

- `gradle/libs.versions.toml`: `androidx-compose-material3-adaptive-navigation3 = { group = "androidx.compose.material3.adaptive", name = "adaptive-navigation3" }`, BOM-managed like the other Compose libraries. `app/build.gradle.kts`: `implementation(libs.androidx.compose.material3.adaptive.navigation3)`.
- `res/values/strings.xml`: `open_recipe`, `back`, `ingredients`, `steps`, `loading_recipe`, `error_recipe_not_found`, `error_recipe_storage`, `select_recipe`, `step_number` ("%1$d. %2$s"), and a `servings` plural.

## Technical Considerations

- **Architecture:** AGENTS.md rules 1, 2, 3 and 5. No screen or route receives the back stack; `Navigation.kt` owns it and turns callbacks into key changes. The detail ViewModel exposes one `StateFlow` of a sealed state and talks only to `RecipeRepository`. Room stays the source of truth; the detail never calls the network.
- **State restoration:** the back stack serializes through `rememberNavBackStack`. A single-pane scene composes only the top entry; the saveable decorator keeps the list's grid state under its content key until the entry is popped, and the ViewModel-store decorator keeps its last `Success`, so returning shows content at the old position on the first frame. In two-pane the list stays composed, so its scroll never resets.
- **Adaptive:** compact and medium widths show one pane; expanded widths show list and detail. Resizing or unfolding moves between the two without losing the back stack, because the scene strategy reads the same back stack.
- **Accessibility:** "Open recipe" click label with `Role.Button`, a "Back" content description on the arrow, headings for the two sections, step numbers written in the text so TalkBack reads them, and 48dp targets. In two-pane, focus moves to the detail pane after a selection through the directive's default `shouldAutoFocusCurrentDestination = true`. Text uses `MaterialTheme.typography` and string resources.
- **Performance:** one observed query plus two small reads per emission of an open detail. Lazy items carry stable keys.
- **Security:** none. No new input crosses a trust boundary. The detail key carries a local id only.
- **Known limits:** the list does not highlight the open recipe in two-pane; a storage error on the detail has no retry; there is no recipe image, since the project has no image loader; a future write that changes lines without touching the `recipes` row would not refresh an open detail (the KDoc invariant guards this).

## Implementation Phases

### Phase 1: Recipe detail data

- **Status:** Done
- **Scope:** Add the `RecipeDetail` model, `RecipeRepository.recipeDetail`, and the fakes that support it. No UI, DAO or schema change.
- **Files touched:** `app/src/main/kotlin/com/example/cookbook/domain/model/RecipeDetail.kt`, `app/src/main/kotlin/com/example/cookbook/domain/model/SampleRecipe.kt`, `app/src/main/kotlin/com/example/cookbook/domain/repository/RecipeRepository.kt`, `app/src/main/kotlin/com/example/cookbook/data/repository/DefaultRecipeRepository.kt`, `app/src/test/kotlin/com/example/cookbook/data/local/FakeRecipeDao.kt`, `app/src/sharedTest/kotlin/com/example/cookbook/domain/repository/FakeRecipeRepository.kt`, `app/src/test/kotlin/com/example/cookbook/data/repository/DefaultRecipeRepositoryTest.kt`, `app/src/androidTest/kotlin/com/example/cookbook/data/local/RecipeDaoTest.kt`
- **Acceptance criteria:** the repository emits a recipe with its lines, emits `null` for an unknown id, and throws `RecipeStorageException` on a failed read; on real Room, `observeById` re-emits after a server save that rewrites the steps.
- **Validation:** `./gradlew testDebugUnitTest --tests "com.example.cookbook.data.repository.DefaultRecipeRepositoryTest" && ./gradlew compileDebugAndroidTestKotlin`

### Phase 2: Detail screen

- **Status:** Done
- **Scope:** Add `ui/detail` (state, ViewModel, route, stateless screen, placeholder, previews), its strings, and its tests. Not yet reachable from the app.
- **Files touched:** `app/src/main/kotlin/com/example/cookbook/ui/detail/RecipeDetailUiState.kt`, `app/src/main/kotlin/com/example/cookbook/ui/detail/RecipeDetailViewModel.kt`, `app/src/main/kotlin/com/example/cookbook/ui/detail/RecipeDetailRoute.kt`, `app/src/main/kotlin/com/example/cookbook/ui/detail/RecipeDetailScreen.kt`, `app/src/main/res/values/strings.xml`, `app/src/test/kotlin/com/example/cookbook/ui/detail/RecipeDetailViewModelTest.kt`, `app/src/androidTest/kotlin/com/example/cookbook/ui/detail/RecipeDetailScreenTest.kt`, `app/src/screenshotTest/kotlin/com/example/cookbook/ui/detail/RecipeDetailScreenScreenshotTest.kt`
- **Acceptance criteria:** the ViewModel maps stored, missing, deleted-while-open and failing recipes to the right state; the screen shows loading, ingredients and steps, both error copies, and the arrow only with `onBack`.
- **Validation:** `./gradlew testDebugUnitTest --tests "com.example.cookbook.ui.detail.RecipeDetailViewModelTest" && ./gradlew compileDebugAndroidTestKotlin compileDebugScreenshotTestKotlin`

### Phase 3: Navigation and list-detail

- **Status:** Done
- **Scope:** Add the adaptive dependency, the typed keys, `openRecipe`, the decorators and the scene strategy; make rows clickable and hoist the grid state; add the end-to-end tests.
- **Files touched:** `gradle/libs.versions.toml`, `app/build.gradle.kts`, `app/src/main/kotlin/com/example/cookbook/ui/navigation/NavigationKeys.kt`, `app/src/main/kotlin/com/example/cookbook/ui/navigation/Navigation.kt`, `app/src/main/kotlin/com/example/cookbook/ui/main/RecipeListScreen.kt`, `app/src/main/kotlin/com/example/cookbook/ui/main/RecipeListRoute.kt`, `app/src/main/res/values/strings.xml`, `app/src/test/kotlin/com/example/cookbook/ui/navigation/OpenRecipeTest.kt`, `app/src/androidTest/kotlin/com/example/cookbook/ui/main/RecipeListScreenTest.kt`, `app/src/androidTest/kotlin/com/example/cookbook/ui/main/MainActivityWithFakesTest.kt`, `app/src/screenshotTest/kotlin/com/example/cookbook/ui/main/RecipeListScreenScreenshotTest.kt`
- **Acceptance criteria:** tapping a recipe opens its detail; Back returns to the same scroll position; the detail survives activity recreation; on an expanded window the placeholder, the arrow-less detail and Back-clears-detail all hold; no file outside `ui/navigation` names the back stack.
- **Validation:** `./gradlew assembleDebug testDebugUnitTest lint && ./gradlew connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.cookbook.ui.main.MainActivityWithFakesTest"`

## Tests

Unit tests (`app/src/test`, `runTest`, `MainDispatcherRule`, collect in `backgroundScope`):

| Class | Test | Expected |
|---|---|---|
| `DefaultRecipeRepositoryTest` | `recipeDetail_carriesRecipeAndOrderedLines` | a stored recipe with two ingredients and two steps maps to `RecipeDetail` with both lists |
| | `recipeDetail_unknownId_emitsNull` | `null` |
| | `recipeDetail_readFailure_throwsStorageException` | `SQLiteException` on read surfaces as `RecipeStorageException` |
| `RecipeDetailViewModelTest` | `storedRecipe_isSuccess` | `Success(detail)` with the fake's lines |
| | `unknownRecipe_isNotFound` | `Error(NOT_FOUND)` |
| | `recipeDeletedWhileOpen_becomesNotFound` | `setRecipes(emptyList())` after `Success` gives `Error(NOT_FOUND)` |
| | `storageFailure_isStorageError` | `recipeDetailFailure = RecipeStorageException(...)` gives `Error(STORAGE)` |
| `OpenRecipeTest` | `fromList_pushesDetail` | `[List]` → `[List, Detail(1)]` |
| | `fromDetail_replacesDetail` | `[List, Detail(1)]` → `[List, Detail(2)]` |
| | `sameRecipe_leavesOneDetail` | `[List, Detail(1)]` stays `[List, Detail(1)]` |

Instrumented tests (`app/src/androidTest`):

| Class | Test | Expected |
|---|---|---|
| `RecipeDaoTest` | `observeById_reEmitsAfterServerSaveRewritesSteps` | collecting `observeById`, then `saveServerRecipes` with the same recipe and new steps, yields a second emission, after which `stepsFor` returns the new steps |
| `RecipeDetailScreenTest` | `loading_showsProgressIndicator` | node with content description "Loading recipe" |
| | `success_showsIngredientsAndSteps` | both headings, "spaghetti" and "1. Boil the water" displayed |
| | `backArrow_callsOnBack` | clicking "Back" calls `onBack` once |
| | `nullOnBack_hidesBackArrow` | no node with content description "Back" |
| | `notFound_showsMessage` | "This recipe is no longer available." displayed |
| | `storageError_showsMessage` | "This recipe could not be read from this device." displayed |
| `RecipeListScreenTest` | `clickingRecipe_reportsItsId` | clicking "Soup" calls `onRecipeClick(RecipeId(2))` |
| `MainActivityWithFakesTest` | `selectingRecipe_opensDetail` | clicking "Pasta" shows its ingredient lines |
| | `back_restoresScrollPosition` | with 30 recipes, scroll the grid to "Recipe 25", open it, `Espresso.pressBack()`: "Recipe 25" is displayed and the "30 recipes" header is not |
| | `openDetail_survivesRecreate` | after `activityRule.scenario.recreate()` the detail still shows (proves the key serializes) |
| | `expandedWindow_showsPlaceholderThenDetailWithoutArrow` | `composeTestRule.runOnUiThread { composeTestRule.activity.setContent { DeviceConfigurationOverride(DeviceConfigurationOverride.WindowSize(windowSize)) { CookbookTheme { MainNavigation() } } } }`, then `waitForIdle()`, with `windowSize` a `mutableStateOf(DpSize(1200.dp, 800.dp))`: the placeholder shows; after clicking "Pasta" its lines and "Pasta" in the list both show, and no "Back" node exists |
| | `expandedWindow_backClearsDetail` | same setup; open "Pasta", `Espresso.pressBack()`: the placeholder returns and the activity is still running |
| | `resizeWithDetailOpen_showsBackArrow` | same setup; open "Pasta", set `windowSize` to `DpSize(400.dp, 800.dp)`: the detail fills the window and a "Back" node exists |

`DeviceConfigurationOverride.WindowSize` (ui-test 1.12.1) overrides `LocalWindowInfo`, which
`currentWindowAdaptiveInfoV2` reads. If the build shows the override does not drive the
directive, drop the three window-size tests and keep the manual criterion as the gate.

Screenshot tests (`app/src/screenshotTest`): `RecipeDetailScreenScreenshotTest` with content at
400×800dp, content at font scale 1.5, not found, and the placeholder. List references stay
unchanged.

## Success Criteria

```success-criteria
GOAL: Selecting a recipe opens a detail screen with its ingredients and steps through typed Navigation 3 keys owned by one NavDisplay, single-pane on compact and medium windows and list-detail on expanded ones, with Back restoring the list's scroll position.

SUCCESS CRITERIA:
- The app builds, unit tests pass, lint is clean, and the androidTest and screenshotTest sources compile | verify: ./gradlew assembleDebug testDebugUnitTest lint compileDebugAndroidTestKotlin compileDebugScreenshotTestKotlin
- No screen, route or ViewModel holds the navigation object: only ui/navigation names the back stack | verify: ! grep -rnE "NavBackStack|rememberNavBackStack|backStack|NavKey" app/src/main/kotlin/com/example/cookbook/ui --include='*.kt' --exclude-dir=navigation
- Destinations are serializable NavKeys | verify: grep -qE "@Serializable data object RecipeListKey : NavKey" app/src/main/kotlin/com/example/cookbook/ui/navigation/NavigationKeys.kt && grep -qE "@Serializable data class RecipeDetailKey\(val recipeId: Long\) : NavKey" app/src/main/kotlin/com/example/cookbook/ui/navigation/NavigationKeys.kt
- One function decides what opens: a new recipe replaces an open detail, and the same recipe leaves one detail | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.ui.navigation.OpenRecipeTest"
- The repository reads a recipe with its ingredients and steps, emits null for an unknown id, and wraps read failures | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.data.repository.DefaultRecipeRepositoryTest"
- On real Room, an open recipe re-emits when a server save rewrites its steps | verify: ./gradlew connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.cookbook.data.local.RecipeDaoTest#observeById_reEmitsAfterServerSaveRewritesSteps"
- The detail ViewModel maps stored, missing, deleted-while-open and failing recipes to Success, NOT_FOUND and STORAGE | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.ui.detail.RecipeDetailViewModelTest"
- The stateless detail screen renders every state and shows the back arrow only with onBack; a list row reports its id | verify: ./gradlew connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.cookbook.ui.detail.RecipeDetailScreenTest,com.example.cookbook.ui.main.RecipeListScreenTest"
- Selecting a recipe opens its detail, Back returns to the same scroll position, an open detail survives activity recreation, on an expanded window the placeholder, the arrow-less detail and Back-clears-detail hold, and shrinking the window brings the arrow back | verify: ./gradlew connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.cookbook.ui.main.MainActivityWithFakesTest"
- The list screenshots are unchanged and the new detail screenshots match reviewed references | verify: manual 1. Run ./gradlew updateDebugScreenshotTestDefaultTestSuite and review each new RecipeDetailScreenScreenshotTest image. 2. Run ./gradlew testDebugScreenshotTestDefaultTestSuite and confirm it passes. 3. Confirm git status shows only new files under app/src/screenshotTestDefaultDebug/reference/ and no change to the RecipeListScreen references.
- On a real expanded window the two panes, the placeholder, the arrow-less detail, Back and resizing behave as planned | verify: manual 1. Start a tablet or resizable emulator with android emulator start <name> and install the debug build. 2. Confirm the list fills the left pane and "Select a recipe to see its ingredients and steps." fills the right. 3. Tap a recipe: its detail fills the right pane with no back arrow, and the list keeps its scroll position. 4. Tap another recipe: the detail switches. 5. Press Back once: the placeholder returns and the app stays open. 6. Resize to a phone width with a detail open: the detail fills the window and shows a back arrow; Back returns to the list at the same position.
- The adaptive library comes from the version catalog under the Compose BOM, and no mocking library or schema change is added | verify: grep -qE 'name = "adaptive-navigation3" *}' gradle/libs.versions.toml && grep -q "material3.adaptive.navigation3" app/build.gradle.kts && ! grep -riE "mockito|mockk" gradle/libs.versions.toml app/build.gradle.kts && git diff --quiet main...HEAD -- app/schemas && test -z "$(git status --porcelain -- app/schemas)"

NON-GOALS:
- Highlighting the open recipe in the list
- Editing, deleting or favouriting from the detail screen
- Recipe images
- Deep links into a recipe
- A retry action for a storage error on the detail
- An extra pane or a third destination
- Renaming `ui/main` to `ui/recipelist`
```

VERIFICATION COMMAND: ./gradlew assembleDebug testDebugUnitTest lint compileDebugAndroidTestKotlin compileDebugScreenshotTestKotlin && ! grep -rnE "NavBackStack|rememberNavBackStack|backStack|NavKey" app/src/main/kotlin/com/example/cookbook/ui --include='*.kt' --exclude-dir=navigation && grep -qE "@Serializable data object RecipeListKey : NavKey" app/src/main/kotlin/com/example/cookbook/ui/navigation/NavigationKeys.kt && grep -qE "@Serializable data class RecipeDetailKey\(val recipeId: Long\) : NavKey" app/src/main/kotlin/com/example/cookbook/ui/navigation/NavigationKeys.kt && grep -qE 'name = "adaptive-navigation3" *}' gradle/libs.versions.toml && grep -q "material3.adaptive.navigation3" app/build.gradle.kts && ! grep -riE "mockito|mockk" gradle/libs.versions.toml app/build.gradle.kts && git diff --quiet main...HEAD -- app/schemas && test -z "$(git status --porcelain -- app/schemas)" && ./gradlew connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.cookbook.data.local.RecipeDaoTest,com.example.cookbook.ui.detail.RecipeDetailScreenTest,com.example.cookbook.ui.main.RecipeListScreenTest,com.example.cookbook.ui.main.MainActivityWithFakesTest"

## Success Metrics

Every listed test passes on a booted compact emulator, and the manual checks pass on a tablet
emulator. Users reach a recipe's ingredients and steps in one tap.

## Dependencies & Risks

- **Emulator:** connected tests need a booted device; the manual two-pane check needs a tablet or resizable one.
- **Window-size override:** if `DeviceConfigurationOverride.WindowSize` does not drive the scene directive, the two expanded-window tests go and the manual check carries that criterion.
- **Experimental API:** `ListDetailSceneStrategy` and `BackNavigationBehavior` are `@ExperimentalMaterial3AdaptiveApi`; a future BOM may change them.
- **Detail read invariant:** the repository relies on line writes also touching the `recipes` row; see Known limits.

## Plan review notes

Scope check: the split agent estimates 1,100–1,400 lines across three layers and recommends three
PRs following the phases (data ~300, detail screen ~500, navigation ~350). Decision: keep one plan
with three Implementation Phases, shipped as one PR; every phase compiles and passes its tests.

Independent verification (android CLI skill, `android docs`, 1.3.0 sources) changed the plan:
Back in two-pane needs `PopUntilCurrentDestinationChange`, since the default would close the app;
`currentWindowAdaptiveInfoV2` replaces the deprecated V1; the opt-in is required; focus moves to
the detail by default; and `DeviceConfigurationOverride.WindowSize` makes expanded-window tests
possible.

VGV findings applied: quoted the `--include='*.kt'` glob (unquoted, zsh aborts the grep and `!`
turns the failure into a pass); the detail key stores a `Long`, so the domain needs no
serialization annotation; added loading and storage UI tests and previews; let the BOM pin
`adaptive-navigation3`.

Simplicity findings applied: dropped the two new DAO flows, their constants and DAO tests in
favour of `observeById` plus the existing ordered reads (the `recipes` row is written in every
line-changing transaction); dropped the empty-ingredients and empty-steps copy; trimmed the
detail screenshots from seven to four; pruned the Defaults table.

Simplicity findings not applied: removing the two-pane back-arrow logic (the adaptive guidance
forbids the arrow beside the list), cutting the placeholder (an empty pane looks broken and the
guidance recommends one), and cutting `clickingRecipe_reportsItsId` (the stateless screen test is
the fast base of the pyramid).

Technical re-review (`/plan-technical-review`):

- VGV, applied: `isTwoPane` is read through `rememberUpdatedState`, because Navigation 3 caches entries per back stack and a captured `Boolean` would go stale on resize (confirmed in `navigation3-runtime` 1.2.1 `DecoratedNavEntries.kt:125`); added a resize test; window-size tests call `setContent` on the UI thread; the schema check also compares against `main`, so it holds after the commit; the detail read passes `id.value` to the DAO.
- Simplicity, applied: `FakeRecipeDao` returns seeded lines instead of modelling six writes; the re-emit check moved from a fake-based unit test to `RecipeDaoTest` on real Room, where it can prove the invariant; `openRecipe` lost its same-recipe guard, since remove-then-add of an equal key leaves the same list; the Focus row folded into Accessibility.
- Simplicity, not applied: merging `selectingRecipe_opensDetail` into the scroll test (AGENTS.md: one reason to fail per test); cutting `recipeDeletedWhileOpen_becomesNotFound` (the only test that the state follows the database after `Success`); dropping the key grep (it checks the typed-destination requirement directly).

## References & Research

- Navigation today: `app/src/main/kotlin/com/example/cookbook/ui/navigation/Navigation.kt`, `NavigationKeys.kt`
- List screen and route: `app/src/main/kotlin/com/example/cookbook/ui/main/RecipeListScreen.kt`, `RecipeListRoute.kt`
- Existing detail queries: `app/src/main/kotlin/com/example/cookbook/data/local/RecipeDao.kt:30` (`observeById`, `ingredientsFor`, `stepsFor`)
- Repository pattern for storage errors: `app/src/main/kotlin/com/example/cookbook/data/repository/DefaultRecipeRepository.kt`
- Activity test on fakes: `app/src/androidTest/kotlin/com/example/cookbook/ui/main/MainActivityWithFakesTest.kt`
- Prior plan: `docs/plan/2026-11-23-feat-recipe-list-screen-plan.md`
- Official: Nav3 Material List-Detail recipe; Passing arguments to ViewModels (Hilt) recipe; NavEntry decorators guide (kb://android/guide/navigation/navigation-3/naventrydecorators); adaptive list-detail guide, "Pressing back might exit the app" (kb://android/develop/ui/compose/layouts/adaptive/list-detail); adaptive skill step 3.1 (kb://android/agents/skills/jetpack-compose/adaptive/skill)
- Sources checked: `adaptive-navigation3` 1.3.0 `ThreePaneScaffoldScene.kt` (`isBackEnabled = previousScaffoldValue != null`), `BackNavigationBehavior.kt`, `PaneScaffoldDirective.kt`; `navigation3-ui` 1.2.1; `hilt-lifecycle-viewmodel-compose` 1.4.0 `HiltViewModel.kt:57`; ui-test 1.12.1 `DeviceConfigurationOverride.android.kt`
- Project rules: `AGENTS.md`
