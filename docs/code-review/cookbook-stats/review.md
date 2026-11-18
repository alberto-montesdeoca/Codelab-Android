# Code Review — staged changes (cookbook stats use case)

10 findings · 🔴 0 critical · 🟡 1 important · 🔵 9 suggestions
Across 4 files. Agents: vgv-review-agent, architecture-review-agent, test-quality-review-agent, code-simplicity-review-agent. The architecture agent's returned findings block was an unfilled placeholder, so its two findings were recovered from its raw report. 2 dropped, not confirmed by the code.

## Findings Index

| ID | Severity | Rule | Location | Finding |
|----|----------|------|----------|---------|
| FINDING-01 | 🟡 Important | `tests/missing-reemission-test` | `app/src/test/kotlin/com/example/cookbook/domain/usecase/GetCookbookStatsUseCaseTest.kt` | Test that stats update when recipes change |
| FINDING-02 | 🔵 Suggestion | `vgv/domain-model-default-hides-omission` | `app/src/main/kotlin/com/example/cookbook/domain/model/Recipe.kt:12` | Remove default from Recipe.isFavourite |
| FINDING-03 | 🔵 Suggestion | `architecture/aggregate-in-query` | `app/src/main/kotlin/com/example/cookbook/domain/usecase/GetCookbookStatsUseCase.kt` | Consider a DAO aggregate for the cookbook stats |
| FINDING-04 | 🔵 Suggestion | `simplicity/yagni-unused-code` | `app/src/main/kotlin/com/example/cookbook/domain/usecase/GetCookbookStatsUseCase.kt:14` | Defer the use case until a ViewModel consumes it |
| FINDING-05 | 🔵 Suggestion | `simplicity/simplify-expression` | `app/src/main/kotlin/com/example/cookbook/domain/usecase/GetCookbookStatsUseCase.kt:22` | Simplify the average computation |
| FINDING-06 | 🔵 Suggestion | `tests/explicit-negative-case` | `app/src/test/kotlin/com/example/cookbook/data/repository/DefaultRecipeRepositoryTest.kt:105` | Assert the non-favourite mapping explicitly |
| FINDING-07 | 🔵 Suggestion | `tests/inconsistent-test-setup` | `app/src/test/kotlin/com/example/cookbook/domain/usecase/GetCookbookStatsUseCaseTest.kt:35` | Use one setup style for the repository fake |
| FINDING-08 | 🔵 Suggestion | `tests/one-reason-to-fail` | `app/src/test/kotlin/com/example/cookbook/domain/usecase/GetCookbookStatsUseCaseTest.kt:37` | Split the three-figure stats assertion |
| FINDING-09 | 🔵 Suggestion | `simplicity/redundant-test` | `app/src/test/kotlin/com/example/cookbook/domain/usecase/GetCookbookStatsUseCaseTest.kt:53` | Drop the failure-propagation test |
| FINDING-10 | 🔵 Suggestion | `tests/idiomatic-failure-assertion` | `app/src/test/kotlin/com/example/cookbook/domain/usecase/GetCookbookStatsUseCaseTest.kt:57` | Replace hand-written try/catch with assertFailsWith |

## Important

### FINDING-01 · `tests/missing-reemission-test` · `GetCookbookStatsUseCaseTest.kt`
Test that stats update when recipes change.
- **Why**: The use case KDoc promises it keeps the figures up to date, but every test reads only the first emission, and `FakeRecipeRepository` keeps its `MutableStateFlow` private. Note: the plan lists a re-emission test and a fake mutator as a non-goal, so applying this is a scope decision.
- **Fix**: Add a public setter on `FakeRecipeRepository` and a test that asserts a second `CookbookStats` after the change, or drop the KDoc claim.
- **Reported by**: test-quality-review-agent · [details](raw/test-quality-review.md)

## Suggestions

### FINDING-02 · `vgv/domain-model-default-hides-omission` · `Recipe.kt:12`
Remove default from Recipe.isFavourite.
- **Why**: A default lets a mapper or fixture omit the field and still compile, silently miscounting favourites. The plan chose the default on purpose, to keep existing call sites compiling.
- **Fix**: Drop the default and pass `isFavourite = false` explicitly in the one `Recipe(...)` call in `DefaultRecipeRepositoryTest`.
- **Reported by**: vgv-review-agent, architecture-review-agent, code-simplicity-review-agent · [details](raw/vgv-review.md)

