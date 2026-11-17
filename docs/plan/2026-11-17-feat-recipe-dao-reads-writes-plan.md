---
title: "feat: recipe DAO reads and writes"
type: feat
date: 2026-11-17
---

## feat: recipe DAO reads and writes - Standard

## Overview

Add the queries the app needs to `RecipeDao`: all recipes sorted by title as a stream (exists, gets a
tie-break), one recipe by id as a stream, save a batch from the server, set the favourite flag, and
insert a user recipe. Reads return `Flow`, writes are `suspend`. Sorting happens in SQL.

The batch save is an upsert on `remote_id` that lists only the server-owned columns, so a refresh
can never reset `is_favourite` or touch a user recipe.

No repository, sync, network or UI change is part of this plan.

## Problem Statement / Motivation

The schema from `2026-11-16-feat-database-schema-plan.md` exists, but the DAO can only insert rows
one at a time and read the list. The sync step (Room is the source of truth, AGENTS.md rule 3) needs
a write that refreshes server data without losing favourites, and the favourites and add-recipe
features need the other writes. The previous plan carried two obligations forward: the "Sync
hazard" (`@Upsert` matches the primary key only; `REPLACE` deletes the row and its children) and
"the step that adds a user recipe must enforce `created_by_user = 1` implies `remote_id IS NULL`".
This plan discharges both.

## Decisions

Made by the user during planning:

| Decision | Choice | Consequence |
|---|---|---|
| Recipe missing from a later batch | Keep it | The batch is insert-or-update only. No pruning in this step. |
| Server recipe with a blank cuisine | Store under a cuisine named "Other" | Found or created like any cuisine. The DAO trims the name first. |
| User recipe's cuisine | Existing cuisine id | An unknown id throws and nothing is stored. |
| Branch | Stay on `main` | No feature branch was created. Commit the two phases in order, and create a branch from the result before opening a pull request. |

Defaults adopted from the flow analysis, research and plan review (review these; none contradicts a user decision):

| Default | Reason |
|---|---|
| `RecipeDao` becomes an `abstract class`. | `@Transaction` on a method with a body is documented for abstract-class DAOs; for interfaces in Room 3 it is not. Repositories still receive it by constructor injection as today. `FakeRecipeDao` extends it, and its existing constructor argument is kept. |
| The batch input is a `data/local` holder `ServerRecipe`: recipe fields, `cuisineName`, ingredient and step text lists. | The batch needs a cuisine *name* and child *text*, which no single entity carries. The DAO never imports `RecipeDto`; the later sync mapper builds the holder. |
| The batch save is one `@Transaction`. | Observers see the list before or after the refresh, never half of it. |
| Refresh = `INSERT ... ON CONFLICT(remote_id) DO UPDATE SET <server columns only>`, then delete and re-insert the recipe's ingredients and steps. | Keeps the local `id`, `is_favourite` and `created_by_user`. Delete-then-insert is needed because of `UNIQUE(recipe_id, position)`, and it lets a shorter list replace a longer one. A duplicate `remote_id` in one batch simply updates the same row, so the last one wins without extra code. |
| New server rows get `is_favourite = 0` and `created_by_user = 0` from literals in the SQL. | Neither comes from the server. |
| `setFavourite(id, value)` takes an explicit value and returns `Unit`. An unknown id changes nothing. | Idempotent and safe to replay. |
| `insertUserRecipe(NewUserRecipe)` takes a holder with `cuisineId`, title, difficulty, minutes, servings, image url, rating, ingredient and step text. It builds the entity itself with `remoteId = null`, `createdByUser = true`, and returns the new local id. | The invalid state cannot be expressed, so no test of a "conflicting entity" is needed. Recipe and children are one transaction. |
| `observeById(id): Flow<RecipeWithCuisine?>` emits `null` for a missing id. Ingredients and steps stay one-shot `suspend` reads. | Matches the existing `ingredientsFor` and `stepsFor`. |
| `observeAll` adds `recipes.id` after `title COLLATE NOCASE`. | Equal titles otherwise have no defined order. NOCASE folds ASCII only; accepted. |
| The DAO does no content validation beyond the blank-cuisine rule above (blank title, rating range, minutes). | Those rules belong to the repository step. |
| `FakeRecipeDao` throws on the new write methods. | No caller exists yet, and a fake that copied the upsert logic would only test itself. The repository step implements them when it needs them. |
| The existing plain `insert`, `insertIngredients`, `insertSteps` and `delete` stay. | The schema tests use them as fixtures. |
| DAO tests stay in `app/src/androidTest`. | The schema plan found that an in-memory Room test on the JVM needs a native-library hack, so DAO tests run on the emulator as before. |

## Proposed Solution

All paths are under `app/src/main/kotlin/com/example/cookbook/data/local/` unless noted.

