---
title: "feat: validate recipe use case"
type: feat
date: 2026-11-17
---

## feat: validate recipe use case - Minimal

Add the rule for a new recipe as plain Kotlin in the domain layer: the title is not blank and has at
most 80 characters, the minutes are between 1 and 600, and there is at least one non-blank
ingredient. `ValidateRecipeUseCase` exposes it through `operator fun invoke` and returns a typed
enum, never a message. The unit tests run on the JVM, with no device or emulator.

This plan is the rule only. No screen, ViewModel or repository calls it yet. See Non-goals.

## Success Criteria

```success-criteria
GOAL: ValidateRecipeUseCase checks a new recipe's title, minutes and ingredients and returns a RecipeValidationResult enum value, with no Android imports and one passing JVM test per rule plus one for a valid recipe.

SUCCESS CRITERIA:
- The app builds, unit tests pass and lint is clean | verify: ./gradlew assembleDebug testDebugUnitTest lint
- A blank (whitespace-only) title returns BLANK_TITLE | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.domain.usecase.ValidateRecipeUseCaseTest.blankTitle_isBlankTitle"
- An 81-character title returns TITLE_TOO_LONG | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.domain.usecase.ValidateRecipeUseCaseTest.titleOf81Characters_isTitleTooLong"
- 0 minutes returns MINUTES_OUT_OF_RANGE | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.domain.usecase.ValidateRecipeUseCaseTest.zeroMinutes_isMinutesOutOfRange"
- 601 minutes returns MINUTES_OUT_OF_RANGE | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.domain.usecase.ValidateRecipeUseCaseTest.minutesAboveMaximum_isMinutesOutOfRange"
- An empty ingredient list returns NO_INGREDIENTS | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.domain.usecase.ValidateRecipeUseCaseTest.noIngredients_isNoIngredients"
- A list holding only blank ingredients returns NO_INGREDIENTS | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.domain.usecase.ValidateRecipeUseCaseTest.onlyBlankIngredients_isNoIngredients"
- A valid recipe returns VALID | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.domain.usecase.ValidateRecipeUseCaseTest.validRecipe_isValid"
- The edges are accepted: an 80-character title, 1 minute and 600 minutes all return VALID | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.domain.usecase.ValidateRecipeUseCaseTest.limitValues_areValid"
- The use case and its result type import nothing from android or androidx | verify: test -f app/src/main/kotlin/com/example/cookbook/domain/usecase/ValidateRecipeUseCase.kt && test -f app/src/main/kotlin/com/example/cookbook/domain/model/RecipeValidationResult.kt && ! grep -nE "import (android|androidx)" app/src/main/kotlin/com/example/cookbook/domain/usecase/ValidateRecipeUseCase.kt app/src/main/kotlin/com/example/cookbook/domain/model/RecipeValidationResult.kt
- The result is an enum and carries no message text | verify: grep -q "enum class RecipeValidationResult" app/src/main/kotlin/com/example/cookbook/domain/model/RecipeValidationResult.kt && ! grep -nE "String|stringResource|R\.string" app/src/main/kotlin/com/example/cookbook/domain/model/RecipeValidationResult.kt
- The test is a plain JVM test: it lives in app/src/test, and nothing under androidTest mentions the use case | verify: test -f app/src/test/kotlin/com/example/cookbook/domain/usecase/ValidateRecipeUseCaseTest.kt && ! grep -rq "ValidateRecipeUseCase" app/src/androidTest

NON-GOALS:
- Calling the use case from a ViewModel, screen or repository, or any add-recipe UI
- Mapping `RecipeValidationResult` to user-facing text. The UI layer will own `stringResource` mapping when it exists
- Reporting every broken rule at once. The result is the first failure only
- Adding `ingredients` to the domain `Recipe`, the entity or the DTO
- Trimming or normalising the input (the rule reads the raw title length)
- A `when` over the result anywhere in this change, so no `else` branch question arises

VERIFICATION COMMAND: ./gradlew assembleDebug testDebugUnitTest lint && test -f app/src/main/kotlin/com/example/cookbook/domain/usecase/ValidateRecipeUseCase.kt && test -f app/src/main/kotlin/com/example/cookbook/domain/model/RecipeValidationResult.kt && ! grep -nE "import (android|androidx)" app/src/main/kotlin/com/example/cookbook/domain/usecase/ValidateRecipeUseCase.kt app/src/main/kotlin/com/example/cookbook/domain/model/RecipeValidationResult.kt && grep -q "enum class RecipeValidationResult" app/src/main/kotlin/com/example/cookbook/domain/model/RecipeValidationResult.kt && ! grep -nE "String|stringResource|R\.string" app/src/main/kotlin/com/example/cookbook/domain/model/RecipeValidationResult.kt && test -f app/src/test/kotlin/com/example/cookbook/domain/usecase/ValidateRecipeUseCaseTest.kt && ! grep -rq "ValidateRecipeUseCase" app/src/androidTest
```

## Context

### Decisions

Defaults adopted from the request and the codebase (review these):

