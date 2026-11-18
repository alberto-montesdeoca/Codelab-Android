## VGV Code Review

### Summary
Small, well-scoped change that follows AGENTS.md closely. The use case depends on the `RecipeRepository` interface, has no blanket catch, returns a raw `Double`, and uses fakes with no mocking library. The mapper change is covered by a new repository test. The DAO query already selects `is_favourite`, and no Room schema changes. No critical or important issues. Three suggestions below. Ready to merge.

### Critical
None.

### Important
None.

### Suggestions
- **app/src/main/kotlin/com/example/cookbook/domain/model/Recipe.kt:12** - `isFavourite` defaults to `false`.
  - Suggestion: A default on a domain model lets a mapper or fixture omit the field and still compile, silently counting a favourite as not a favourite (the stats would be wrong). Today the new mapper test guards it, but the existing full-`Recipe` equality test at DefaultRecipeRepositoryTest.kt:85 also omits it. Drop the default and pass the value explicitly in that one call site.
- **app/src/test/kotlin/com/example/cookbook/domain/usecase/GetCookbookStatsUseCaseTest.kt:153** - Tests mix a shared `useCase` field with ad hoc `GetCookbookStatsUseCase(cookbook)` instances.
  - Suggestion: Pick one style. Build the repository and use case inside each test via a small helper, or keep the field only for the empty case and the failure case. Minor readability.
- **app/src/main/kotlin/com/example/cookbook/domain/usecase/GetCookbookStatsUseCase.kt:86** - No caller exists yet; the "shared by two screens" justification for a domain use case is unverifiable in this diff.
  - Suggestion: Keep, since AGENTS.md allows shared logic and this computes figures rather than forwarding. Land the first consumer soon so the use case does not sit unused.

### Simplicity Assessment
- Lines that could be removed: 0
- Unnecessary abstractions: none
- YAGNI violations: none (use case has no caller yet, see suggestion)
- Complexity verdict: Already minimal

### Testing Assessment
- New code with tests: complete (use case, mapper)
- Test quality: Meaningful (empty, normal, fractional average, failure propagation)
- State management test coverage: n/a (no ViewModel)
- UI component test coverage: n/a (no UI)
- Not covered, and listed as a plan non-goal: re-emission when recipes change.
