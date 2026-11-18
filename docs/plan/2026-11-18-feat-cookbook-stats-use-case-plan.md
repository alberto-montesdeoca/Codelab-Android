---
title: "feat: cookbook stats use case"
type: feat
date: 2026-11-18
---

## feat: cookbook stats use case - Minimal

Add `GetCookbookStatsUseCase` in the domain layer. It reads `RecipeRepository.recipes` and returns a
`Flow<CookbookStats>` with the three header figures: total recipes, number of favourites and average
minutes. Two screens will use it, so it is shared logic and belongs in the domain layer.

One prerequisite: the domain `Recipe` has no favourite flag today. `RecipeEntity.isFavourite` is
stored, but `RecipeWithCuisine.toDomain()` drops it. The plan adds `isFavourite` to `Recipe` and maps
it, so the use case can count favourites from the repository alone.

No screen or ViewModel calls the use case yet. See Non-goals.

## Success Criteria

```success-criteria
GOAL: GetCookbookStatsUseCase turns the repository's recipe list into a Flow of CookbookStats (total, favourites, average minutes), with an average of 0.0 for an empty cookbook, covered by JVM tests for an empty cookbook and for three recipes.

SUCCESS CRITERIA:
- The app builds, unit tests pass and lint is clean | verify: ./gradlew assembleDebug testDebugUnitTest lint
- An empty cookbook gives total 0, favourites 0 and average 0.0 | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.domain.usecase.GetCookbookStatsUseCaseTest.emptyCookbook_hasZeroTotalFavouritesAndAverage"
- Three recipes (10, 20 and 30 minutes, two of them favourites) give total 3, favourites 2 and average 20.0 | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.domain.usecase.GetCookbookStatsUseCaseTest.threeRecipes_*"
- An error from the repository flow reaches the collector, and is not swallowed | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.domain.usecase.GetCookbookStatsUseCaseTest.recipesFailure_propagatesToCollector"
- A favourite row in the database reaches the domain as isFavourite = true | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.data.repository.DefaultRecipeRepositoryTest.favouriteEntity_mapsToFavouriteRecipe"
- Recipe carries isFavourite and the mapper sets it | verify: grep -q "val isFavourite: Boolean" app/src/main/kotlin/com/example/cookbook/domain/model/Recipe.kt && grep -q "isFavourite = recipe.isFavourite" app/src/main/kotlin/com/example/cookbook/data/local/RecipeWithCuisine.kt
- The use case returns a Flow and is built from the repository interface, not the concrete class | verify: grep -q "Flow<CookbookStats>" app/src/main/kotlin/com/example/cookbook/domain/usecase/GetCookbookStatsUseCase.kt && grep -q "RecipeRepository" app/src/main/kotlin/com/example/cookbook/domain/usecase/GetCookbookStatsUseCase.kt && ! grep -q "DefaultRecipeRepository" app/src/main/kotlin/com/example/cookbook/domain/usecase/GetCookbookStatsUseCase.kt
- The use case and CookbookStats import nothing from android or androidx | verify: test -f app/src/main/kotlin/com/example/cookbook/domain/usecase/GetCookbookStatsUseCase.kt && test -f app/src/main/kotlin/com/example/cookbook/domain/model/CookbookStats.kt && ! grep -nE "import (android|androidx)" app/src/main/kotlin/com/example/cookbook/domain/usecase/GetCookbookStatsUseCase.kt app/src/main/kotlin/com/example/cookbook/domain/model/CookbookStats.kt
- The use case has no blanket catch, so CancellationException is never swallowed | verify: ! grep -nE "catch" app/src/main/kotlin/com/example/cookbook/domain/usecase/GetCookbookStatsUseCase.kt
- No mocking library is added | verify: ! grep -riE "mockito|mockk" gradle/libs.versions.toml app/build.gradle.kts
- The tests are plain JVM tests in app/src/test, and nothing under androidTest mentions the use case | verify: test -f app/src/test/kotlin/com/example/cookbook/domain/usecase/GetCookbookStatsUseCaseTest.kt && ! grep -rq "GetCookbookStatsUseCase" app/src/androidTest
- No Room schema change: the exported schemas are untouched | verify: git diff --quiet HEAD -- app/schemas

NON-GOALS:
- Calling the use case from a ViewModel or screen, or building the header UI
- Formatting or rounding the average for display. The use case returns the raw `Double`, and the UI owns the format
- Sharing one flow between the two screens. Each ViewModel collects its own cold subscription, which is cheap for Room
- A way to favourite a recipe. `RecipeDao.setFavourite` exists, but no repository method or UI uses it yet
- A re-emission test and a mutator on `FakeRecipeRepository`. The use case is a single `map`, so Room's own re-emission is what keeps it live
- A Room schema change or migration. The column already exists

VERIFICATION COMMAND: ./gradlew assembleDebug testDebugUnitTest lint && grep -q "val isFavourite: Boolean" app/src/main/kotlin/com/example/cookbook/domain/model/Recipe.kt && grep -q "isFavourite = recipe.isFavourite" app/src/main/kotlin/com/example/cookbook/data/local/RecipeWithCuisine.kt && grep -q "Flow<CookbookStats>" app/src/main/kotlin/com/example/cookbook/domain/usecase/GetCookbookStatsUseCase.kt && grep -q "RecipeRepository" app/src/main/kotlin/com/example/cookbook/domain/usecase/GetCookbookStatsUseCase.kt && ! grep -q "DefaultRecipeRepository" app/src/main/kotlin/com/example/cookbook/domain/usecase/GetCookbookStatsUseCase.kt && test -f app/src/main/kotlin/com/example/cookbook/domain/model/CookbookStats.kt && ! grep -nE "import (android|androidx)" app/src/main/kotlin/com/example/cookbook/domain/usecase/GetCookbookStatsUseCase.kt app/src/main/kotlin/com/example/cookbook/domain/model/CookbookStats.kt && ! grep -nE "catch" app/src/main/kotlin/com/example/cookbook/domain/usecase/GetCookbookStatsUseCase.kt && ! grep -riE "mockito|mockk" gradle/libs.versions.toml app/build.gradle.kts && test -f app/src/test/kotlin/com/example/cookbook/domain/usecase/GetCookbookStatsUseCaseTest.kt && ! grep -rq "GetCookbookStatsUseCase" app/src/androidTest && git diff --quiet HEAD -- app/schemas
```

