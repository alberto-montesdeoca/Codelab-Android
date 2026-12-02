---
title: "feat: recipe list screen"
type: feat
date: 2026-11-23
---

## feat: recipe list screen - Standard

## Overview

Draw the recipe list from `MainScreenUiState`. A `RecipeListRoute` connects `MainScreenViewModel`
to a stateless `RecipeListScreen`. The screen renders all four states (Loading, Success with
recipes, Success with no recipes, and Error) and a header with the cookbook's statistics and a
favourites-only switch. Four previews render with sample data and no database. The placeholder
"Hello … !" rows and the dead "OK" button go.

## Problem Statement / Motivation

`MainScreen.kt` still shows placeholder rows and a button that does nothing, and its error branch
shows one generic string. The state holder from `feat: list state and state holder` already exposes
every state the screen needs, so the screen can now render them. Nothing in the UI reads the
statistics or the filter yet.

## Decisions

Made during planning:

| Decision | Choice |
|---|---|
| Split | `RecipeListRoute(modifier, viewModel = hiltViewModel())` collects `uiState` with `collectAsStateWithLifecycle()`. It passes the state and three function references to `RecipeListScreen(state, onRefresh, onToggleFavourite, onFavouritesOnlyChange, modifier)`. The screen takes the sealed state as its one value. |
| File and package | Stay in `ui/main`, beside the ViewModel and state. Renaming to `ui/recipelist` moves three files and changes no behaviour, so it is a separate plan. |
| Header | Always whole-cookbook figures from `CookbookStats`, labelled: "9 recipes", "2 favourites" (plural resources), and "35 min average". With no recipes, the average reads "No average yet". Shown in Success only. |
| Filter switch | In the header, as one `Row` with `Modifier.toggleable(role = Role.Switch)`, so the label and the switch share one 48dp target. Hidden when `totalRecipes == 0`. |
| Empty copy | `totalRecipes == 0` gives "No recipes yet." Otherwise `favouritesOnly && favouriteCount == 0` gives "No favourites yet. Turn off the favourites filter to see every recipe." Both come from fields `Success` already carries. |
| Error | The header and switch are hidden. Each `RecipesError` has its own copy, and a Retry button calls `onRefresh`. Retry needs no new state: `launchRefresh` already sets `Running`, which the screen shows as Loading. |
| Rows | Title in `bodyLarge`, then a subtitle "Italian · 35 min". A favourite `IconToggleButton` (48dp) calls `onToggleFavourite(recipe)`. Its icon has the content description "Favourite" and reports its checked state. Rows have no tap action and no image. |
| List keys | `items(recipes, key = { it.id.value })`. |
| Navigation | `Navigation.kt` calls `RecipeListRoute()`. The `onItemClick` parameter goes, because no detail destination exists yet and an unused callback is dead code. |
| Icons | Add `androidx.compose.material:material-icons-core` to `gradle/libs.versions.toml` with no version, since the Compose BOM manages it, and to `app/build.gradle.kts`. The catalog has no icon library today. Confirm `Icons.Filled.Favorite` and `Icons.Filled.FavoriteBorder` exist in the jar before use, as AGENTS.md requires. |
| Strings | Replace `recipes_error` with per-reason copy. Add the labels, the empty and loading copy, and plural resources for the counts. |

Defaults adopted from the flow review (review these):

| Default | Reason |
|---|---|
| The filter survives process death already, because `SettingsDataStore` persists it. | The flow review asked whether it resets. The list-state plan persists it, so no change is needed. |
| A hung refresh has no timeout here. | A data-layer concern for its own plan. Listed under Known limits. |
| A failed favourite write gives no feedback. | The list-state plan lists this as a non-goal: "Telling the user that a filter or favourite write failed". |
| Retry appears for all four reasons, each with its own copy. | Server and data failures say "try again later" and do not promise that a retry will work. |

## Proposed Solution

### Route

New file `ui/main/RecipeListRoute.kt`:

```kotlin
@Composable
fun RecipeListRoute(
  modifier: Modifier = Modifier,
  viewModel: MainScreenViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  RecipeListScreen(
    state = uiState,
    onRefresh = viewModel::onRefresh,
    onToggleFavourite = viewModel::onToggleFavourite,
    onFavouritesOnlyChange = viewModel::onFavouritesOnlyChange,
    modifier = modifier,
  )
}
```

### Screen