### FINDING-03 · `architecture/aggregate-in-query` · `GetCookbookStatsUseCase.kt`
Consider a DAO aggregate for the cookbook stats.
- **Why**: Each emission maps every joined row and aggregates in memory, while AGENTS.md says to filter in the query.
- **Fix**: If the list grows, expose COUNT/AVG through the DAO and repository. Acceptable as is for this scope.
- **Reported by**: architecture-review-agent · [details](raw/architecture-review.md)

### FINDING-04 · `simplicity/yagni-unused-code` · `GetCookbookStatsUseCase.kt:14`
Defer the use case until a ViewModel consumes it.
- **Why**: Nothing outside its own test references the use case or `CookbookStats`. The plan makes this an explicit non-goal.
- **Fix**: Land it with the ViewModel that uses it, or keep it and add the first consumer soon.
- **Reported by**: code-simplicity-review-agent · [details](raw/code-simplicity-review.md)

### FINDING-05 · `simplicity/simplify-expression` · `GetCookbookStatsUseCase.kt:22`
Simplify the average computation.
- **Why**: The `toLong`/`toDouble` chain is noisier than needed. The plan chose it deliberately to rule out overflow.
- **Fix**: Use `recipes.sumOf { it.totalMinutes.toDouble() } / recipes.size`.
- **Reported by**: code-simplicity-review-agent · [details](raw/code-simplicity-review.md)

### FINDING-06 · `tests/explicit-negative-case` · `DefaultRecipeRepositoryTest.kt:105`
Assert the non-favourite mapping explicitly.
- **Why**: Only the true case is asserted. False is covered indirectly by a whole-object comparison that relies on the `Recipe` default.
- **Fix**: Add a `nonFavouriteEntity_mapsToNonFavouriteRecipe` test with `assertFalse`.
- **Reported by**: test-quality-review-agent · [details](raw/test-quality-review.md)

### FINDING-07 · `tests/inconsistent-test-setup` · `GetCookbookStatsUseCaseTest.kt:35`
Use one setup style for the repository fake.
- **Why**: The class holds a shared `repository`/`useCase`, yet two tests build their own, so the shared fields serve only two of four tests.
- **Fix**: Move seeding into a helper such as `useCaseWith(recipes)` and drop the unused shared fields.
- **Reported by**: test-quality-review-agent · [details](raw/test-quality-review.md)

### FINDING-08 · `tests/one-reason-to-fail` · `GetCookbookStatsUseCaseTest.kt:37`
Split the three-figure stats assertion.
- **Why**: One equality over total, favourites and average gives the test three reasons to fail. The plan specifies this combined test by name.
- **Fix**: Write separate tests that each assert one figure.
- **Reported by**: test-quality-review-agent · [details](raw/test-quality-review.md)

### FINDING-09 · `simplicity/redundant-test` · `GetCookbookStatsUseCaseTest.kt:53`
Drop the failure-propagation test.
- **Why**: It verifies `Flow.map` behaviour, not use-case logic. The plan added it on purpose to pin the "no catch" decision.
- **Fix**: Delete it, or reduce it to a single `assertFailsWith`.
- **Reported by**: code-simplicity-review-agent · [details](raw/code-simplicity-review.md)

### FINDING-10 · `tests/idiomatic-failure-assertion` · `GetCookbookStatsUseCaseTest.kt:57`
Replace hand-written try/catch with assertFailsWith.
- **Why**: The manual try/catch with a null sentinel hides the intent. The agent also notes the `Long` overflow guard has no test.
- **Fix**: Use `assertFailsWith<IOException> { useCase().first() }`, which needs `kotlin.test` on the test classpath, then `assertSame(failure, thrown)`.
- **Reported by**: test-quality-review-agent · [details](raw/test-quality-review.md)

## Dropped findings

The code did not confirm them, so they were not numbered or acted on.

| Agent | Location | Finding | Quote | Reason |
|-------|----------|---------|-------|--------|
| vgv-review-agent | `app/src/test/kotlin/com/example/cookbook/domain/usecase/GetCookbookStatsUseCaseTest.kt:153` | Unify use case construction in tests | `  private val useCase = GetCookbookStatsUseCase(repository)` | The file has 67 lines and the quote is at line 15, more than two lines from the cited line |
| vgv-review-agent | `app/src/main/kotlin/com/example/cookbook/domain/usecase/GetCookbookStatsUseCase.kt:86` | Land a consumer for the new use case | `class GetCookbookStatsUseCase @Inject constructor(private val recipeRepository: RecipeRepository) {` | The file has 25 lines and the quote is at line 14, more than two lines from the cited line |

## Why this matters

No Critical issues: the layering, nullability and error handling follow AGENTS.md. Most of the findings are test-style preferences and decisions the plan already made. The one real question is FINDING-01: the use case says it stays live, and no test proves it.