```kotlin
// Sketch of the public surface only.
abstract class RecipeDao {
  abstract fun observeAll(): Flow<List<RecipeWithCuisine>>        // exists, + id tie-break
  abstract fun observeById(id: Long): Flow<RecipeWithCuisine?>    // new
  // ingredientsFor / stepsFor / insert / delete ... unchanged

  @Transaction open suspend fun saveServerRecipes(batch: List<ServerRecipe>)   // new
  abstract suspend fun setFavourite(id: Long, isFavourite: Boolean)            // new, @Query UPDATE
  @Transaction open suspend fun insertUserRecipe(recipe: NewUserRecipe): Long  // new
}
```

Every query lists its columns (no `SELECT *`). `observeById` uses the same column list and JOIN as
`observeAll`. Helper queries (upsert one row, id by `remote_id`, find-or-create cuisine, delete a
recipe's children) are `protected` and internal to the DAO.

### Files

- `ServerRecipe.kt` and `NewUserRecipe.kt` (new, `data/local/`): the two holders, one KDoc line each.
- `RecipeDao.kt`: abstract class and new methods.
- `app/src/test/kotlin/com/example/cookbook/data/local/FakeRecipeDao.kt`: extends the class; new writes throw.
- `app/src/androidTest/kotlin/com/example/cookbook/data/local/RecipeDaoTest.kt` (new): in-memory Room with `BundledSQLiteDriver`.

### Room 3 facts that shape the code (Room 3.0.3, bundled SQLite about 3.50)

- `@Upsert` matches the primary key only, so it cannot match on `remote_id`. Use a hand-written `INSERT ... ON CONFLICT(remote_id) DO UPDATE` in `@Query`.
- A `@Query` `UPDATE` may return `Unit` or `Int`. A multi-row `INSERT` returns `Unit`.
- A `@Transaction` function must not be private, final or abstract, and must not return `Flow`.
- Official docs do not say that Room's compile-time check accepts `ON CONFLICT ... DO UPDATE ... excluded.`. Compile the query first. If it is rejected, use `UPDATE ... WHERE remote_id = :remoteId` returning `Int`, then `INSERT` when it returns 0, in the same `@Transaction`.
- Real-Room Flows run on Room's own dispatcher, so Flow tests use `first { predicate }` inside `withTimeout`, not virtual time. Emission counts are undocumented and are not asserted.

## Technical Considerations

- **Architecture:** all changes are in `data/local`. The domain model and `RecipeRepository` are unchanged, and `DefaultRecipeRepository` still compiles because `observeAll()` keeps its signature.
- **Ids:** `setFavourite` and `observeById` take the local `recipes.id` (the domain `RecipeId`), never the server id.
- **Cuisine find-or-create** uses `INSERT ... IGNORE` then a select by name, inside the transaction, so a unique-name collision cannot throw.
- **Test fixtures** store difficulty as an enum name (`EASY`), because `toDifficulty()` in `RecipeWithCuisine.kt` matches exactly.
- **Atomicity** of the batch rests on `@Transaction`. No batch input can make the upsert fail (there is no other unique constraint, and child positions come from the list index), so there is no rollback test.

## Implementation Phases

Two commits, in order.

### Phase 1: Abstract DAO, reads, favourite, user recipe

- **Status:** Done
- **Scope:** Convert `RecipeDao` to an abstract class, add the id tie-break to `observeAll`, add `observeById`, `setFavourite`, `NewUserRecipe` and `insertUserRecipe`. Update `FakeRecipeDao`. Write the tests first in `RecipeDaoTest`: `observeAll_sortsByTitleThenId`, `observeById_emitsNull_whenIdIsMissing`, `observeById_emitsRecipeWithCuisineName_whenIdExists`, `setFavourite_setsAndClearsTheFlag`, `insertUserRecipe_storesNoRemoteIdAndUserFlagWithChildrenInOrder`, `insertUserRecipe_storesNothing_whenCuisineIsUnknown`.
- **Files touched:** `app/src/main/kotlin/com/example/cookbook/data/local/RecipeDao.kt`, `app/src/main/kotlin/com/example/cookbook/data/local/NewUserRecipe.kt`, `app/src/test/kotlin/com/example/cookbook/data/local/FakeRecipeDao.kt`, `app/src/androidTest/kotlin/com/example/cookbook/data/local/RecipeDaoTest.kt`
- **Acceptance criteria:** Builds and lints clean; the existing `CuisineRecipeDaoTest` and `CookbookMigrationTest` still pass; the Phase 1 tests pass.
- **Validation:** `./gradlew assembleDebug testDebugUnitTest lint && ./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.example.cookbook.data.local.RecipeDaoTest`

### Phase 2: Server batch save

- **Status:** Done
- **Scope:** Compile the upsert query first (fallback in the Room facts above), and note in the commit message which path was used. Add `ServerRecipe` and `saveServerRecipes` with cuisine find-or-create (trimmed; blank becomes "Other") and delete-then-insert of children. Write the tests first: `favouriteRecipe_staysFavouriteWhenServerBatchIsSavedAgain` (the "done when" test: save, favourite, save again with a changed title, rating and cuisine; still a favourite, new values stored, same local id), `userRecipe_isUntouchedByServerBatchSave` (fields and children intact), `saveServerRecipes_replacesChildren_whenListGetsShorter`, `saveServerRecipes_storesOtherCuisine_whenCuisineIsBlank`.
- **Files touched:** `app/src/main/kotlin/com/example/cookbook/data/local/ServerRecipe.kt`, `app/src/main/kotlin/com/example/cookbook/data/local/RecipeDao.kt`, `app/src/test/kotlin/com/example/cookbook/data/local/FakeRecipeDao.kt`, `app/src/androidTest/kotlin/com/example/cookbook/data/local/RecipeDaoTest.kt`
- **Acceptance criteria:** All `RecipeDaoTest` tests pass, including the two "done when" tests; the DAO contains no row-replacing conflict strategy, no `@Upsert` and no `SELECT *`.
- **Validation:** `./gradlew assembleDebug testDebugUnitTest lint && ./gradlew connectedDebugAndroidTest`

## Success Criteria

```success-criteria
GOAL: RecipeDao offers a sorted list stream, a by-id stream, a server batch save that preserves favourites and user recipes, a favourite setter and a user-recipe insert, all verified on a real in-memory Room database.

SUCCESS CRITERIA:
- The app builds, unit tests pass and lint is clean | verify: ./gradlew assembleDebug testDebugUnitTest lint
- A recipe marked as favourite is still a favourite after the server batch is saved again, and the refresh still updated its other fields and kept its local id | verify: ./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.example.cookbook.data.local.RecipeDaoTest#favouriteRecipe_staysFavouriteWhenServerBatchIsSavedAgain
- User recipes are not deleted or overwritten by a refresh | verify: ./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.example.cookbook.data.local.RecipeDaoTest#userRecipe_isUntouchedByServerBatchSave
- All DAO and migration tests pass | verify: ./gradlew connectedDebugAndroidTest
- The DAO never replaces rows, uses the primary-key upsert or selects all columns | verify: ! grep -nE 'OnConflictStrategy\.REPLACE|@Upsert|SELECT \*' app/src/main/kotlin/com/example/cookbook/data/local/RecipeDao.kt

NON-GOALS:
- Repository, network sync, DTO-to-entity mapper, domain-model or UI changes
- Deleting server recipes that disappeared from the server (pruning)
- Cleaning up cuisines left with no recipes
- Content validation (blank title, rating range, minutes) and difficulty normalisation, which belong to the repository and sync step
- A schema change or database version bump
- Re-emitting `observeById` when only ingredients or steps change

VERIFICATION COMMAND: ./gradlew assembleDebug testDebugUnitTest lint connectedDebugAndroidTest && ! grep -nE 'OnConflictStrategy\.REPLACE|@Upsert|SELECT \*' app/src/main/kotlin/com/example/cookbook/data/local/RecipeDao.kt
```

The `connectedDebugAndroidTest` criteria need a running emulator or device. The `class=Class#method`
filter form was used by the schema plan; if it is not accepted, fall back to class-level runs.
Keep KDoc in `RecipeDao.kt` free of the words the grep looks for.

## Dependencies & Risks

- **Emulator required** for every DAO test.
- **The upsert query's compile-time check is unconfirmed** in official docs. Mitigated by compiling it first and the stated fallback.
- **Abstract-class DAO and the fake:** if overriding the `open` transaction methods in `FakeRecipeDao` proves awkward, move the repository-facing methods behind a thin interface in the repository step.
- **A refresh overwrites every server-owned column** of a server recipe. A future feature that lets the user edit a server recipe would be overwritten and needs its own flag.
- **No commits on `main` become a PR** without a branch (user chose to stay on `main` for now).

## References & Research

- Existing DAO and entities: `app/src/main/kotlin/com/example/cookbook/data/local/RecipeDao.kt`, `RecipeEntity.kt`, `CuisineEntity.kt`, `RecipeWithCuisine.kt`
- Test style to match: `app/src/androidTest/kotlin/com/example/cookbook/data/local/CuisineRecipeDaoTest.kt`
- Previous plan: `docs/plan/2026-11-16-feat-database-schema-plan.md` ("Sync hazard to carry forward")
- Earlier review: `docs/code-review/database-schema/review.md` (FINDING-18 transactional multi-table write, FINDING-21 and 22 fake must fail loudly)
- Room 3 `Query`: https://developer.android.com/reference/kotlin/androidx/room3/Query
- Room 3 `Transaction`: https://developer.android.com/reference/kotlin/androidx/room3/Transaction
- Room 3 `Upsert`: https://developer.android.com/reference/kotlin/androidx/room3/Upsert
- Room 3 release notes: https://developer.android.com/jetpack/androidx/releases/room3
- Testing a Room database: https://developer.android.com/training/data-storage/room/testing-db
- SQLite UPSERT: https://www.sqlite.org/lang_upsert.html