New file `ui/main/RecipeListScreen.kt` replaces `MainScreen.kt`, which is deleted. It is a public
stateless composable with the signature above. It keeps the existing `CenterAlignedTopAppBar` and
switches on `state` with an exhaustive `when`, with no `else` branch:

- `Loading`: a centred `CircularProgressIndicator`, with the content description "Loading recipes".
- `Success`: `RecipeListHeader`, then either the empty copy or a `LazyColumn` of `RecipeRow`s.
- `Error`: a centred message for its `RecipesError`, and a Retry `Button`.

Private helpers stay in the same file: `RecipeListHeader`, `RecipeRow`, `EmptyRecipesMessage`, and
`RecipesErrorMessage`. Each takes `modifier: Modifier = Modifier` and applies it to its root. The enum `RecipesError` is also matched exhaustively.

### Previews

Four `@Preview` functions in `RecipeListScreen.kt`, each wrapped in `CookbookTheme` with no-op
callbacks and sample data from `sampleRecipe`:

| Preview | State |
|---|---|
| `RecipeListLoadingPreview` | `Loading` |
| `RecipeListContentPreview` | `Success([pasta (favourite), soup], CookbookStats(2, 1, 35.0), favouritesOnly = false, isRefreshing = false)` |
| `RecipeListEmptyPreview` | `Success([], CookbookStats(0, 0, 0.0), favouritesOnly = false, isRefreshing = false)` |
| `RecipeListErrorPreview` | `Error(RecipesError.OFFLINE)` |

### Other files

- `ui/navigation/Navigation.kt`: `entry<Main> { RecipeListRoute() }`.
- `res/values/strings.xml`: replace `recipes_error`; add the strings listed in the Decisions table.
- `gradle/libs.versions.toml` and `app/build.gradle.kts`: the icons library.
- `app/src/androidTest/.../ui/main/RecipeListScreenTest.kt` replaces `MainScreenTest.kt`, which is deleted.
- `app/src/androidTest/.../ui/main/MainActivityWithFakesTest.kt`: its assertion moves from "Hello … !" to the title, and it gains the end-to-end filter test.

## Technical Considerations

- **Architecture:** AGENTS.md rules 1 and 5. The screen takes plain values and lambdas. It has no ViewModel, collects no flows and navigates nowhere. The route is the only composable that calls `hiltViewModel()`. The ViewModel and its state do not change.
- **Accessibility:** each icon has a content description. The favourite toggle and the switch are 48dp. The switch label sits in the same row, so large text wraps rather than clipping. Text uses `MaterialTheme.typography`, so it scales with the user's font size.
- **Performance:** `LazyColumn` items carry stable keys. The header reads figures the use case already computes.
- **Security:** none. No new input crosses a trust boundary.
- **Known limits:**
  - A refresh with no timeout keeps the Loading indicator on screen.
  - A failed favourite write is silent.
  - A storage read error stays `Error` until the subscriber goes away, as the list-state plan describes.
  - `averageMinutes` stays a raw `Double` in the domain. The screen rounds it with `roundToInt()`.

## Implementation

A single phase, so this plan has no Implementation Phases section. Order of work: write the tests
first, then the strings and the icons dependency, then `RecipeListScreen.kt` with its previews,
then `RecipeListRoute.kt`, then delete `MainScreen.kt` and update `Navigation.kt`.

## Tests

`RecipeListScreenTest` (androidTest, `createComposeRule` from `androidx.compose.ui.test.junit4.v2`,
on the stateless `RecipeListScreen` with sample data and no ViewModel):

| Test | Setup | Expected |
|---|---|---|
| `loading_showsProgressOnly` | `Loading` | node with content description "Loading recipes" exists, and no header text |
| `success_showsTitlesAndStatistics` | `[pasta, soup]`, `CookbookStats(2, 1, 35.0)` | "Pasta" and "Soup" are displayed, with "2 recipes", "1 favourite" and "35 min average" |
| `emptyCookbook_showsEmptyCopy` | `CookbookStats(0, 0, 0.0)` | "No recipes yet." is displayed, and no switch exists |
| `favouritesEmpty_showsFilterHint` | `favouritesOnly = true`, `favouriteCount = 0`, `totalRecipes = 2` | "No favourites yet. Turn off the favourites filter to see every recipe." is displayed |
| `error_retryCallsOnRefresh` | `Error(OFFLINE)` | the offline copy is displayed; clicking "Retry" calls `onRefresh` once |
| `favouritesSwitch_reportsNewValue` | filter off | clicking "Favourites only" calls `onFavouritesOnlyChange(true)` |
| `favouriteButton_reportsToggledRecipe` | `[pasta, soup]` | clicking the second node from `onAllNodes(hasContentDescription("Favourite"))`, which belongs to "Soup", calls `onToggleFavourite(soup)`. The list order is fixed, so index 1 is always the Soup row |

