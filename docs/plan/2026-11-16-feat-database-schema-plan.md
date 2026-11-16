---
title: "feat: database schema for recipes and cuisines"
type: feat
date: 2026-11-16
---

## feat: database schema for recipes and cuisines - Standard

## Overview

Replace the stub v1 `recipes` table (`id`, `title`) with the real local schema: a `cuisines` table
(each cuisine stored once), a `recipes` table that references it, and two child tables for the
ordered ingredient and step lists. Recipes carry two fields the server does not have:
`is_favourite` and `created_by_user`. The database moves from version 1 to 2 with a hand-written
migration and a migration test.

No repository sync logic, UI or domain-model change is part of this plan.

## Problem Statement / Motivation

`RecipeEntity` is a placeholder (`// TODO: temporary defaults until the entity stores the full recipe`)
and `toDomain()` fills in fake values. The API sends `cuisine` as free text and ingredients and
instructions as `List<String>` (`data/network/RecipeDto.kt`). Before a sync step can write the
network data into Room (AGENTS.md rule 3: Room is the source of truth), the schema has to exist,
with integrity rules that protect user data (favourites, user-created recipes) from being lost.

## Decisions

Made by the user during planning:

| Decision | Choice | Consequence |
|---|---|---|
| Cuisine deleted while recipes reference it | `ON DELETE RESTRICT` | The delete throws and nothing changes. A favourite or user-created recipe is never lost silently. |
| Ingredients and steps | Child tables `recipe_ingredients`, `recipe_steps` | Order kept by a `position` column; real FK and index semantics; no converter. |
| v1 database | Migrate 1 to 2 | Hand-written `Migration`, `room3-testing` dependency, committed `2.json`, migration test. No destructive fallback. |
| Recipe identity | Local `id` PK plus nullable unique `remote_id` | User recipes have `remote_id = NULL`. A later sync matches on `remote_id`. |

Defaults adopted from the flow analysis and plan review (review these; none contradicts a user decision):

| Default | Reason |
|---|---|
| `cuisines.id` is an auto-generated PK, `name` has a unique index with `COLLATE NOCASE`. Writers trim names. | "Italian" and "italian " must not become two cuisines. SQLite `UNIQUE` is case-sensitive by default. |
| Child tables use `ON DELETE CASCADE` on `recipe_id`. | A recipe owns its lists. `RESTRICT` there would make a recipe undeletable. |
| `UNIQUE(recipe_id, position)` on each child table. | Guarantees order and no shared slot. Its leading column also satisfies Room's "FK column must be indexed" check. |
| `is_favourite` and `created_by_user` are `NOT NULL DEFAULT 0`. | Neither comes from the server, so new API rows are neither. |
| `difficulty` stored by enum name; prep and cook minutes stored separately. | The DTO has both minutes; the domain sums them. Storing the source loses nothing. |
| `RecipeId` in the domain means the **local** database id. | Favouriting needs it. `RecipeId` gets a KDoc saying so, and `RecipeDto.toDomain()` gets a KDoc saying it carries the server id and is replaced by a DTO-to-entity mapper in the sync step. |
| Reads sort in SQL: child lists come from `ORDER BY position` queries, not from `@Relation`. | AGENTS.md: "Filter and sort in the query." `@Relation` cannot order its children. |
| The rule "`created_by_user = 1` implies `remote_id IS NULL`" is **not** enforced in this plan. | Room 3 has no `CHECK` annotation and no write path creating user recipes exists yet. The step that adds one must enforce it and test it. |
| Re-sync, orphan-cuisine cleanup, server-side deletions, `setFavourite` are out of scope. | They belong to the sync and favourites steps. |

## Proposed Solution

### Schema

```mermaid
erDiagram
    cuisines ||--o{ recipes : "cuisine_id (RESTRICT)"
    recipes  ||--o{ recipe_ingredients : "recipe_id (CASCADE)"
    recipes  ||--o{ recipe_steps : "recipe_id (CASCADE)"

    cuisines {
        INTEGER id PK
        TEXT name "UNIQUE, NOCASE"
    }
    recipes {
        INTEGER id PK
        INTEGER remote_id "NULL for user recipes, UNIQUE"
        INTEGER cuisine_id FK "NOT NULL, indexed"
        TEXT title
        TEXT difficulty
        INTEGER prep_minutes
        INTEGER cook_minutes
        INTEGER servings
        TEXT image_url
        REAL rating
        INTEGER is_favourite "DEFAULT 0"
        INTEGER created_by_user "DEFAULT 0"
    }
    recipe_ingredients {
        INTEGER id PK
        INTEGER recipe_id FK
        INTEGER position "UNIQUE with recipe_id"
        TEXT text
    }
    recipe_steps {
        INTEGER id PK
        INTEGER recipe_id FK
        INTEGER position "UNIQUE with recipe_id"
        TEXT text
    }
```

