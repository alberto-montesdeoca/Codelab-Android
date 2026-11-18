## Test Quality Review

### Coverage Summary
- Test run: Not run. No Java runtime on this machine (`./gradlew` fails with "Unable to locate a Java Runtime"). Findings come from reading the code.
- Coverage: not measured (no coverage tooling configured for unit tests that I could run).
- Files with tests: 2/2 changed logic units (GetCookbookStatsUseCase, RecipeWithCuisine.toDomain via DefaultRecipeRepositoryTest).
- Missing test files: none. `CookbookStats`, `Recipe` and `sampleRecipe` are plain data and a fixture; they need no test of their own.

### State Management Test Quality
No ViewModel changed in scope.

- `GetCookbookStatsUseCaseTest`: Issues found
  - Uses the project's fake (`FakeRecipeRepository`), no mocking library. Follows AGENTS.md rule 4.
  - Covers empty, normal, fractional average and flow failure. Good set of cases.
  - Does not cover "keeps them up to date as the recipes change", which the use case KDoc promises. The fake keeps its `MutableStateFlow` private, so no test can push a second list.
  - `threeRecipes_countsTotalFavouritesAndAverageMinutes` asserts three figures in one equality, so it has three reasons to fail.
  - Class-level `repository`/`useCase` are used by only two of four tests; two tests build their own. Pick one style.
  - `recipesFailure_propagatesToCollector` hand-rolls try/catch where `assertFailsWith` states the intent directly.
  - The `sumOf { it.totalMinutes.toLong() }` widening guards against Int overflow but no test pins it.

- `DefaultRecipeRepositoryTest`: Pass with a small gap
  - New `favouriteEntity_mapsToFavouriteRecipe` asserts the true case. The false case is covered only indirectly by `storedRecipe_mapsToDomainModel`, which compares a whole `Recipe` that relies on the `isFavourite = false` default.
  - `entity(isFavourite = ...)` helper extension is consistent with the file.

### UI Component Test Quality
No UI changed in scope.

### Anti-Patterns Found
- None of the listed hard anti-patterns (no tautologies, no empty tests, no mocks of the class under test).

### Recommendations
1. Add a test that the stats flow re-emits when the repository's recipes change. Give `FakeRecipeRepository` a public way to update the stored list.
2. Split the three-figure assertion so each test fails for one reason.
3. Assert the non-favourite mapping explicitly.

### Verdict
Fix 1 issue before merging (missing re-emission test); the rest are suggestions. Tests could not be run here (no JDK), so run `./gradlew testDebugUnitTest` before merging.