`MainActivityWithFakesTest` (androidTest, runs the real `MainActivity` on the fakes):

| Test | Expected |
|---|---|
| `recipesInFake_appearOnMainScreen` (updated) | "Sample1" and "Sample2" are displayed |
| `filterSwitch_hidesNonFavourites` (new) | with "Pasta" (favourite) and "Soup", clicking "Favourites only", then `waitUntilDoesNotExist(hasText("Soup"))`, leaves "Pasta" and "2 recipes" on screen. The write runs through DataStore, so the wait is required |

No unit test changes: the ViewModel and its state do not change. The state holder's unit tests stay as they are.

## Success Criteria

```success-criteria
GOAL: The recipe list screen renders every MainScreenUiState from a stateless RecipeListScreen, wired by RecipeListRoute to MainScreenViewModel, with a statistics header, a favourites-only switch, and four previews that need no database.

SUCCESS CRITERIA:
- The app builds, unit tests pass, lint is clean, and the androidTest sources compile | verify: ./gradlew assembleDebug testDebugUnitTest lint compileDebugAndroidTestKotlin
- The route collects state with collectAsStateWithLifecycle, and the screen takes no ViewModel and collects no flow | verify: grep -q "collectAsStateWithLifecycle" app/src/main/kotlin/com/example/cookbook/ui/main/RecipeListRoute.kt && ! grep -nE "ViewModel|collectAs|hiltViewModel" app/src/main/kotlin/com/example/cookbook/ui/main/RecipeListScreen.kt
- The list is a LazyColumn whose items have stable keys | verify: grep -q "LazyColumn" app/src/main/kotlin/com/example/cookbook/ui/main/RecipeListScreen.kt && grep -qE "key = \{ *it\.id\.value *\}" app/src/main/kotlin/com/example/cookbook/ui/main/RecipeListScreen.kt
- The screen file imports no data-layer or database type | verify: ! grep -nE "data\.local|Dao|Database|domain\.repository" app/src/main/kotlin/com/example/cookbook/ui/main/RecipeListScreen.kt
- The four previews render without a database: loading, content, empty and error | verify: manual 1. Load the android-cli skill and use it to render Compose previews. 2. Render RecipeListLoadingPreview, RecipeListContentPreview, RecipeListEmptyPreview and RecipeListErrorPreview from RecipeListScreen.kt. 3. Confirm each one draws with no exception, with no emulator database running and no network.
- The header shows total recipes, favourites and average minutes from CookbookStats, and the average reads "No average yet" for an empty cookbook | verify: ./gradlew connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.cookbook.ui.main.RecipeListScreenTest#success_showsTitlesAndStatistics,com.example.cookbook.ui.main.RecipeListScreenTest#emptyCookbook_showsEmptyCopy"
- Every state renders its copy, and the error's Retry calls onRefresh | verify: ./gradlew connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.cookbook.ui.main.RecipeListScreenTest#loading_showsProgressOnly,com.example.cookbook.ui.main.RecipeListScreenTest#favouritesEmpty_showsFilterHint,com.example.cookbook.ui.main.RecipeListScreenTest#error_retryCallsOnRefresh"
- The filter switch reports its new value, and it narrows the list end to end while the stats stay whole-cookbook | verify: ./gradlew connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.cookbook.ui.main.RecipeListScreenTest#favouritesSwitch_reportsNewValue,com.example.cookbook.ui.main.MainActivityWithFakesTest#filterSwitch_hidesNonFavourites"
- The favourite button reports the toggled recipe | verify: ./gradlew connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.cookbook.ui.main.RecipeListScreenTest#favouriteButton_reportsToggledRecipe"
- The placeholder rows, the dead button and the old files are gone | verify: ! grep -rnE "Greeting|Hello \\$|recipes_error" app/src/main/kotlin app/src/main/res && test ! -f app/src/main/kotlin/com/example/cookbook/ui/main/MainScreen.kt && test ! -f app/src/androidTest/kotlin/com/example/cookbook/ui/main/MainScreenTest.kt
- The icons library comes from the version catalog, and no mocking library or schema change is added | verify: grep -q "material-icons-core" gradle/libs.versions.toml && grep -q "material.icons.core" app/build.gradle.kts && ! grep -riE "mockito|mockk" gradle/libs.versions.toml app/build.gradle.kts && test -z "$(git status --porcelain -- app/schemas)"

NON-GOALS:
- Pull-to-refresh and a refresh button outside the error state
- Recipe detail navigation, row tap, and `onItemClick`
- Recipe images
- Feedback for a failed favourite write
- A timeout for a hung refresh, and a "last updated" cue
- Any change to MainScreenViewModel, MainScreenUiState or the repositories
- Renaming the feature package to `ui/recipelist`
- Recovering from a storage read error without a new subscription
```

