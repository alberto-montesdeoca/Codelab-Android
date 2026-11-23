---
title: "feat: new recipe form"
type: feat
date: 2026-11-23
---

## feat: new recipe form - Standard

## Overview

A "New recipe" button on the list opens a form with four fields: title, minutes, ingredients,
and optional steps. `ValidateRecipeUseCase` decides whether Save is enabled. A field shows its
error only after the user has typed in it; until then it shows a neutral hint. Each field asks
for the right keyboard, and minutes gets the number keyboard. Save writes the recipe to Room as a
user-created recipe. The form closes, and the list shows the new row with a "Yours" label. The
row survives a refresh and an app restart, because the server refresh never touches
user-created rows.

## Problem Statement / Motivation

Users can read and favourite server recipes but cannot add their own. The pieces exist but
nothing connects them: `RecipeDao.insertUserRecipe` stores a user recipe, the `created_by_user`
column marks it, and `ValidateRecipeUseCase` holds the rule. No repository call, screen or
navigation key reaches them. `Recipe` also drops `created_by_user`, so the list cannot mark a
recipe as the user's.

## Decisions

Made with the user during planning:

| Decision | Choice |
|---|---|
| Fields | Title, minutes, ingredients (all checked by the rule), plus optional steps. Cuisine and servings are not asked. |
| List input | Ingredients and steps are one multi-line field each, one item per line. Blank lines are dropped. |
| Per-field errors | `ValidateRecipeUseCase` gains `title(title: String)`, `minutes(totalMinutes: Int?)` and `ingredients(ingredients: List<String>)`, each returning `RecipeValidationResult` (`VALID` or that field's failure). `invoke` keeps its signature and order and is rewritten to compose the three checks, so the rule lives in one place. `minutes(null)` returns `MINUTES_OUT_OF_RANGE`. |
| Drafts survive process death | The four texts and three "edited" flags live in `SavedStateHandle.getMutableStateFlow`. |
| Untouched fields | Show neutral supporting text from the start: "Required" (title), "1 to 600" (minutes), "One per line, at least one" (ingredients), "One per line" (steps). After the first edit, the field's error replaces its hint while the rule fails. |
| Favourites-only filter | Saving leaves it as set. A new recipe is not a favourite, so with the filter on it is stored but hidden. The done checks run with the filter off. |
| Branch | Plan written on `main`, at the user's request. Base commit `23d0565`. |

Defaults adopted from the codebase and the reviews (review these):

| Default | Reason |
|---|---|
| **Form state.** `sealed interface NewRecipeUiState { Editing(form); Saving(form); SaveFailed(form); Saved(form) }`. `NewRecipeForm` holds the four texts, `titleError`, `minutesError` and `ingredientsError` (`RecipeValidationResult?`, `null` when hidden or valid) and `canSave: Boolean`. The initial `stateIn` value is `Editing(empty form)`. | AGENTS.md names `Loading`/`Success`/`Error`, but a form has nothing to load. The variants still follow the rule: one sealed, immutable state with no `isLoading` or `hasError` flags. `Saved` keeps the form, so the screen stays drawn during the exit animation. |
| **Events.** `onTitleChange(String)`, `onMinutesChange(String)`, `onIngredientsChange(String)`, `onStepsChange(String)` and `onSave()`. A change writes the text, sets the field's edited flag (steps has none), and moves a failed save back to editing. | The request asks for one event per field. |
| **"Typed" means changed.** The first value change sets the flag, and it stays set. The error then updates live. Focus alone marks nothing. | It is the literal reading of "after the user has typed". |
| **Save rule.** `canSave = minutes != null && validate(title, minutes, ingredientLines) == VALID`, where `minutes = minutesText.trim().toIntOrNull()`. | The domain rule decides, as requested. An unparsable or empty minutes text counts as out of range. |
| **`onSave` guard.** `onSave` reads `saveStatus.value` (it must be `Idle` or `Failed`) and recomputes the rule from the draft flows, not from `uiState`. It sets `Saving` synchronously, then launches the write. | `uiState` trails its sources through `combine`, so a guard on it lets a quick second tap insert twice. |
| **Line parsing.** `text.lines().map { it.trim() }.filter { it.isNotEmpty() }`. The same list feeds the rule and the save. | The rule then checks exactly what gets stored. `lines()` handles `\r\n`. |
| **Stored title** is `title.trim()`. The length check still reads the text as typed (unchanged domain rule). | The rule stays as tested. The list does not show stray spaces. |
| **Minutes input** is not filtered as the user types. Paste and hardware keys can enter any character; the rule then rejects the value. | A filter that drops characters hides the cause of an error. |
| **Domain input.** `domain/model/NewRecipe.kt`: `data class NewRecipe(val title: String, val totalMinutes: Int, val ingredients: List<String>, val steps: List<String>)`. `suspend fun RecipeRepository.addRecipe(recipe: NewRecipe)` returns `Unit`, is main-safe, and throws `RecipeStorageException` on a failed write. | One model per layer: the UI never sees `NewUserRecipe`. No caller needs the new id. |
| **Unasked fields.** The repository maps to `NewUserRecipe(cuisineName = "Other", difficulty = UNKNOWN, prepMinutes = totalMinutes, cookMinutes = 0, servings = 1, imageUrl = "", rating = 0.0)`. | `Recipe.totalMinutes` is prep plus cook, so the sum equals what the user typed. `Difficulty.UNKNOWN`'s KDoc widens to "or the user did not choose one". |
| **Cuisine.** `NewUserRecipe.cuisineId: Long` becomes `cuisineName: String`. `insertUserRecipe` resolves it inside its transaction with the existing `insertCuisineIfAbsent` and `cuisineIdByName`, trimming and falling back to "Other" like `saveServerRecipes`. | "Other" exists only after a server recipe with a blank cuisine. Resolving inside the transaction leaves no orphan cuisine on failure. No schema change. |
| **`Recipe.isMine: Boolean`** maps from `created_by_user` in `RecipeWithCuisine.toDomain()`. `sampleRecipe()` gains `isMine: Boolean = false`. | The list needs it to mark the row. |
| **"Yours" label.** A `Text` in `labelMedium` above the subtitle, inside the row's clickable column, shown only when `isMine`. TalkBack reads "Pasta, Yours, Other · 30 min". | Text, not colour alone, so it needs no content description. |
| **Entry point.** An `ExtendedFloatingActionButton` ("New recipe", decorative `Icons.Filled.Add`) in the list `Scaffold`'s FAB slot, in every list state: Loading, Error and Success. `RecipeListScreen` gains `onNewRecipeClick: () -> Unit`. The grid's bottom content padding grows by 88dp so the FAB never covers the last row; the existing font-scale 1.5 list screenshot checks it. | Material puts a screen's primary action in a FAB. Offline first launch shows `Error`; the user can still write a recipe. |
| **FAB overload (found in Phase 3).** The FAB uses `ExtendedFloatingActionButton(onClick) { Icon; Spacer; Text }`, not the `text`/`icon` overload. | Material3 1.4.0's `text`/`icon` overload wraps the text in `clearAndSetSemantics {}` and takes its label from the icon, so a decorative icon left the button unlabelled and the "New recipe" text unfindable. With the content overload the visible text is the label and the icon stays decorative. |
| **Navigation.** `@Serializable data object NewRecipeKey : NavKey`, with no scene metadata, so the form shows full screen on every window size. `Navigation.kt` gains `internal fun MutableList<NavKey>.closeNewRecipe()`, which removes the last key only when it is a `NewRecipeKey`. Close and Saved both call it. | A double close (a Saved effect plus a user Back) can never pop the list. Back from the form returns to whatever lay beneath, including a two-pane list and detail. |
| **Saved.** `NewRecipeRoute` runs `LaunchedEffect(uiState is Saved) { if (uiState is Saved) onSaved() }`. Save returns to the list and does not open the new recipe. | No extra flow for a one-off event (AGENTS.md rule 2). |
| **Form layout.** `Scaffold` with a `TopAppBar` titled "New recipe", a close icon labelled "Close", and a "Save" `TextButton` action. The fields sit in a `verticalScroll` column with `imePadding()`. The top bar keeps Save reachable while the keyboard is open. | Matches Material's full-screen form pattern. |
| **Keyboards.** Title: `KeyboardType.Text`, `KeyboardCapitalization.Sentences`, `ImeAction.Next`, single line. Minutes: `KeyboardType.Number`, `ImeAction.Next`, `autoCorrectEnabled = false`, single line. Ingredients and steps: `KeyboardType.Text`, `Sentences`, `ImeAction.Default` (Enter adds a line), `minLines = 3`. | The request: right keyboard per field, number keyboard for minutes. |
| **Errors on screen.** `OutlinedTextField(isError = error != null, supportingText = …)`, plus `Modifier.semantics { error(message) }` when an error shows, so TalkBack reads the message. Copy: "Enter a title", "Use 80 characters or fewer", "Enter whole minutes from 1 to 600", "Add at least one ingredient". | `when` over `RecipeValidationResult` lists every value; `VALID` maps to no message. |
| **Save failure.** `SaveFailed` shows "The recipe could not be saved. Try again." below the fields, in a polite live region. The drafts stay. | No snackbar: it would need a one-off event flow. |
| **Saving.** Only Save is disabled; the fields stay editable. Back during Saving pops the entry, which cancels `viewModelScope`; the one-transaction insert then usually rolls back and the recipe is discarded. Accepted. | The guard already stops a second save, and the write takes milliseconds. |
| **Detail with no steps.** `RecipeDetailScreen` hides the "Steps" heading when `steps` is empty. | A user recipe may have no steps; an empty heading looks broken. |
| **Dependency.** Add `androidx-lifecycle-viewmodel-savedstate` (version ref `androidxLifecycle`) to the catalog and `implementation` it. | `getMutableStateFlow` exists today only because `lifecycle-viewmodel-navigation3` pulls 2.11.0 in transitively. If Gradle resolves below the version that has the API, bump `androidxLifecycle` to `2.11.0` in the same change. |
| **Text state (docs lookup, Phase 2; changed after the cursor check, with the user).** The ViewModel owns four `TextFieldState`s (`NewRecipeFields`), carried in `NewRecipeForm.fields`, so `uiState` stays the screen's only input. The text fields edit them in place; the ViewModel observes them with `snapshotFlow`, mirrors each text and its "edited" flag into `SavedStateHandle`, and derives the errors and Save. `onTitleChange`/`onMinutesChange`/`onIngredientsChange`/`onStepsChange` are gone; the screen takes `onSave` and `onClose`. | `android docs` ("Configure text fields") deprecates the value-based foundation fields and encourages holding `TextFieldState` in a ViewModel. The first build used the value-based Material `OutlinedTextField` fed from `uiState`; on the emulator one of eight cursor checks lost characters ("TomatosXYoupwitsilh"), the async round trip the plan warned about. With `TextFieldState` the check passed every time, cold starts included. Deviation from AGENTS.md: `uiState` holds stable mutable text holders rather than plain `String`s; every other value stays immutable. |
| **Package.** New `ui/newrecipe/` with `NewRecipeUiState.kt`, `NewRecipeViewModel.kt`, `NewRecipeRoute.kt` and `NewRecipeScreen.kt` (screen and previews). | Feature first, then layer. |

## Proposed Solution

### Domain

```kotlin
class ValidateRecipeUseCase @Inject constructor() {
  operator fun invoke(title: String, totalMinutes: Int, ingredients: List<String>) =
    listOf(title(title), minutes(totalMinutes), ingredients(ingredients))
      .firstOrNull { it != RecipeValidationResult.VALID } ?: RecipeValidationResult.VALID

  fun title(title: String): RecipeValidationResult = when {
    title.isBlank() -> RecipeValidationResult.BLANK_TITLE
    title.length > MAX_TITLE_LENGTH -> RecipeValidationResult.TITLE_TOO_LONG
    else -> RecipeValidationResult.VALID
  }

  /** `null` means the text is not a whole number. */
  fun minutes(totalMinutes: Int?): RecipeValidationResult =
    if (totalMinutes != null && totalMinutes in MIN_MINUTES..MAX_MINUTES) RecipeValidationResult.VALID
    else RecipeValidationResult.MINUTES_OUT_OF_RANGE

  fun ingredients(ingredients: List<String>): RecipeValidationResult =
    if (ingredients.any { it.isNotBlank() }) RecipeValidationResult.VALID
    else RecipeValidationResult.NO_INGREDIENTS
}
```

- `domain/model/NewRecipe.kt` (new), `Recipe.isMine`, `sampleRecipe(isMine)`, `Difficulty.UNKNOWN` KDoc.
- `RecipeValidationResult` KDoc: the combined check reports the first broken rule; a per-field check reports that field's outcome.
- `RecipeRepository.addRecipe(recipe: NewRecipe)` with KDoc on the defaults and the exception.

### Data

- `NewUserRecipe.cuisineName` replaces `cuisineId`; `RecipeDao.insertUserRecipe` resolves it in its transaction.
- `RecipeWithCuisine.toDomain()` maps `isMine = recipe.createdByUser`.
- `DefaultRecipeRepository.addRecipe` = `withContext(ioDispatcher) { storage { recipeDao.insertUserRecipe(recipe.toNewUserRecipe()) } }`.
- `FakeRecipeDao` (test): drop the `insertUserRecipe` override so the real body runs against the fake's helpers, as `saveServerRecipes` does. `insert` honours `writeFailure`.
- `FakeRecipeRepository` (sharedTest): `addRecipe` appends a `Recipe` with the next id, cuisine "Other" and `isMine = true`. `addedRecipes: List<NewRecipe>` records calls. `addRecipeFailure: RecipeStorageException?` and `addRecipeGate: CompletableDeferred<Unit>?` mirror the refresh hooks.

### Form UI

```kotlin
@HiltViewModel
class NewRecipeViewModel @Inject constructor(
  savedStateHandle: SavedStateHandle,
  private val repository: RecipeRepository,
  private val validate: ValidateRecipeUseCase,
) : ViewModel() {
  private val title = savedStateHandle.getMutableStateFlow(KEY_TITLE, "")
  // minutes, ingredients, steps, titleEdited, minutesEdited, ingredientsEdited likewise
  private val saveStatus = MutableStateFlow<SaveStatus>(SaveStatus.Idle) // Idle, Saving, Failed, Saved

  private val drafts = combine(title, minutes, ingredients, steps, ::Drafts)
  private val edited = combine(titleEdited, minutesEdited, ingredientsEdited, ::Edited)

  val uiState: StateFlow<NewRecipeUiState> =
    combine(drafts, edited, saveStatus, ::deriveState)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NewRecipeUiState.Editing(emptyForm))
  …
}
```

`saveStatus` is not saved, so a restored form is `Editing` with its drafts. `onSave` checks the
guard, sets `Saving`, launches in `viewModelScope`, calls `addRecipe`, and sets `Saved` or, on
`RecipeStorageException` only, `Failed`.

- `NewRecipeRoute(onClose, onSaved, modifier, viewModel = hiltViewModel())` collects with `collectAsStateWithLifecycle()`.
- `NewRecipeScreen(state, onTitleChange, onMinutesChange, onIngredientsChange, onStepsChange, onSave, onClose, modifier)` is stateless and draws the form in every state.
- Previews: empty, filled and valid, errors shown, Saving, SaveFailed.

### List, detail and navigation

- `RecipeListScreen`/`RecipeListRoute`: `onNewRecipeClick`, the FAB, the "Yours" label, the extra bottom padding.
- `RecipeDetailScreen`: hide the Steps heading when there are no steps.
- `NavigationKeys.kt`: `NewRecipeKey`. `Navigation.kt`: `entry<NewRecipeKey> { NewRecipeRoute(onClose = { backStack.closeNewRecipe() }, onSaved = { backStack.closeNewRecipe() }) }`; the list entry passes `onNewRecipeClick = { backStack.add(NewRecipeKey) }`.
- `strings.xml`: Phase 2 adds `new_recipe`, `close`, `save`, `title_label`, `minutes_label`, `ingredients_label`, `steps_label`, the four hints, the four errors and `save_failed`. Phase 3 adds `yours`.

### Before Phase 2 (fixed step)

AGENTS.md asks for `android docs` before an API not yet used here. Look up `OutlinedTextField`
(`value`/`onValueChange` overload versus `TextFieldState`), `KeyboardOptions`
(`autoCorrectEnabled`), `ExtendedFloatingActionButton`, and the guidance on holding
`TextField` text in a ViewModel. Text that travels TextField → ViewModel → `combine` →
`stateIn` → TextField can arrive a frame late, which drops characters or moves the cursor.
Record the chosen pattern in this plan's Decisions table before writing the screen. If the docs
require state the screen reads synchronously, keep it within AGENTS.md: the single `uiState`
stays the screen's only input. The manual cursor step in the success criteria checks the result;
an automated `performTextInput` test commits text in one edit and cannot catch this bug.

## Technical Considerations

- **Accessibility:** labels from string resources, no "button" in labels, the error read through `semantics { error() }`, a polite live region for the save failure, 48dp targets (the close `IconButton`, the `TextButton` and the FAB), and focus order title, minutes, ingredients, steps. The form is one scrolling column with no fixed heights, so it works at 200% font scale.
- **Screenshot churn:** the FAB changes every `RecipeListScreenScreenshotTest` reference. Review each diff: the only change should be the FAB and the extra bottom padding.

## Implementation Phases

### Phase 1: Domain and data

- **Status:** Done
- **Scope:** Per-field checks, `NewRecipe`, `Recipe.isMine`, `RecipeRepository.addRecipe`, the cuisine-by-name DAO change, and the fakes. No UI.
- **Files touched:** `app/src/main/kotlin/com/example/cookbook/domain/usecase/ValidateRecipeUseCase.kt`, `app/src/main/kotlin/com/example/cookbook/domain/model/RecipeValidationResult.kt`, `app/src/main/kotlin/com/example/cookbook/domain/model/NewRecipe.kt`, `app/src/main/kotlin/com/example/cookbook/domain/model/Recipe.kt`, `app/src/main/kotlin/com/example/cookbook/domain/model/Difficulty.kt`, `app/src/main/kotlin/com/example/cookbook/domain/model/SampleRecipe.kt`, `app/src/main/kotlin/com/example/cookbook/domain/repository/RecipeRepository.kt`, `app/src/main/kotlin/com/example/cookbook/data/local/NewUserRecipe.kt`, `app/src/main/kotlin/com/example/cookbook/data/local/RecipeDao.kt`, `app/src/main/kotlin/com/example/cookbook/data/local/RecipeWithCuisine.kt`, `app/src/main/kotlin/com/example/cookbook/data/repository/DefaultRecipeRepository.kt`, `app/src/test/kotlin/com/example/cookbook/data/local/FakeRecipeDao.kt`, `app/src/sharedTest/kotlin/com/example/cookbook/domain/repository/FakeRecipeRepository.kt`, `app/src/test/kotlin/com/example/cookbook/domain/usecase/ValidateRecipeUseCaseTest.kt`, `app/src/test/kotlin/com/example/cookbook/data/repository/DefaultRecipeRepositoryTest.kt`, `app/src/androidTest/kotlin/com/example/cookbook/data/local/RecipeDaoTest.kt`
- **Acceptance criteria:** each per-field check returns its failure and `invoke` still passes its existing tests; `addRecipe` stores a user recipe in "Other" with `isMine = true` and wraps a failed write; on real Room, a user recipe inserted into an empty database creates "Other".
- **Validation:** `./gradlew testDebugUnitTest --tests "com.example.cookbook.domain.usecase.ValidateRecipeUseCaseTest" --tests "com.example.cookbook.data.repository.DefaultRecipeRepositoryTest" && ./gradlew compileDebugAndroidTestKotlin`

### Phase 2: Form screen

- **Status:** Done
- **Scope:** The docs lookup above, the savedstate dependency, `ui/newrecipe` (state, ViewModel, route, stateless screen, previews), its strings, and its tests. Not yet reachable from the app.
- **Files touched:** `gradle/libs.versions.toml`, `app/build.gradle.kts`, `app/src/main/kotlin/com/example/cookbook/ui/newrecipe/NewRecipeUiState.kt`, `app/src/main/kotlin/com/example/cookbook/ui/newrecipe/NewRecipeViewModel.kt`, `app/src/main/kotlin/com/example/cookbook/ui/newrecipe/NewRecipeRoute.kt`, `app/src/main/kotlin/com/example/cookbook/ui/newrecipe/NewRecipeScreen.kt`, `app/src/main/res/values/strings.xml`, `app/src/test/kotlin/com/example/cookbook/ui/newrecipe/NewRecipeViewModelTest.kt`, `app/src/androidTest/kotlin/com/example/cookbook/ui/newrecipe/NewRecipeScreenTest.kt`, `app/src/screenshotTest/kotlin/com/example/cookbook/ui/newrecipe/NewRecipeScreenScreenshotTest.kt`, `docs/plan/2026-11-23-feat-new-recipe-form-plan.md`
- **Acceptance criteria:** the text-state pattern is recorded in Decisions; the ViewModel hides errors until a field is edited, enables Save only when the rule passes, saves once, keeps drafts on failure, and restores drafts from `SavedStateHandle`; the screen disables Save while invalid or saving, shows hints and errors, and reports each event.
- **Validation:** `./gradlew testDebugUnitTest --tests "com.example.cookbook.ui.newrecipe.NewRecipeViewModelTest" && ./gradlew compileDebugAndroidTestKotlin compileDebugScreenshotTestKotlin`

### Phase 3: Navigation, list and detail

- **Status:** Done
- **Scope:** `NewRecipeKey`, `closeNewRecipe`, the FAB, the "Yours" label, the empty-steps detail fix, the end-to-end tests, and the screenshot references.
- **Files touched:** `app/src/main/kotlin/com/example/cookbook/ui/navigation/NavigationKeys.kt`, `app/src/main/kotlin/com/example/cookbook/ui/navigation/Navigation.kt`, `app/src/main/kotlin/com/example/cookbook/ui/main/RecipeListScreen.kt`, `app/src/main/kotlin/com/example/cookbook/ui/main/RecipeListRoute.kt`, `app/src/main/kotlin/com/example/cookbook/ui/detail/RecipeDetailScreen.kt`, `app/src/main/res/values/strings.xml`, `app/src/test/kotlin/com/example/cookbook/ui/navigation/CloseNewRecipeTest.kt`, `app/src/androidTest/kotlin/com/example/cookbook/ui/main/RecipeListScreenTest.kt`, `app/src/androidTest/kotlin/com/example/cookbook/ui/detail/RecipeDetailScreenTest.kt`, `app/src/androidTest/kotlin/com/example/cookbook/ui/main/MainActivityWithFakesTest.kt`, `app/src/screenshotTestDefaultDebug/reference/`
- **Acceptance criteria:** from the list, the FAB opens the form; a valid save closes it and the list shows the new title with "Yours"; the form stays open after activity recreation; `closeNewRecipe` never pops the list.
- **Validation:** `./gradlew assembleDebug testDebugUnitTest lint && ./gradlew connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.cookbook.ui.main.MainActivityWithFakesTest"`

## Tests

Unit tests (`app/src/test`, `runTest`, `MainDispatcherRule`, collect in `backgroundScope`):

| Class | Test | Expected |
|---|---|---|
| `ValidateRecipeUseCaseTest` | `title_blank_isBlankTitle` | `BLANK_TITLE` |
| | `title_of81Characters_isTitleTooLong` | `TITLE_TOO_LONG` |
| | `minutes_null_isMinutesOutOfRange` | `MINUTES_OUT_OF_RANGE` |
| | `ingredients_onlyBlank_isNoIngredients` | `NO_INGREDIENTS` |
| | `fieldChecks_validValues_areValid` | all three `VALID` at the edges (80 chars, 1 and 600 minutes) |
| `DefaultRecipeRepositoryTest` | `addRecipe_storesMineRecipeInOther` | the emitted recipe has the title, "Other", the minutes and `isMine = true` |
| | `addRecipe_whenWriteFails_throwsRecipeStorageException` | `SQLiteException` on insert surfaces as `RecipeStorageException` |
| `NewRecipeViewModelTest` | `initialState_hasNoErrorsAndSaveDisabled` | `Editing`, every error `null`, `canSave = false` |
| | `blankTitleAfterTyping_showsBlankTitle` | type "a" then "": `titleError = BLANK_TITLE` |
| | `untouchedFields_showNoErrors` | only title typed: minutes and ingredients errors stay `null` |
| | `minutesWithLetters_isOutOfRange` | "12a": `minutesError = MINUTES_OUT_OF_RANGE` |
| | `validForm_enablesSave` | title, "30", "water": `canSave = true` |
| | `anyRuleFailing_disablesSave` | the valid form with minutes "0": `canSave = false` |
| | `save_storesTrimmedRecipeAndBecomesSaved` | `addedRecipes` holds `NewRecipe("Soup", 30, ["water", "salt"], ["Boil"])` from "Soup ", "30", "water\n\n salt", "Boil"; state `Saved` |
| | `save_whileInvalid_storesNothing` | `addedRecipes` empty, state unchanged |
| | `saveTwice_storesOnce` | with `addRecipeGate` held, two `onSave` calls give one added recipe |
| | `saveFailure_keepsDraftsAndShowsSaveFailed` | `SaveFailed` with the typed texts |
| | `editAfterFailure_returnsToEditing` | `Editing` |
| | `drafts_restoreFromSavedStateHandle` | a `SavedStateHandle` seeded with texts and flags gives `Editing` with those texts and their errors |
| `CloseNewRecipeTest` | `fromForm_popsTheForm` | `[List, NewRecipe]` → `[List]` |
| | `fromList_changesNothing` | `[List]` stays `[List]` |

Instrumented tests (`app/src/androidTest`):

| Class | Test | Expected |
|---|---|---|
| `RecipeDaoTest` | `insertUserRecipe_createsOtherCuisine_whenAbsent` (replaces `insertUserRecipe_storesNothing_whenCuisineIsUnknown`) | on an empty database the stored row joins to "Other" and `created_by_user` is true |
| `NewRecipeScreenTest` | `invalidForm_disablesSave` | "Save" `assertIsNotEnabled()` |
| | `validForm_saveCallsOnSave` | clicking "Save" calls `onSave` once |
| | `saving_disablesSave` | `Saving` with a valid form: "Save" `assertIsNotEnabled()` |
| | `untouchedForm_showsHints` | "Required" and "1 to 600" displayed |
| | `titleError_showsMessage` | "Enter a title" displayed |
| | `typing_reportsEachField` | `performTextInput` on each label calls its lambda with the text |
| | `saveFailed_showsMessage` | "The recipe could not be saved. Try again." displayed |
| | `close_callsOnClose` | clicking "Close" calls `onClose` |
| `RecipeListScreenTest` | `mineRecipe_showsYours` | "Yours" displayed once, for the `isMine` row |
| | `success_newRecipeCallsOnNewRecipeClick` | in `Success`, clicking "New recipe" calls the lambda |
| | `error_newRecipeCallsOnNewRecipeClick` | in `Error`, clicking "New recipe" calls the lambda |
| `RecipeDetailScreenTest` | `noSteps_hidesStepsHeading` | no "Steps" node |
| `MainActivityWithFakesTest` | `newRecipe_savedAppearsInListMarkedYours` | FAB, type title, "30" and "water", Save: the list shows the title and "Yours" |
| | `newRecipe_formStaysOpenAfterRecreate` | after `composeTestRule.activityRule.scenario.recreate()`, the form and its typed title still show (proves `NewRecipeKey` serializes) |

Screenshot tests (`app/src/screenshotTest`): `NewRecipeScreenScreenshotTest` with the empty
form and the form with errors, at 400×800dp. Every `RecipeListScreenScreenshotTest` reference
changes for the FAB.

## Success Criteria

```success-criteria
GOAL: A "New recipe" form validated by ValidateRecipeUseCase saves a user recipe to Room that shows in the list with a "Yours" label and survives a refresh and an app restart, and Save stays disabled while any rule fails.

SUCCESS CRITERIA:
- The app builds, unit tests pass, lint is clean, and the androidTest and screenshotTest sources compile | verify: ./gradlew assembleDebug testDebugUnitTest lint compileDebugAndroidTestKotlin compileDebugScreenshotTestKotlin
- Each field has its own check in the domain rule, and the combined rule still passes its existing tests | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.domain.usecase.ValidateRecipeUseCaseTest"
- The repository stores a recipe marked as mine and wraps a failed write | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.data.repository.DefaultRecipeRepositoryTest"
- On real Room, a user recipe in an empty database gets the "Other" cuisine and the user flag, and a server save leaves user recipes untouched | verify: ./gradlew connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.cookbook.data.local.RecipeDaoTest"
- The ViewModel shows a field's error only after it was edited, enables Save only when the rule passes, ignores Save while invalid or saving, keeps drafts on failure, and restores drafts from SavedStateHandle | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.ui.newrecipe.NewRecipeViewModelTest"
- Save cannot be pressed while any rule fails or while saving | verify: ./gradlew connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.cookbook.ui.newrecipe.NewRecipeScreenTest#invalidForm_disablesSave,com.example.cookbook.ui.newrecipe.NewRecipeScreenTest#saving_disablesSave"
- The form shows hints, errors and the save failure, and reports every event; the list marks user recipes "Yours" and opens the form; the detail hides an empty Steps section | verify: ./gradlew connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.cookbook.ui.newrecipe.NewRecipeScreenTest,com.example.cookbook.ui.main.RecipeListScreenTest,com.example.cookbook.ui.detail.RecipeDetailScreenTest"
- A saved recipe appears in the list marked "Yours", and the form stays open after activity recreation | verify: ./gradlew connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.cookbook.ui.main.MainActivityWithFakesTest"
- Closing the form never pops the list | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.ui.navigation.CloseNewRecipeTest"
- Minutes asks for the number keyboard, and only ui/navigation touches the back stack | verify: grep -q "KeyboardType.Number" app/src/main/kotlin/com/example/cookbook/ui/newrecipe/NewRecipeScreen.kt && ! grep -rnE "NavBackStack|rememberNavBackStack|backStack|NavKey" app/src/main/kotlin/com/example/cookbook/ui --include='*.kt' --exclude-dir=navigation
- No schema change since the base commit, and no mocking library | verify: git diff --quiet 23d0565 -- app/schemas && test -z "$(git status --porcelain -- app/schemas)" && ! grep -riE "mockito|mockk" gradle/libs.versions.toml app/build.gradle.kts
- On a real device, each field opens the right keyboard, typing mid-text keeps the cursor, and the saved recipe is still listed and marked "Yours" after a refresh and after restarting the app | verify: manual 1. Boot an emulator with android emulator start <name>, install the debug build, and confirm the package with adb shell pm list packages. 2. With the network on and "Favourites only" off, wait for the server recipes, then tap "New recipe". 3. Check the keyboards: title shows letters with a capital first letter, minutes shows the number pad, ingredients' Enter key adds a line. 4. Type a title quickly, move the cursor to its middle, and type two characters: both land at the cursor and none are lost. 5. Confirm "Save" is disabled; type "30" minutes and two ingredient lines; confirm Save enables. 6. Save: the form closes and the list shows the recipe with "Yours". 7. Force-stop the app (adb shell am force-stop com.example.cookbook) and relaunch with the network on: the launch refresh reloads the server recipes, and the new recipe and its label remain. 8. Open the recipe: its ingredients show, and the Steps heading is absent when no steps were typed.
- A half-filled form survives a real process death | verify: manual 1. Open "New recipe" and type a title and minutes. 2. Press Home. 3. Run adb shell am kill com.example.cookbook. 4. Reopen Cookbook from Recents: the form shows with the typed title and minutes, and the minutes error (if any) still shows.
- The new form screenshots and the updated list screenshots match reviewed references | verify: manual 1. Run ./gradlew updateDebugScreenshotTestDefaultTestSuite. 2. Review the two new NewRecipeScreenScreenshotTest images. 3. Review every changed RecipeListScreen reference: the only differences are the FAB and the extra bottom padding, and at font scale 1.5 the FAB covers no row. 4. Run ./gradlew testDebugScreenshotTestDefaultTestSuite and confirm it passes.

NON-GOALS:
- Editing or deleting a user recipe
- Asking for cuisine, servings, difficulty, rating or an image
- A discard-changes dialog on Back, or keeping a save alive after Back during Saving
- Turning off the favourites-only filter on save, or scrolling to the new row
- Opening the new recipe's detail after saving
- Showing "Yours" on the detail screen
- Uploading user recipes to the server
- A title character counter or input truncation

VERIFICATION COMMAND: ./gradlew assembleDebug testDebugUnitTest lint compileDebugAndroidTestKotlin compileDebugScreenshotTestKotlin && grep -q "KeyboardType.Number" app/src/main/kotlin/com/example/cookbook/ui/newrecipe/NewRecipeScreen.kt && ! grep -rnE "NavBackStack|rememberNavBackStack|backStack|NavKey" app/src/main/kotlin/com/example/cookbook/ui --include='*.kt' --exclude-dir=navigation && git diff --quiet 23d0565 -- app/schemas && test -z "$(git status --porcelain -- app/schemas)" && ! grep -riE "mockito|mockk" gradle/libs.versions.toml app/build.gradle.kts && ./gradlew connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.cookbook.data.local.RecipeDaoTest,com.example.cookbook.ui.newrecipe.NewRecipeScreenTest,com.example.cookbook.ui.main.RecipeListScreenTest,com.example.cookbook.ui.detail.RecipeDetailScreenTest,com.example.cookbook.ui.main.MainActivityWithFakesTest"
```

## Success Metrics

Every listed test passes on a booted emulator and the manual checks pass. A user adds a recipe
in one screen and finds it in the list, marked "Yours", after a restart.

## Dependencies & Risks

- **Emulator:** connected tests and the manual checks need a booted device.
- **Text round-trip:** see "Before Phase 2". The manual cursor step is the gate.
- **Screenshot churn:** the FAB changes every list reference; a careless update could hide an unrelated regression.
- **Favourites filter:** with the filter on, a saved recipe is stored but hidden; users may think Save failed. Accepted (see Non-goals).

## Plan review notes

Simplicity findings applied: `addRecipe` returns `Unit`; cut `addRecipe_returnsTheNewLocalId`,
`addRecipe_survivesRefresh` and the fake refresh hook (`RecipeDaoTest.userRecipe_isUntouchedByServerBatchSave`
already proves the refresh contract on real Room), the fast-typing test (it cannot catch the
bug), the end-to-end Save-disabled test (the screen and ViewModel tests cover it), two form
screenshots and the `isMine` list screenshot; the fields stay editable while saving; the
Technical Considerations no longer restate Decisions; the schema check drops the `HEAD` diff.

Simplicity findings not applied: the recreate test stays, reframed to prove `NewRecipeKey`
serializes; `fromForm_popsTheForm` and `untouchedForm_showsHints` stay (one reason to fail each,
and the hints are a user decision); the FAB stays instead of a top-bar action, since Material puts
the primary action in a FAB.

VGV findings applied: the docs lookup is a fixed step before Phase 2, plus a manual cursor check;
`onSave` guards on `saveStatus`; the schema check compares against base commit `23d0565`; the
manual refresh step uses the launch refresh, as the list has no pull-to-refresh; the savedstate
dependency is declared; a manual process-death check; `saving_disablesSave`; `Saved` carries the
form; the eight flows combine in two groups; Back during Saving is recorded as discarding the
save; the New-recipe list test is split by state; the recreate call names
`composeTestRule.activityRule`; the `RecipeValidationResult` KDoc joins Phase 1.

Scope check: the split agent estimates 1,500–1,900 lines (about 500 production) and recommends
three PRs along the three phases. Decision: keep one plan with three Implementation Phases,
shipped as one PR; every phase compiles and passes its tests.

## References & Research

- Rule: `app/src/main/kotlin/com/example/cookbook/domain/usecase/ValidateRecipeUseCase.kt`; its plan `docs/plan/2026-11-17-feat-validate-recipe-use-case-plan.md`
- User insert and refresh: `app/src/main/kotlin/com/example/cookbook/data/local/RecipeDao.kt` (`insertUserRecipe`, `saveServerRecipes`)
- Mapping: `app/src/main/kotlin/com/example/cookbook/data/local/RecipeWithCuisine.kt`
- Storage error pattern: `app/src/main/kotlin/com/example/cookbook/data/repository/DefaultRecipeRepository.kt` (`storage {}`)
- Navigation and the `openRecipe` guard: `app/src/main/kotlin/com/example/cookbook/ui/navigation/Navigation.kt`
- List screen: `app/src/main/kotlin/com/example/cookbook/ui/main/RecipeListScreen.kt`
- Fakes: `app/src/sharedTest/kotlin/com/example/cookbook/domain/repository/FakeRecipeRepository.kt`, `app/src/test/kotlin/com/example/cookbook/data/local/FakeRecipeDao.kt`
- Prior plan: `docs/plan/2026-11-23-feat-recipe-detail-navigation-plan.md`
- Project rules: `AGENTS.md`
