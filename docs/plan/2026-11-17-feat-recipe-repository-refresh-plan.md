---
title: "feat: recipe repository with offline-first refresh"
type: feat
date: 2026-11-17
---

## feat: recipe repository with offline-first refresh - Standard

## Overview

Give `RecipeRepository` a `refresh()` that downloads every page of recipes from the API and saves
them into Room in one write. Reads stay what they are today: `recipes` is a `Flow<List<Recipe>>`
built only from the database. A failed refresh returns the typed `DataError` and never touches
what is stored, so the stored recipes stay readable.

The work is the interface change, the implementation with constructor injection, a mapper from DTO
to the DAO's `ServerRecipe`, and the test doubles: one shared `FakeRecipeRepository` backed by a
`MutableStateFlow`, a `FakeCookbookApi` that serves pages, and a working server-batch save in
`FakeRecipeDao`.

## Problem Statement / Motivation

The database, the network client (`CookbookApi`, `safeApiCall`, `DataError`) and the DAO batch save
(`saveServerRecipes`) exist, but nothing connects them. The repository can only read, so the
database can never be filled from the server. AGENTS.md rule 3 makes Room the source of truth:
the network writes into the database and the UI observes the database. This plan is that link.

The DAO plan left two hand-offs to this step: the batch input holder `ServerRecipe` needs a mapper
(`RecipeDtoMapper.kt` says "The sync step replaces this with a DTO-to-entity mapper"), and
`FakeRecipeDao` throws on the batch save until a caller needs it.

## Decisions

Made by the user during planning:

| Decision | Choice | Consequence |
|---|---|---|
| Fake name | `FakeRecipeRepository` | Follows the interface name and AGENTS.md (`Fake<Name>Repository`), not the `FakeRecipesRepository` spelling in the task. It replaces the private copy in `MainScreenViewModelTest`. |
| Branch | Stay on `main` | No feature branch. Commit the two phases in order (the plan file goes in the Phase 1 commit) and branch from the result before opening a pull request. |

Carried over from the DAO plan (`2026-11-17-feat-recipe-dao-reads-writes-plan.md`): a recipe missing
from a later batch is kept (refresh only inserts and updates, no pruning), and a blank cuisine is
stored as "Other" (the DAO does this, so the mapper passes the cuisine through).

Defaults adopted from the flow analysis and plan review (review these; none contradicts a user decision):

| Default | Reason |
|---|---|
| `refresh()` returns `DataResult<Unit>`. There is no error flow and no `isRefreshing` flow. | AGENTS.md allows one `StateFlow` per ViewModel and no extra flows. The ViewModel step tracks "refreshing" around the suspend call and folds the error into its `uiState`. |
| Download every page first, then save once. | One `saveServerRecipes` call is one transaction, so a refresh is all or nothing: a failure on any page leaves the database as it was. The cost is holding every page in memory, fine for DummyJSON's 50 recipes. |
| Any page failing aborts the refresh and returns that page's `DataError`. | `safeApiCall` already maps `IOException`, `HttpException` and `SerializationException` to `OFFLINE`, `SERVER_ERROR` and `BAD_DATA`. 4xx and 5xx both become `SERVER_ERROR`; accepted. |
| Page size is a private constant of 30, starting at `skip = 0`. | 30 is DummyJSON's own default. It is a positive literal, so the `limit = 0` ("return everything") trap in `CookbookApi` cannot be hit. |
| Stop when the number of recipes received reaches the latest `total`. Read `total` from every page. | The task says to use the total from the response. Re-reading it ends the loop on the newest value if it changes mid-refresh. `total = 0` is a plain `Success` after one request. |
| A page with no recipes while fewer than `total` have arrived is `Failure(BAD_DATA)` and nothing is saved. | The server contradicted itself, and `Success` would hide a partial set. The check also guarantees the loop ends: each page must add at least one recipe, so no page cap is needed. |
| A database failure while saving propagates. It is not mapped to a `DataError`. | `DataError` describes the server. Mapping storage errors needs a new enum value and a UI answer. AGENTS.md forbids a blanket catch, and `CancellationException` must propagate. |
| No injected dispatcher. The KDoc of `refresh()` says it is main-safe because the calls it makes are. | `getRecipes` (Retrofit) and `saveServerRecipes` (Room) are `suspend` calls that move themselves off the main thread, and mapping 50 DTOs is trivial. |
| `DefaultRecipeRepository` and `RepositoryModule` become `internal`. | The constructor takes `CookbookApi`, which is `internal`. `NetworkModule` is already an `internal` Hilt module. The UI only sees the public `RecipeRepository`. |
| `RecipeDto.toDomain()` is deleted and replaced by `RecipeDto.toServerRecipe()` in the same file. | Its KDoc flags it as wrong: it puts the **server** id in `RecipeId`. Only its tests call it. |
| The mapper stores `difficulty` as `toDifficulty().name`. | `RecipeWithCuisine.toDomain()` matches enum names exactly and case-sensitively, so a raw `"Easy"` would read back as `UNKNOWN`. An unknown server value is stored as `UNKNOWN`, as it is mapped today. |
| `FakeRecipeDao` does not override `saveServerRecipes`. It implements the DAO's six protected helpers instead, so the real trim, "Other" and per-recipe loop run in the fake. | One copy of the batch rules, so the fake cannot drift. The upsert helper keeps the local id, `isFavourite` and `createdByUser` of an existing remote id. The cuisine helpers match names ignoring case and give new ids above the current maximum. The two child-delete helpers do nothing, and ingredients and steps are not modelled. |
| The shared fake lives in `app/src/test`. | Nothing under `src/main` or `src/androidTest` needs it yet: screens take plain data. |