Every table and column name is explicit (`@Entity(tableName = ...)`, `@ColumnInfo(name = ...)`).

### Files (under `app/src/main/kotlin/com/example/cookbook/`)

In `data/local/`:

- `CuisineEntity.kt`: table `cuisines`.
- `RecipeEntity.kt`: rewritten; FK to `CuisineEntity` with `onDelete = ForeignKey.RESTRICT`; index on `cuisine_id`; unique index on `remote_id`.
- `RecipeIngredientEntity.kt`, `RecipeStepEntity.kt`: child tables.
- `RecipeWithCuisine.kt`: the one read model: `@Embedded val recipe: RecipeEntity` plus `@ColumnInfo(name = "cuisine_name") val cuisineName: String`, filled by `SELECT recipes.*, cuisines.name AS cuisine_name ... JOIN`. (A second `@Embedded` cuisine would duplicate the `cuisine_id` column.) Also holds the `toDomain()` mapping that replaces the placeholder one.
- `CuisineDao.kt`: insert and delete, both with Room's default `ABORT` conflict strategy, so a duplicate name throws instead of being silently ignored.
- `RecipeDao.kt`: remove the unused `upsert`; add insert for a recipe (default `ABORT`, so a duplicate `remote_id` throws), its ingredients and its steps; `ingredientsFor(recipeId)` and `stepsFor(recipeId)` ordered by `position`; delete recipe; `observeAll()` returning `Flow<List<RecipeWithCuisine>>` via the JOIN, ordered by title. The insert, delete and ordered-read methods are driven by the schema tests; no production caller exists until the sync step.
- `@ColumnInfo(name = "name", collate = ColumnInfo.NOCASE)` on `cuisines.name`; the unique index inherits the collation, which `2.json` records.
- `CookbookDatabase.kt`: four entities, `version = 2`.
- `Migration1To2.kt`; `DatabaseModule.kt` registers it with `addMigrations`.

Elsewhere:

- `data/repository/DefaultRecipeRepository.kt`: observe `RecipeWithCuisine` and map it.
- `domain/model/RecipeId.kt` and `data/network/RecipeDtoMapper.kt`: KDoc only (see Decisions).

### Room 3 differences found in research (do not use Room 2.x habits)

- Package is `androidx.room3`; migrations are `androidx.room3.migration.Migration` with `suspend fun migrate(connection: SQLiteConnection)`.
- A foreign-key violation throws `androidx.sqlite.SQLiteException` (a typealias of `android.database.SQLException` on Android). There is no `SQLiteConstraintException`. Assert on the type, and also assert the rows are unchanged, because the type cannot tell a foreign-key failure from a unique failure.
- Room turns `PRAGMA foreign_keys` on from generated code, so it applies to `BundledSQLiteDriver`. The RESTRICT test would fail if it were off, so it also proves enforcement.
- `OnConflictStrategy.REPLACE` on a parent row deletes then reinserts it, which fires the FK rules. Never use it on `cuisines` or `recipes`.
- Added `NOT NULL` columns need `@ColumnInfo(defaultValue = ...)`, or `@AutoMigration` fails to compile. This migration is hand-written, not auto.

## Technical Considerations

- **Architecture:** changes stay in `data/local` and the repository implementation. The domain `Recipe` model and the `RecipeRepository` interface do not change. One model per layer: entities stay in `data/local`.
- **Test placement (AGENTS.md):** DAO and migration tests use the real Room in memory with the bundled driver, in `app/src/androidTest` (needs the emulator). The repository test runs in `app/src/test` against a hand-written `FakeRecipeDao` (no mocking library). A JVM DAO test only works with a native-library system-property hack that breaks on other OSes, so it is not used.
- **Migration SQL must match Room's expectation exactly** (index names such as `index_recipes_cuisine_id`, types, NOT NULL, defaults). Write it from the `createSql` in the generated `2.json`, never from memory.
- **Never edit `app/schemas/` by hand.** `2.json` is produced by the build and committed.
- **Stub table is empty:** `RecipeDao.upsert` has no callers anywhere in the repo, so nothing has ever written to the v1 `recipes` table. The migration drops it, and its test seeds a v1 row to prove the drop is intentional.

## Implementation Phases

One PR. Phase 1 alone has no migration, so the app must not be installed over a v1 database between Phase 1 and Phase 2; commit them in order and review per commit.

### Phase 1: Entities, DAOs, database version 2, repository mapping

