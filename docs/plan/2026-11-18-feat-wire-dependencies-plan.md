---
title: "feat: wire the dependencies"
type: feat
date: 2026-11-18
---

## feat: wire the dependencies - Standard

## Overview

The graph is already built in one place: `CookbookApplication` is `@HiltAndroidApp`, and modules exist
for the database, the API, the settings store, the dispatcher and the repository bindings. This plan
closes the two gaps left against the request:

1. **Two modules still name `Dispatchers.IO` themselves.** `DatabaseModule` calls
   `setQueryCoroutineContext(Dispatchers.IO)` and `createSettingsDataStore` defaults its scope to
   `CoroutineScope(Dispatchers.IO + SupervisorJob())`. They should take the `@IoDispatcher` binding, so
   `IoDispatcherModule` is the only place that picks it.
2. **The real repositories cannot be swapped for the fakes.** The fakes sit in `app/src/test`, which the
   app and `androidTest` cannot see, and there is no Hilt test setup. After this plan, one test-only
   Hilt module holds one `@Provides` line per repository, and the real `MainActivity` and
   `hiltViewModel()` run on the fakes.

## Decisions

Defaults adopted from the request, the codebase and the research (review these):

| Decision | Reason |
|---|---|
| The swap is **test-only**: `@TestInstallIn(replaces = [RepositoryModule::class])` in `androidTest`. `RepositoryModule` and release code are not edited. | Chosen by you. A product flavor, or fakes in `main`, was the alternative. |
| The module uses `@Provides`, not `@Binds`: a `@Singleton` fake of the concrete type, plus the interface returning it. | `FakeRecipeRepository` has a default constructor parameter and no `@Inject`, so `@Binds` cannot build it. Providing the concrete type lets the test inject it and call `setRecipes`. `@Singleton` makes the ViewModel and the test share one instance. |
| Both repositories are swapped, recipes and settings. | `@TestInstallIn` replaces the whole `RepositoryModule`, so it must supply every binding that module did. Today only recipes are used. |
| The fakes are shared by adding their folder to the `androidTest` source set with `android.sourceSets.named("androidTest") { kotlin.directories += ... }`. No copy. | `AGENTS.md`: one fake per interface, reused. This is the form AGP 9 documents for built-in Kotlin. Only the fakes folder is added, so no JUnit-only code leaks across. |
| The test launches the real `MainActivity`, with `HiltAndroidRule` at `order = 0`. | It exercises the "whole app" claim. The docs show a custom Hilt activity, but nothing forbids the real one. |

## Files

Edited:

- `app/src/main/kotlin/com/example/cookbook/data/local/DatabaseModule.kt`: take `@IoDispatcher`
- `app/src/main/kotlin/com/example/cookbook/data/local/SettingsDataStore.kt`: the module builds the scope from `@IoDispatcher`, and the default scope parameter is removed (the unit test already passes its own scope)
- `gradle/libs.versions.toml`: add `hilt-android-testing`, `version.ref = "hilt"`
- `app/build.gradle.kts`: `androidTestImplementation(libs.hilt.android.testing)`, `kspAndroidTest(libs.hilt.compiler)`, `testInstrumentationRunner`, and the `androidTest` source-set line, with a comment that the folder must hold only fakes

New, all in `androidTest`:

- `app/src/androidTest/kotlin/com/example/cookbook/HiltTestRunner.kt`: returns `HiltTestApplication`
- `app/src/androidTest/kotlin/com/example/cookbook/data/repository/FakeRepositoryModule.kt`
- `app/src/androidTest/kotlin/com/example/cookbook/ui/main/MainActivityWithFakesTest.kt`

Not edited: `RepositoryModule.kt`, `CookbookApplication.kt`, `NetworkModule.kt`, the fakes.

## The one-line swap

For the shape only. `/build` writes the real code.

```kotlin
@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [RepositoryModule::class])
object FakeRepositoryModule {
  @Provides @Singleton fun fakeRecipes(): FakeRecipeRepository = FakeRecipeRepository()
  @Provides fun recipes(fake: FakeRecipeRepository): RecipeRepository = fake // <- the swap

  @Provides @Singleton fun fakeSettings(): FakeSettingsRepository = FakeSettingsRepository()
  @Provides fun settings(fake: FakeSettingsRepository): SettingsRepository = fake // <- the swap
}
```

## The test

Tests go first. One `@HiltAndroidTest` class with rules `@get:Rule(order = 0) HiltAndroidRule` and
`@get:Rule(order = 1) createAndroidComposeRule<MainActivity>()`.

| Test | Setup | Expected |
|---|---|---|
| `recipesInFake_appearOnMainScreen` | after `hiltRule.inject()`, inject `FakeRecipeRepository` and call `setRecipes` with `sampleRecipe(1, "Sample1")` and `sampleRecipe(2, "Sample2")` | within a 5 second `waitUntil`, the real activity shows both "Hello Sample1 !" and "Hello Sample2 !" (the text `MainScreen` uses today) |

