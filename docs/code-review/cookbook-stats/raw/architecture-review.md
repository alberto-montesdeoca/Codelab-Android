## Architecture Review

Stack detected: Kotlin, Compose, Hilt, Room 3, Navigation 3 (AGENTS.md). Staged diff reviewed. No companion Android-architecture skills apply beyond AGENTS.md; no project-local `.claude/skills` consulted.

### Layer Separation
- Violations found: 0
  - `domain/usecase/GetCookbookStatsUseCase.kt` imports only `domain.model`, `domain.repository`, `javax.inject` and coroutines. No android, androidx, data or ui imports.
  - `domain/model/CookbookStats.kt` has no imports.
  - `data/local/RecipeWithCuisine.kt` maps entity to domain at the boundary (rule 3: one model per layer, map at the boundary).
- Clean files: all seven in scope.

### State Management Assessment
- No ViewModel or screen is in scope. The use case has no consumer yet (plan non-goal). Nothing to assess against rules 1, 2 and 5.
- GetCookbookStatsUseCase: Correct. Depends on the `RecipeRepository` interface via constructor injection, no concrete class, no blanket catch, so failures and CancellationException propagate. `RecipeRepository` is already bound, so no Hilt module change is needed.
- CookbookStats: Correct. Immutable data class of plain Kotlin types; the UI owns formatting.

### Dependency Direction
- Direction violations: 0
  - ui (future) -> domain/usecase -> domain/repository (interface) <- data/repository. One way, no cycles.
  - Domain use case does not touch Room, DAO or DTO types.
- Clean dependencies: all.

### Package Structure
- Single module (`app`); layout follows `domain/model`, `domain/usecase`, `data/local`.
- Tests: use case test in `app/src/test/.../domain/usecase`, uses the shared `FakeRecipeRepository` (no mocking library, rule 4). Success and failure paths covered. The mapper test sits in `DefaultRecipeRepositoryTest` with real in-memory Room.
- No schema change; `app/schemas/` untouched.

### Findings
1. Suggestion: `Recipe.isFavourite` has a default of `false`. The prerequisite bug fixed here (mapper dropped the flag) compiled silently for the same reason. A default on a domain model lets any future mapper or constructor call omit the flag unnoticed. The plan chose the default to keep existing call sites compiling; those are `sampleRecipe` and tests. Drop the default and pass it explicitly in the mapper and the sample.
2. Suggestion: the use case loads every `Recipe` (joined with cuisine) and aggregates in memory on each emission. AGENTS.md says to filter and sort in the query, and Room is the source of truth. For a small cookbook this is fine; if the list grows, add a DAO aggregate query (`COUNT`, `SUM`, `AVG` over listed columns) and a repository stats flow. Acceptable now as a non-blocking note.

### Verdict
Architecture is clean. No violations; 2 suggestions.