## Context

### Decisions

Defaults adopted from the request and the codebase (review these):

| Default | Reason |
|---|---|
| Add `val isFavourite: Boolean = false` as the **last** field of `Recipe`, and map `isFavourite = recipe.isFavourite` in `RecipeWithCuisine.toDomain()`. | "Number of favourites" computed "from the repository" needs the flag in the domain model, and the stored column is already there. Appending it last with a default keeps every existing `Recipe(...)` and `sampleRecipe(...)` call compiling. The alternative, a separate `favouriteCount` method on the repository, would split one list into two queries. |
| `CookbookStats(totalRecipes: Int, favouriteCount: Int, averageMinutes: Double)`, in `domain/model/`. | "A small data class". The average is a `Double`, so 20 minutes and 20.5 minutes are both exact, and the UI chooses how to show it. |
| An empty list gives `averageMinutes = 0.0`, with no division. | Requested: "an average of zero". |
| Every recipe counts toward the average, with no clamp or filter of zero or negative minutes. | The request says "average minutes" of the cookbook. Server data is not validated here, and hiding rows would make total and average disagree. If bad data shows up, the fix belongs in the mapper. |
| Sum the minutes as `Long`, then divide as `Double`. | One cheap line that removes any overflow doubt. |
| The use case has no `catch` and no `distinctUntilChanged`. | A repository failure propagates, as the repository contract says, and each ViewModel decides what to show. `MainScreenViewModel` already does this with `.catch`. `StateFlow` equality in the ViewModels already drops equal values. |
| `class GetCookbookStatsUseCase @Inject constructor(private val recipeRepository: RecipeRepository)` with `operator fun invoke(): Flow<CookbookStats>`, in the existing `domain/usecase/` package. | `AGENTS.md` says constructors only and depend on the interface. `RecipeRepository` is already bound in `RepositoryModule`, so no Hilt module change is needed. It follows `ValidateRecipeUseCase`. |

This use case meets the `AGENTS.md` rule that the domain layer holds "logic shared by more than one
screen": two screens will use it, and it computes figures, so it is not a forwarding wrapper.