The fake is seeded after the activity launches. That is safe because `FakeRecipeRepository` re-emits to
active collectors, and the `waitUntil` covers the first emission. One test is enough: it proves the
swap, the runner, the rule order and the shared singleton. The failure path is already covered by the
ViewModel unit tests.

## Implementation Phases

### Phase 1: Dispatchers come from one place

- **Status:** Done
- **Scope:** `DatabaseModule` and the settings store module take `@IoDispatcher`, so only
  `IoDispatcherModule` names `Dispatchers.IO` in `main`. No behaviour change.
- **Files touched:** `app/src/main/kotlin/com/example/cookbook/data/local/DatabaseModule.kt`, `app/src/main/kotlin/com/example/cookbook/data/local/SettingsDataStore.kt`
- **Acceptance criteria:** the app builds, unit tests pass, and one file in `app/src/main` mentions `Dispatchers.IO`.
- **Validation:** `./gradlew assembleDebug testDebugUnitTest && test "$(grep -rl 'Dispatchers\.IO' app/src/main | wc -l)" -eq 1`

### Phase 2: Hilt test setup and the fake swap

- **Status:** Done
- **Scope:** Hilt testing in the build, the runner, the shared fakes folder, `FakeRepositoryModule` and
  `MainActivityWithFakesTest`. The test is written first.
- **Files touched:** `gradle/libs.versions.toml`, `app/build.gradle.kts`, `app/src/androidTest/kotlin/com/example/cookbook/HiltTestRunner.kt`, `app/src/androidTest/kotlin/com/example/cookbook/data/repository/FakeRepositoryModule.kt`, `app/src/androidTest/kotlin/com/example/cookbook/ui/main/MainActivityWithFakesTest.kt`
- **Acceptance criteria:** the androidTest sources compile with the test graph validated, and no fake exists in `app/src/main`.
- **Validation:** `./gradlew assembleDebug testDebugUnitTest lint compileDebugAndroidTestKotlin`

## Success Criteria

`compileDebugAndroidTestKotlin` proves the wiring only. It cannot run the test. No device or emulator is
on this machine, so **the plan is not done until the device run below is done and its result is written
in the build notes**.

```success-criteria
GOAL: Only Hilt modules build the graph, with the dispatcher named in one place, and the real MainActivity and ViewModel can run on the in-memory fakes through one test-only Hilt module that replaces RepositoryModule, without editing release code.

SUCCESS CRITERIA:
- The app builds (the release graph is validated by Hilt), unit tests pass, lint is clean, and the androidTest sources compile with the test graph validated | verify: ./gradlew assembleDebug testDebugUnitTest lint compileDebugAndroidTestKotlin
- Only the dispatcher module names Dispatchers.IO in main code | verify: test "$(grep -rl 'Dispatchers\.IO' app/src/main | wc -l)" -eq 1 && grep -q "Dispatchers.IO" app/src/main/kotlin/com/example/cookbook/data/dispatcher/IoDispatcherModule.kt
- The release repository bindings are untouched | verify: git diff --quiet HEAD -- app/src/main/kotlin/com/example/cookbook/data/repository/RepositoryModule.kt
- The test module replaces RepositoryModule and swaps each repository with one @Provides line | verify: grep -q "replaces = \[RepositoryModule::class\]" app/src/androidTest/kotlin/com/example/cookbook/data/repository/FakeRepositoryModule.kt && grep -q "fun recipes(fake: FakeRecipeRepository): RecipeRepository = fake" app/src/androidTest/kotlin/com/example/cookbook/data/repository/FakeRepositoryModule.kt && grep -q "fun settings(fake: FakeSettingsRepository): SettingsRepository = fake" app/src/androidTest/kotlin/com/example/cookbook/data/repository/FakeRepositoryModule.kt
- The fakes are shared, not copied, and none is in main | verify: test "$(grep -rl 'class FakeRecipeRepository' app/src | wc -l)" -eq 1 && test "$(grep -rl 'class FakeSettingsRepository' app/src | wc -l)" -eq 1 && ! grep -rqE "class Fake|Fake[A-Z][A-Za-z]*Repository" app/src/main
- The Hilt runner is registered | verify: grep -q 'testInstrumentationRunner = "com.example.cookbook.HiltTestRunner"' app/build.gradle.kts
- The hilt-android-testing dependency comes from the version catalog, and no mocking library is added | verify: grep -q "hilt-android-testing" gradle/libs.versions.toml && grep -q "libs.hilt.android.testing" app/build.gradle.kts && ! grep -riE "mockito|mockk" gradle/libs.versions.toml app/build.gradle.kts
- On a device or emulator, the whole-app test passes, and the DAO, migration and MainScreen tests still pass under the new runner | verify: manual 1. Start an emulator or connect a device. 2. Run `./gradlew connectedDebugAndroidTest`. 3. Confirm `MainActivityWithFakesTest.recipesInFake_appearOnMainScreen`, `RecipeDaoTest`, `CuisineRecipeDaoTest`, `CookbookMigrationTest` and `MainScreenTest` all pass. 4. Write the result in the build notes.

NON-GOALS:
- Calling `RecipeRepository.refresh()` from the app. Nothing triggers it yet, so a fresh install shows an empty list. That is its own plan.
- A device smoke test of the unreplaced real graph, or a runnable fake build (product flavor).

VERIFICATION COMMAND: ./gradlew assembleDebug testDebugUnitTest lint compileDebugAndroidTestKotlin && test "$(grep -rl 'Dispatchers\.IO' app/src/main | wc -l)" -eq 1 && grep -q "Dispatchers.IO" app/src/main/kotlin/com/example/cookbook/data/dispatcher/IoDispatcherModule.kt && git diff --quiet HEAD -- app/src/main/kotlin/com/example/cookbook/data/repository/RepositoryModule.kt && grep -q "replaces = \[RepositoryModule::class\]" app/src/androidTest/kotlin/com/example/cookbook/data/repository/FakeRepositoryModule.kt && grep -q "fun recipes(fake: FakeRecipeRepository): RecipeRepository = fake" app/src/androidTest/kotlin/com/example/cookbook/data/repository/FakeRepositoryModule.kt && grep -q "fun settings(fake: FakeSettingsRepository): SettingsRepository = fake" app/src/androidTest/kotlin/com/example/cookbook/data/repository/FakeRepositoryModule.kt && test "$(grep -rl 'class FakeRecipeRepository' app/src | wc -l)" -eq 1 && test "$(grep -rl 'class FakeSettingsRepository' app/src | wc -l)" -eq 1 && ! grep -rqE "class Fake|Fake[A-Z][A-Za-z]*Repository" app/src/main && grep -q 'testInstrumentationRunner = "com.example.cookbook.HiltTestRunner"' app/build.gradle.kts && grep -q "hilt-android-testing" gradle/libs.versions.toml && grep -q "libs.hilt.android.testing" app/build.gradle.kts && ! grep -riE "mockito|mockk" gradle/libs.versions.toml app/build.gradle.kts
```