- **Status:** Done
- **Scope:** Add the four entities, `RecipeWithCuisine`, both DAOs, bump `CookbookDatabase` to version 2, update `DefaultRecipeRepository`, add the KDoc notes and generate `2.json`. Write `DefaultRecipeRepositoryTest` (with `FakeRecipeDao`) first: it asserts the observed recipes carry the local id, the cuisine name and prep plus cook minutes, and that `MainScreenViewModelTest` still compiles.
- **Files touched:** `app/src/main/kotlin/com/example/cookbook/data/local/CuisineEntity.kt`, `RecipeEntity.kt`, `RecipeIngredientEntity.kt`, `RecipeStepEntity.kt`, `RecipeWithCuisine.kt`, `CuisineDao.kt`, `RecipeDao.kt`, `CookbookDatabase.kt`, `app/src/main/kotlin/com/example/cookbook/data/repository/DefaultRecipeRepository.kt`, `app/src/main/kotlin/com/example/cookbook/domain/model/RecipeId.kt`, `app/src/main/kotlin/com/example/cookbook/data/network/RecipeDtoMapper.kt`, `app/src/test/kotlin/com/example/cookbook/data/repository/DefaultRecipeRepositoryTest.kt`, `app/src/test/kotlin/com/example/cookbook/data/local/FakeRecipeDao.kt`, `app/schemas/com.example.cookbook.data.local.CookbookDatabase/2.json` (generated)
- **Acceptance criteria:** Builds with KSP and no "not part of an index" warning; `2.json` has the four tables, `ON DELETE RESTRICT`, `ON DELETE CASCADE` and `NOCASE`; unit tests and lint pass.
- **Validation:** `./gradlew assembleDebug testDebugUnitTest lint`

### Phase 2: Migration 1 to 2

- **Status:** Done
- **Scope:** First run `./gradlew connectedDebugAndroidTest` once to prove the existing `MainScreenTest` and the instrumentation runner work (`app/build.gradle.kts` sets no `testInstrumentationRunner`; if the run fails for that reason, set `androidx.test.runner.AndroidJUnitRunner`). Then add `room3-testing` to `gradle/libs.versions.toml` (`version.ref = "room3"`) and to `app/build.gradle.kts` as `androidTestImplementation`. Expose `app/schemas` to the androidTest source set as assets if `MigrationTestHelper` cannot find it on its own (confirm once). Write `Migration1To2` (drop the stub `recipes` table, create the new tables and indices with SQL copied from `2.json`) and register it. The test creates v1, inserts a stub row, migrates, validates against v2, asserts the stub row is gone, runs `PRAGMA foreign_key_check` (no rows), then inserts a cuisine and a recipe.
- **Files touched:** `gradle/libs.versions.toml`, `app/build.gradle.kts`, `app/src/main/kotlin/com/example/cookbook/data/local/Migration1To2.kt`, `app/src/main/kotlin/com/example/cookbook/data/local/DatabaseModule.kt`, `app/src/androidTest/kotlin/com/example/cookbook/data/local/CookbookMigrationTest.kt`
- **Acceptance criteria:** The migration passes Room's schema validation on the emulator; no `fallbackToDestructiveMigration` in `app/src/main`.
- **Validation:** `./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.example.cookbook.data.local.CookbookMigrationTest`

### Phase 3: DAO tests on an in-memory database

- **Status:** Done
- **Scope:** Add `androidTestImplementation(libs.kotlinx.coroutines.test)` (version already in the catalog). Instrumented tests with `Room.inMemoryDatabaseBuilder<CookbookDatabase>(context).setDriver(BundledSQLiteDriver())` and `runTest`. Each test guards one schema rule:
  - `cuisineWithTwoRecipes_readsBothBack` (required; reads through `observeAll()`, so it also runs the real JOIN, cuisine name and title ordering)
  - `deletingCuisineWithRecipes_isRejectedAndKeepsRecipes` (required; asserts `SQLiteException`, then that the cuisine and both recipes are still there)
  - `newRecipe_isNotFavouriteNorUserCreated`
  - `cuisineNameDifferingOnlyInCase_isRejected` (asserts `SQLiteException`)
  - `duplicateRemoteId_isRejected` (asserts `SQLiteException`)
  - `ingredientsAndSteps_comeBackInPositionOrder` (inserted out of order, read through the `ORDER BY position` queries)
  - `deletingRecipe_removesItsIngredientsAndSteps` (proves CASCADE)