No external research: pure Kotlin with no new dependency, API or secret.

### Files

New:

- `app/src/main/kotlin/com/example/cookbook/domain/model/CookbookStats.kt`
- `app/src/main/kotlin/com/example/cookbook/domain/usecase/GetCookbookStatsUseCase.kt`
- `app/src/test/kotlin/com/example/cookbook/domain/usecase/GetCookbookStatsUseCaseTest.kt`

Edited:

- `app/src/main/kotlin/com/example/cookbook/domain/model/Recipe.kt`: add `isFavourite`
- `app/src/main/kotlin/com/example/cookbook/data/local/RecipeWithCuisine.kt`: map `isFavourite`
- `app/src/main/kotlin/com/example/cookbook/domain/model/SampleRecipe.kt`: add `totalMinutes: Int = 35` and `isFavourite: Boolean = false` after the existing parameters, so `sampleRecipe(1, "Sample1")` still works. The file lives in `src/main` because previews use it.
- `app/src/test/kotlin/com/example/cookbook/data/repository/DefaultRecipeRepositoryTest.kt`: add an `isFavourite` parameter (default `false`) to the `entity(...)` helper, and one test

Not edited: `FakeRecipeRepository`. It already takes the initial list, which is all the tests need.

### Tests

Tests go first. Plain JUnit 4 with `runTest`, `FakeRecipeRepository` and `.first()`. No mocking library, and no `MainDispatcherRule`, since there is no ViewModel.

| Test | Setup | Expected |
|---|---|---|
| `emptyCookbook_hasZeroTotalFavouritesAndAverage` | `FakeRecipeRepository()` | `CookbookStats(0, 0, 0.0)` |
| `threeRecipes_countsTotalFavouritesAndAverageMinutes` | recipes of 10, 20 and 30 minutes, two with `isFavourite = true` | `CookbookStats(3, 2, 20.0)` |
| `recipesFailure_propagatesToCollector` | `recipesFailure` set to an `IOException` | collecting throws that exception |
| `favouriteEntity_mapsToFavouriteRecipe` (in `DefaultRecipeRepositoryTest`) | insert an entity with `isFavourite = true` | `recipes.first().single().isFavourite` is `true` |

The first two are the ones requested. The third pins the "no catch" decision, and the fourth covers the
mapper change, which no test covers today: without it, a mapper that forgets the field would still pass
every other test. Minutes of 10, 20 and 30 give an exact `20.0`, so `assertEquals` needs no delta.

`FakeRecipeDao.setFavourite` is not implemented, so the mapping test inserts a favourite entity
directly instead of calling it.

## MVP

For the shape only. `/build` writes the real code, and the tests go first.

```kotlin
// domain/model/CookbookStats.kt
data class CookbookStats(val totalRecipes: Int, val favouriteCount: Int, val averageMinutes: Double)

// domain/usecase/GetCookbookStatsUseCase.kt
class GetCookbookStatsUseCase @Inject constructor(private val recipeRepository: RecipeRepository) {
  operator fun invoke(): Flow<CookbookStats> =
    recipeRepository.recipes.map { recipes ->
      CookbookStats(
        totalRecipes = recipes.size,
        favouriteCount = recipes.count { it.isFavourite },
        averageMinutes =
          if (recipes.isEmpty()) 0.0 else recipes.sumOf { it.totalMinutes.toLong() }.toDouble() / recipes.size,
      )
    }
}
```

## References

- Project rules: `AGENTS.md` (domain layer, architecture rule 3, testing)
- Shape to follow: `app/src/main/kotlin/com/example/cookbook/domain/usecase/ValidateRecipeUseCase.kt`
- Repository contract: `app/src/main/kotlin/com/example/cookbook/domain/repository/RecipeRepository.kt`
- Mapper and entity: `data/local/RecipeWithCuisine.kt`, `data/local/RecipeEntity.kt`
- Fake: `app/src/test/kotlin/com/example/cookbook/domain/repository/FakeRecipeRepository.kt`
- Sibling plans: `docs/plan/2026-11-17-feat-validate-recipe-use-case-plan.md`, `docs/plan/2026-11-17-feat-recipe-repository-refresh-plan.md`