## Risks

Each is settled by `compileDebugAndroidTestKotlin` or the device run, so none needs more research:

- **`replaces` on an `internal` module.** The docs do not confirm it for an `internal` Kotlin module used from `androidTest`. If the compile fails on it, make `RepositoryModule` public and note that in the build notes.
- **Missing test processor.** If the compile reports a missing generated class for `hiltViewModel()`, add the Jetpack integration's processor to `kspAndroidTest`.
- **The new runner under existing tests.** The DAO, migration and `MainScreenTest` tests do not use Hilt, so they should pass unchanged. Only the device run proves it.
- **`@TestInstallIn` is global** to every `@HiltAndroidTest` in `androidTest`. A later test that wants the real repository needs the split described at dagger.dev/hilt/testing.

## References

- Project rules: `AGENTS.md` (architecture rules 3 and 4, DI, testing)
- Existing graph: `data/local/DatabaseModule.kt`, `data/local/SettingsDataStore.kt`, `data/network/NetworkModule.kt`, `data/repository/RepositoryModule.kt`, `data/dispatcher/IoDispatcherModule.kt`
- Fakes to share: `app/src/test/kotlin/com/example/cookbook/domain/repository/FakeRecipeRepository.kt`, `FakeSettingsRepository.kt`
- Screen text: `ui/main/MainScreen.kt`, `app/src/androidTest/kotlin/com/example/cookbook/ui/main/MainScreenTest.kt`
- Hilt testing: https://developer.android.com/training/dependency-injection/hilt-testing, https://dagger.dev/hilt/gradle-setup, https://dagger.dev/hilt/testing
- Source directories under AGP 9: https://developer.android.com/build/migrate-to-built-in-kotlin
- Sibling plans: `docs/plan/2026-11-17-feat-recipe-repository-refresh-plan.md`, `docs/plan/2026-11-17-feat-favourites-only-setting-plan.md`

## Build notes

- **Device run (2026-11-18):** `./gradlew connectedDebugAndroidTest` on the Pixel_9 emulator (API 36, `emulator-5554`): 41 tests, 0 failures, 0 skipped. `MainActivityWithFakesTest.recipesInFake_appearOnMainScreen`, `RecipeDaoTest` (16), `CuisineRecipeDaoTest` (16), `CookbookMigrationTest` (7) and `MainScreenTest` (1) all pass under `HiltTestRunner`.
- **Review fixes:** `IoDispatcher` and `IoDispatcherModule` moved to `data/dispatcher` (broke a `data.local` <-> `data.repository` cycle). The shared fakes moved to `app/src/sharedTest/kotlin`, added to both the `test` and `androidTest` source sets.