- **Files touched:** `app/build.gradle.kts`, `app/src/androidTest/kotlin/com/example/cookbook/data/local/CuisineRecipeDaoTest.kt`
- **Acceptance criteria:** all seven pass on the emulator.
- **Validation:** `./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.example.cookbook.data.local.CuisineRecipeDaoTest`

## Success Criteria

```success-criteria
GOAL: Recipes and cuisines are stored in a Room v2 schema with a RESTRICT delete rule, child tables for ingredients and steps, favourite and created-by-user fields, and a tested migration from v1.

SUCCESS CRITERIA:
- The app builds, unit tests pass and lint is clean | verify: ./gradlew assembleDebug testDebugUnitTest lint
- KSP reports no missing-index warning on the foreign keys | verify: out=$(./gradlew kspDebugKotlin --rerun 2>&1) && ! grep -q 'not part of an index' <<<"$out"
- Schema version 2 is exported with the four tables | verify: for t in cuisines recipes recipe_ingredients recipe_steps; do grep -q "\"tableName\": \"$t\"" app/schemas/com.example.cookbook.data.local.CookbookDatabase/2.json || exit 1; done
- The recipes to cuisines foreign key is RESTRICT, the child tables CASCADE, and the cuisine name is NOCASE | verify: grep -q 'ON DELETE RESTRICT' app/schemas/com.example.cookbook.data.local.CookbookDatabase/2.json && grep -q 'ON DELETE CASCADE' app/schemas/com.example.cookbook.data.local.CookbookDatabase/2.json && grep -qi 'NOCASE' app/schemas/com.example.cookbook.data.local.CookbookDatabase/2.json
- A test on an in-memory database stores a cuisine with two recipes and reads them back | verify: ./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.example.cookbook.data.local.CuisineRecipeDaoTest#cuisineWithTwoRecipes_readsBothBack
- A second test proves the delete rule: deleting a cuisine that has recipes is rejected and the recipes remain | verify: ./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.example.cookbook.data.local.CuisineRecipeDaoTest#deletingCuisineWithRecipes_isRejectedAndKeepsRecipes
- All DAO tests pass | verify: ./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.example.cookbook.data.local.CuisineRecipeDaoTest
- The v1 to v2 migration passes Room validation and drops the stub row | verify: ./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.example.cookbook.data.local.CookbookMigrationTest
- No destructive migration fallback is configured | verify: ! grep -rq 'fallbackToDestructiveMigration' app/src/main

NON-GOALS:
- Repository sync from the API, including a re-sync that preserves favourites
- Enforcing "created by user implies no remote id" (no write path exists yet)
- A `setFavourite` DAO method, cleaning up cuisines left with no recipes, searching by ingredient
- Changing the domain Recipe model or any UI

VERIFICATION COMMAND: ./gradlew assembleDebug testDebugUnitTest lint connectedDebugAndroidTest
```

The `connectedDebugAndroidTest` criteria need a running emulator or device (`emulator-5554` was attached during planning). The `class=Class#method` filter form has not been run in this project yet; confirm it once in Phase 2 and fall back to class-level runs if it is not accepted.

## Dependencies & Risks

- **Emulator required** for the DAO and migration tests; they cannot run in the plain unit-test task.
- **Migration SQL drift:** hand-written SQL that differs from Room's expected schema fails validation at open. Copy from `2.json`; the migration test catches drift.
- **Two meanings of an id until the sync step:** the domain `RecipeId` is the local id, while `RecipeDto.toDomain()` still carries the server id. Nothing stores DTO-derived domain objects yet. The sync plan must replace that mapper with a DTO-to-entity one.
- **Sync hazard to carry forward:** `@Upsert` conflicts on the primary key only, and `REPLACE` deletes the row. The sync step must update by `remote_id` and leave `is_favourite` and `created_by_user` untouched.

## References & Research

- Existing stub: `app/src/main/kotlin/com/example/cookbook/data/local/RecipeEntity.kt`, `RecipeDao.kt`, `CookbookDatabase.kt`, `DatabaseModule.kt`
- Source shapes: `app/src/main/kotlin/com/example/cookbook/data/network/RecipeDto.kt`, `domain/model/Recipe.kt`
- Committed v1 schema: `app/schemas/com.example.cookbook.data.local.CookbookDatabase/1.json`
- Room 3 release notes: https://developer.android.com/jetpack/androidx/releases/room3
- Migrations guide: https://developer.android.com/training/data-storage/room/migrating-db-versions
- Testing guide: https://developer.android.com/training/data-storage/room/testing-db
- `ForeignKey` reference: https://developer.android.com/reference/kotlin/androidx/room3/ForeignKey
- `MigrationTestHelper` reference: https://developer.android.com/reference/kotlin/androidx/room3/testing/MigrationTestHelper