| Default | Reason |
|---|---|
| The result is an enum with five values: `VALID`, `BLANK_TITLE`, `TITLE_TOO_LONG`, `MINUTES_OUT_OF_RANGE`, `NO_INGREDIENTS`. | The request allows "an enum or sealed type". Nothing here carries data, so an enum is enough. It matches `DataError` and `Difficulty`, which are enums with upper-case constants. |
| Checks run in the order title blank, title length, minutes, ingredients, and the first failure is returned. | One enum value cannot hold several errors. The order is part of the contract and each test breaks exactly one rule, so it is not tested separately. If a form later needs all errors at once, that is a follow-up that changes the return type. |
| The signature is `operator fun invoke(title: String, totalMinutes: Int, ingredients: List<String>): RecipeValidationResult`. | `Recipe` has no ingredients and no "new recipe" draft type exists, so the rule takes the three raw fields. `totalMinutes` matches the name already used on `Recipe`. A draft model would be an abstraction nobody needs yet. |
| The title length is read as typed: `title.length <= 80`, with no `trim()`. `isBlank()` decides blank. | It is the literal reading of the request. Trimming is a UI concern if it is wanted. |
| An ingredient counts when `isNotBlank()`. The list passes with one such entry, even beside blank ones. | The request says "at least one non-blank ingredient". |
| Limits are named constants in a `companion object` (`MAX_TITLE_LENGTH = 80`, `MIN_MINUTES = 1`, `MAX_MINUTES = 600`) and the tests use the same constants for the edges. | The UI will need the same numbers (counters, input limits), so they are defined once. |
| The class is `class ValidateRecipeUseCase @Inject constructor()`, in a new `domain/usecase/` package. The enum goes in `domain/model/`. | `AGENTS.md` says dependency injection is constructor-only, so a later ViewModel can take it by constructor. `javax.inject` is not an Android import. `domain/usecase/` is new: the layout in `AGENTS.md` lists no use-case folder. |

Deviation to note: `AGENTS.md` says the domain layer holds "logic shared by more than one screen". This rule has one future caller today. It is here because you asked for a use case by name, and it is real logic, not a forwarding wrapper, so it does not break the "no use case that just forwards" rule. No Hilt module is needed.

No external research: the work is pure Kotlin with no new dependency, API, or secret. The existing `DefaultSettingsRepositoryTest` shows the test style (JUnit 4, `org.junit.Assert`, behaviour-named tests, two-space indent).

### Files

New files only, no edits to existing ones:

- `app/src/main/kotlin/com/example/cookbook/domain/model/RecipeValidationResult.kt`
- `app/src/main/kotlin/com/example/cookbook/domain/usecase/ValidateRecipeUseCase.kt`
- `app/src/test/kotlin/com/example/cookbook/domain/usecase/ValidateRecipeUseCaseTest.kt`

### Tests

Eight tests, plain JUnit 4, no fake needed because the use case has no dependency. They are one per rule, plus the valid recipe, plus one for the edge values. The edge test, the second minutes test (two bounds need both) and the blank-ingredients test go beyond the "one per rule" in the request, because a `<` for a `<=` is the likeliest mistake.

| Test | Input | Expected |
|---|---|---|
| `blankTitle_isBlankTitle` | title `"   "`, valid minutes and ingredients | `BLANK_TITLE` |
| `titleOf81Characters_isTitleTooLong` | title of 81 characters | `TITLE_TOO_LONG` |
| `zeroMinutes_isMinutesOutOfRange` | 0 minutes | `MINUTES_OUT_OF_RANGE` |
| `minutesAboveMaximum_isMinutesOutOfRange` | 601 minutes | `MINUTES_OUT_OF_RANGE` |
| `noIngredients_isNoIngredients` | `emptyList()` | `NO_INGREDIENTS` |
| `onlyBlankIngredients_isNoIngredients` | `listOf("", "  ")` | `NO_INGREDIENTS` |
| `validRecipe_isValid` | `"Pasta"`, 35, `listOf("Spaghetti")` | `VALID` |
| `limitValues_areValid` | an 80-character title, then 1 minute, then 600 minutes | `VALID` each |

`limitValues_areValid` makes three assertions, but they prove one thing (the edges are accepted), so it still has one reason to fail.

## MVP

For the shape only. `/build` writes the real code, and the tests go first.

```kotlin
// domain/model/RecipeValidationResult.kt
enum class RecipeValidationResult { VALID, BLANK_TITLE, TITLE_TOO_LONG, MINUTES_OUT_OF_RANGE, NO_INGREDIENTS }

// domain/usecase/ValidateRecipeUseCase.kt
class ValidateRecipeUseCase @Inject constructor() {
  operator fun invoke(title: String, totalMinutes: Int, ingredients: List<String>): RecipeValidationResult =
    when {
      title.isBlank() -> RecipeValidationResult.BLANK_TITLE
      title.length > MAX_TITLE_LENGTH -> RecipeValidationResult.TITLE_TOO_LONG
      totalMinutes !in MIN_MINUTES..MAX_MINUTES -> RecipeValidationResult.MINUTES_OUT_OF_RANGE
      ingredients.none { it.isNotBlank() } -> RecipeValidationResult.NO_INGREDIENTS
      else -> RecipeValidationResult.VALID
    }

  companion object {
    const val MAX_TITLE_LENGTH = 80
    const val MIN_MINUTES = 1
    const val MAX_MINUTES = 600
  }
}
```

The `else` there is a `when` with no subject over booleans, not over a sealed type of ours, so the `AGENTS.md` rule about `else` does not apply.

## References

- Project rules: `AGENTS.md` (domain layer, null safety and types, testing)
- Test style: `app/src/test/kotlin/com/example/cookbook/data/repository/DefaultSettingsRepositoryTest.kt`
- Result-type style: `app/src/main/kotlin/com/example/cookbook/domain/model/DataResult.kt` (`DataError`), `Difficulty.kt`
- Sibling plans: `docs/plan/2026-11-17-feat-favourites-only-setting-plan.md`