VERIFICATION COMMAND: ./gradlew assembleDebug testDebugUnitTest lint compileDebugAndroidTestKotlin && grep -q "collectAsStateWithLifecycle" app/src/main/kotlin/com/example/cookbook/ui/main/RecipeListRoute.kt && ! grep -nE "ViewModel|collectAs|hiltViewModel" app/src/main/kotlin/com/example/cookbook/ui/main/RecipeListScreen.kt && grep -q "LazyColumn" app/src/main/kotlin/com/example/cookbook/ui/main/RecipeListScreen.kt && grep -qE "key = \{ *it\.id\.value *\}" app/src/main/kotlin/com/example/cookbook/ui/main/RecipeListScreen.kt && ! grep -rnE "Greeting|Hello \\$|recipes_error" app/src/main/kotlin app/src/main/res && test ! -f app/src/main/kotlin/com/example/cookbook/ui/main/MainScreen.kt && grep -q "material-icons-core" gradle/libs.versions.toml && grep -q "material.icons.core" app/build.gradle.kts

## Success Metrics

The four previews render with no database. Every UI test passes on a booted emulator. The header
and the switch work on the device with the fakes.

## Dependencies & Risks

- **Emulator:** the connected tests need a booted device. Start one with `android emulator start <name>`.
- **Previews:** if the android CLI cannot render Compose previews, the grep and compile checks still hold, and the manual criterion stays open with the reason recorded.
- **Test changes:** `MainActivityWithFakesTest` depends on the list showing titles directly, so it changes with the screen.

## Plan review notes

Scope check: no split. About 550 to 650 lines across 3 new files and about 5 modified ones, in
the presentation layer only. The icons dependency and the Navigation, strings and activity-test
edits follow from deleting `MainScreen.kt`, so a split would leave dead code or a broken build in
between. Keep it as one PR and one phase.

Simplicity findings applied: dropped the refreshing bar, merged two screen tests, dropped the
exact preview-count check (the manual render criterion covers it), dropped the Checkbox icon
fallback, and fixed the `key` grep, which checked `recipe.id.value` against `it.id.value` in the
code and would have failed on correct code.

Simplicity findings not applied: cutting the end-to-end filter test (the user approved that
criterion), per-reason error copy (the flow review asked for it), and removing the Defaults table
(it records how the flow gaps were resolved).

VGV findings applied: the connected-test commands now pass the runner argument
`-Pandroid.testInstrumentationRunnerArguments.class=…#method`, because `--tests` belongs to Gradle
`Test` tasks and fails on `connectedDebugAndroidTest`. The favourite-button test selects its node by
index, since every row's icon shares one content description. The filter test waits for "Soup" to
disappear before asserting, since the write runs through DataStore. The helpers take a `modifier`
parameter, and the error type is an enum. The list key was already aligned with its grep.

Not applied: the Checkbox fallback is already gone, and the icon jar check stays as a step in the
Decisions table.

## References & Research

- Current placeholder screen: `app/src/main/kotlin/com/example/cookbook/ui/main/MainScreen.kt`
- ViewModel (unchanged): `app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenViewModel.kt`
- State (unchanged): `app/src/main/kotlin/com/example/cookbook/ui/main/MainScreenUiState.kt`
- Only caller of the screen: `app/src/main/kotlin/com/example/cookbook/ui/navigation/Navigation.kt`
- Sample data for previews: `app/src/main/kotlin/com/example/cookbook/domain/model/SampleRecipe.kt`
- Activity test: `app/src/androidTest/kotlin/com/example/cookbook/ui/main/MainActivityWithFakesTest.kt`
- Prior plan: `docs/plan/2026-11-23-feat-list-state-holder-plan.md`
- Project rules: `AGENTS.md` (architecture rules 1 and 5, testing, accessibility)
- External research: skipped. The Compose APIs are standard, and the local patterns cover the rest.