## Proposed Solution

```kotlin
// Sketch of the public surface only.
interface RecipeRepository {
  val recipes: Flow<List<Recipe>>                 // exists: from the database only
  suspend fun refresh(): DataResult<Unit>         // new
}
```

`DefaultRecipeRepository` (`internal`, `@Inject constructor(recipeDao: RecipeDao, api: CookbookApi)`):

1. Request pages with `limit = 30` and `skip` set to the number of recipes received so far, each
   through `safeApiCall`.
2. On `Failure`, return it at once. An empty page while fewer than `total` recipes have arrived
   returns `Failure(BAD_DATA)`.
3. Stop when the received count reaches the latest `total`.
4. Map every DTO with `toServerRecipe()` and call `recipeDao.saveServerRecipes` once.
5. Return `Success(Unit)`.

`recipes` is unchanged. Because it only reads the database, a failed refresh needs no special path:
the stored recipes are still emitted.

### Files

Under `app/src/main/kotlin/com/example/cookbook/` unless noted.

- `domain/repository/RecipeRepository.kt`: add `refresh()`. The KDoc states the contract: `Success` means the database was updated, `Failure` means nothing was written, unexpected storage failures propagate as exceptions, and the call is main-safe because the calls it makes are.
- `data/repository/DefaultRecipeRepository.kt`: new constructor argument and `refresh()`. `internal`.
- `data/repository/RepositoryModule.kt`: `internal`.
- `data/network/RecipeDtoMapper.kt`: remove `toDomain()`, add `toServerRecipe()`, keep `toDifficulty()`.
- Tests under `app/src/test/kotlin/com/example/cookbook/`:
  - `data/network/RecipeDtoMapperTest.kt`: `toDomain` tests replaced by `toServerRecipe` tests; the difficulty tests stay.
  - `data/local/FakeRecipeDao.kt`: the six helper overrides described above replace their throwing stubs, the `saveServerRecipes` override is removed, and the cuisine map becomes mutable, seeded from the constructor argument. Update the class KDoc, which says writes no caller uses yet throw.
  - `data/network/FakeCookbookApi.kt` (new, `internal class`): serves a list of recipes by `limit` and `skip` with `total` set to the list size unless overridden. It records every request and can throw a given exception on the nth call (the real `IOException` or `HttpException`, so `safeApiCall`'s mapping runs). A `total` larger than the list gives an empty page.
  - `domain/repository/FakeRecipeRepository.kt` (new): constructor takes the initial recipes (default empty); a `MutableStateFlow` behind `recipes`; a settable `refreshResult` defaulting to `Success(Unit)`.
  - `data/repository/DefaultRecipeRepositoryTest.kt`: new refresh tests; the constructor call gains the API.
  - `ui/main/MainScreenViewModelTest.kt`: use the shared fake and delete the private one.

## Technical Considerations

- **Architecture:** the UI depends on the `RecipeRepository` interface only. DTO, `ServerRecipe`, entity and domain stay four separate models with mapping at each boundary (rule 3).
- **Ids:** `RecipeId` is the local id on every read. The server id is only the DAO's merge key.
- **Empty state:** offline with an empty database returns `Failure` and an empty list. The UI cannot yet tell "empty" from "never loaded"; the ViewModel step decides how to show that.
- **Test technique:** repository tests run on the JVM with `runTest` and read `recipes` with `first()`, as the existing tests do. The stubbed API serves 70 generated recipes with zero-padded titles (`Recipe 01` and so on), so a page size of 30 gives pages of 30, 30 and 10. `FakeRecipeDao` returns rows in insertion order and the real DAO sorts by title, so tests compare titles as a set, not as a sequence.

## Implementation Phases

### Phase 1: Mapper and fake DAO

- **Status:** Done
- **Scope:** Replace `RecipeDto.toDomain()` with `toServerRecipe()` and its tests. Make `FakeRecipeDao` run the real batch save through its helpers. The interface and the repository are untouched.
- **Files touched:** `app/src/main/kotlin/com/example/cookbook/data/network/RecipeDtoMapper.kt`, `app/src/test/kotlin/com/example/cookbook/data/network/RecipeDtoMapperTest.kt`, `app/src/test/kotlin/com/example/cookbook/data/local/FakeRecipeDao.kt`, `docs/plan/2026-11-17-feat-recipe-repository-refresh-plan.md`
- **Acceptance criteria:** The mapper tests pass: fields map one to one, `instructions` become steps, difficulty is stored as the enum name, an unknown difficulty is stored as `UNKNOWN`. The existing `DefaultRecipeRepositoryTest` still passes against the changed fake. Nothing calls `toDomain()` on a DTO any more (the build proves it). The fake's batch behaviour is first exercised by Phase 2.
- **Validation:** `./gradlew assembleDebug testDebugUnitTest lint`

### Phase 2: Contract, implementation and shared fake

- **Status:** Done
- **Scope:** Add `refresh()` to the interface and implement it in `DefaultRecipeRepository` with the new constructor argument. Make the class and module `internal`. Add `FakeCookbookApi` and `FakeRecipeRepository`, and use the latter in `MainScreenViewModelTest`. Write the tests first.
- **Files touched:** `app/src/main/kotlin/com/example/cookbook/domain/repository/RecipeRepository.kt`, `app/src/main/kotlin/com/example/cookbook/data/repository/DefaultRecipeRepository.kt`, `app/src/main/kotlin/com/example/cookbook/data/repository/RepositoryModule.kt`, `app/src/test/kotlin/com/example/cookbook/data/network/FakeCookbookApi.kt`, `app/src/test/kotlin/com/example/cookbook/domain/repository/FakeRecipeRepository.kt`, `app/src/test/kotlin/com/example/cookbook/data/repository/DefaultRecipeRepositoryTest.kt`, `app/src/test/kotlin/com/example/cookbook/ui/main/MainScreenViewModelTest.kt`
- **Acceptance criteria:** The tests listed below pass, including the two "done when" tests. The app builds with Hilt, so the `internal` module and class still bind. The repository has no blanket `catch` and no `runCatching`.
- **Validation:** `./gradlew assembleDebug testDebugUnitTest lint`

### Tests for Phase 2 (`DefaultRecipeRepositoryTest`)

Each uses `FakeCookbookApi` and `FakeRecipeDao`, and asserts one behaviour.

- `refresh_withThreePages_readsEveryRecipeFromTheRepository`: 70 recipes, so three pages. Returns `Success`; `recipes.first()` has 70 recipes whose titles equal the served titles, with 70 distinct ids. **Done-when 1.**
- `refresh_requestsEachPageOnce_withPositiveLimit`: the recorded requests are `skip` 0, 30 and 60, and every `limit` is 30.
- `refresh_whenTotalIsAMultipleOfPageSize_makesNoTrailingRequest`: 60 recipes gives two requests.
- `refresh_whenApiFails_returnsTheTypedError`: seed with a successful refresh, then fail the API with an `HttpException`. The result is `Failure(SERVER_ERROR)`. **Done-when 2, part 1.**
- `refresh_whenApiFails_keepsStoredRecipes`: same setup; `recipes.first()` equals what the first refresh stored. **Done-when 2, part 2.**
- `refresh_whenALaterPageFails_savesNothing`: the third request fails on an empty database; no recipe is stored.
- `refresh_whenPageIsEmptyBeforeTotal_returnsBadData_andSavesNothing`: `total` is larger than the list.
- `refresh_twice_doesNotDuplicateRecipes_andKeepsLocalIds`

`MainScreenViewModelTest` keeps its one test, now on the shared fake.

## Success Criteria

```success-criteria
GOAL: RecipeRepository can refresh the database from every page of the API, always reads recipes from the database as domain models, and reports API failures as a typed DataError while keeping the stored recipes.

SUCCESS CRITERIA:
- The app builds, unit tests pass and lint is clean | verify: ./gradlew assembleDebug testDebugUnitTest lint
- A refresh against a stubbed API serving three pages stores every recipe, and the repository then returns all of them | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.data.repository.DefaultRecipeRepositoryTest.refresh_withThreePages_readsEveryRecipeFromTheRepository"
- When the API fails, refresh returns the typed error and the stored recipes are still returned | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.data.repository.DefaultRecipeRepositoryTest.refresh_whenApiFails_*"
- A failure on a later page writes nothing | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.data.repository.DefaultRecipeRepositoryTest.refresh_whenALaterPageFails_savesNothing"
- The interface declares the refresh contract, and the implementation neither swallows exceptions broadly nor uses runCatching | verify: grep -q "suspend fun refresh(): DataResult<Unit>" app/src/main/kotlin/com/example/cookbook/domain/repository/RecipeRepository.kt && ! grep -nE "catch \(\w+: *(kotlin\.)?(Exception|Throwable)\)|runCatching" app/src/main/kotlin/com/example/cookbook/data/repository/DefaultRecipeRepository.kt
- One shared fake exists and the private copy is removed | verify: test -f app/src/test/kotlin/com/example/cookbook/domain/repository/FakeRecipeRepository.kt && ! grep -n "private class FakeRecipeRepository" app/src/test/kotlin/com/example/cookbook/ui/main/MainScreenViewModelTest.kt

NON-GOALS:
- ViewModel, UI state, pull-to-refresh, an `isRefreshing` signal, or deciding when refresh runs
- Deleting server recipes that disappeared from the server (pruning)
- Serialising or de-duplicating overlapping refreshes: saving is an idempotent upsert, so overlap only wastes bandwidth
- Mapping database exceptions to a `DataError`, or adding a `DataError` value
- Telling 4xx from 5xx, or retry and backoff
- A schema change, a database version bump, or any change to `RecipeDao`
- Making the page size configurable
- A cancellation test: cancellation is guarded by the no-blanket-catch check above

VERIFICATION COMMAND: ./gradlew assembleDebug testDebugUnitTest lint && grep -q "suspend fun refresh(): DataResult<Unit>" app/src/main/kotlin/com/example/cookbook/domain/repository/RecipeRepository.kt && ! grep -nE "catch \(\w+: *(kotlin\.)?(Exception|Throwable)\)|runCatching" app/src/main/kotlin/com/example/cookbook/data/repository/DefaultRecipeRepository.kt && test -f app/src/test/kotlin/com/example/cookbook/domain/repository/FakeRecipeRepository.kt && ! grep -n "private class FakeRecipeRepository" app/src/test/kotlin/com/example/cookbook/ui/main/MainScreenViewModelTest.kt
```

## Dependencies & Risks

- **Hilt and `internal`:** should work, since `NetworkModule` is already `internal`. `assembleDebug` in Phase 2 shows any problem.
- **Fake fidelity:** `FakeRecipeDao` does not model ingredients, steps or ordering, and the refresh tests say nothing about them. `RecipeDaoTest` owns them. Existing `DefaultRecipeRepositoryTest` cases pass cuisine ids by hand and must keep passing unchanged.
- **Fake location:** AGENTS.md wants the fake reused in UI tests and previews. The first `@Preview` or `androidTest` that needs a repository is the trigger to move it to a source set shared with `src/main` or `src/androidTest`.
- **No caller yet:** until the ViewModel step calls `refresh()`, the database is never filled in the running app. This is intended.
- **Total drift:** a server that adds or removes recipes between two page requests can make a page repeat or skip one. The upsert hides a repeat; a skipped recipe arrives on the next refresh. Accepted.
- **Pages held in memory:** fine at 50 recipes. A much larger catalogue would need a per-page save, which gives up the all-or-nothing refresh.

## References & Research

- Existing pieces: `domain/repository/RecipeRepository.kt`, `data/repository/DefaultRecipeRepository.kt`, `data/network/CookbookApi.kt`, `data/network/SafeApiCall.kt`, `domain/model/DataResult.kt`, `data/local/RecipeDao.kt` (`saveServerRecipes` and its protected helpers), `data/local/ServerRecipe.kt`.
- Test patterns to follow: `app/src/test/kotlin/com/example/cookbook/data/repository/DefaultRecipeRepositoryTest.kt`, `app/src/test/kotlin/com/example/cookbook/data/local/FakeRecipeDao.kt`, `app/src/test/kotlin/com/example/cookbook/data/network/SafeApiCallTest.kt`.
- Earlier plans: `docs/plan/2026-11-16-feat-database-schema-plan.md`, `docs/plan/2026-11-17-feat-recipe-dao-reads-writes-plan.md`.
- Related commits: `ae62ea1` recipe DAO reads and writes, `3dbc19a` typed network errors, `00f0ce8` recipes API client.
- No external research: no new dependency or API, so the project's own patterns were enough.
