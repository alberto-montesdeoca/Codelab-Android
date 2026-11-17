---
title: "feat: favourites-only setting in DataStore"
type: feat
date: 2026-11-17
---

## feat: favourites-only setting in DataStore - Minimal

Store the "favourites only" choice outside the database, in Preferences DataStore, behind a small
`SettingsRepository` that exposes it as a `Flow<Boolean>` and a suspend setter. The choice must
survive closing and reopening the app.

This plan is the setting only. Nothing collects the Flow yet, so the UI does not react until a
follow-up plan wires the ViewModel. See Non-goals.

## Success Criteria

```success-criteria
GOAL: A SettingsRepository stores the favourites-only choice in Preferences DataStore, emits it as a Flow, defaults to false, and reads the stored value back after a restart.

SUCCESS CRITERIA:
- The app builds, unit tests pass and lint is clean | verify: ./gradlew assembleDebug testDebugUnitTest lint
- With nothing stored (first launch) the Flow emits false | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.data.repository.DefaultSettingsRepositoryTest.favouritesOnly_whenNothingStored_isFalse"
- Setting the value makes the Flow emit the new value | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.data.repository.DefaultSettingsRepositoryTest.setFavouritesOnly_emitsTheNewValue"
- The choice is still there after a restart: write, cancel the DataStore's scope, open a new DataStore on the same file, and read true | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.data.repository.DefaultSettingsRepositoryTest.favouritesOnly_afterRestart_isStillStored"
- An IOException while reading falls back to false instead of failing the Flow | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.data.repository.DefaultSettingsRepositoryTest.favouritesOnly_whenReadFailsWithIoException_isFalse"
- A corrupt preferences file falls back to false, using the same DataStore factory the app uses | verify: ./gradlew testDebugUnitTest --tests "com.example.cookbook.data.repository.DefaultSettingsRepositoryTest.favouritesOnly_whenFileIsCorrupt_isFalse"
- The DataStore version lives in the catalog, not inline | verify: grep -q "datastore" gradle/libs.versions.toml && grep -q "libs.androidx.datastore" app/build.gradle.kts && ! grep -nE "androidx\.datastore:[^\"]*:[0-9]" app/build.gradle.kts
- The interface is in the domain layer, depends on no Android or DataStore type, and the Hilt binding names the interface | verify: test -f app/src/main/kotlin/com/example/cookbook/domain/repository/SettingsRepository.kt && ! grep -nE "import (android|androidx)" app/src/main/kotlin/com/example/cookbook/domain/repository/SettingsRepository.kt && grep -q "SettingsRepository" app/src/main/kotlin/com/example/cookbook/data/repository/RepositoryModule.kt
- No blanket catch and no runCatching in the implementation (catches IOException only) | verify: ! grep -nE "catch \(\w+: *(kotlin\.)?(Exception|Throwable)\)|runCatching" app/src/main/kotlin/com/example/cookbook/data/repository/DefaultSettingsRepository.kt
- One in-memory fake exists for the interface | verify: test -f app/src/test/kotlin/com/example/cookbook/domain/repository/FakeSettingsRepository.kt

NON-GOALS:
- Wiring `MainScreenViewModel`, `MainScreenUiState` or any screen to the setting
- A toggle control, empty state, or any other UI
- Adding `isFavourite` to the domain `Recipe`, or filtering recipes by favourite (the column and `RecipeDao.setFavourite` already exist; nothing reads them yet)
- Surfacing a write failure to the user: `setFavouritesOnly` propagates exceptions
- Excluding the preferences file from Auto Backup
- Any other setting, or a generic settings framework
- A manual in-app restart check: nothing visible depends on the setting yet, so the JVM test above is the proof

VERIFICATION COMMAND: ./gradlew assembleDebug testDebugUnitTest lint && grep -q "datastore" gradle/libs.versions.toml && grep -q "libs.androidx.datastore" app/build.gradle.kts && ! grep -nE "androidx\.datastore:[^\"]*:[0-9]" app/build.gradle.kts && test -f app/src/main/kotlin/com/example/cookbook/domain/repository/SettingsRepository.kt && ! grep -nE "import (android|androidx)" app/src/main/kotlin/com/example/cookbook/domain/repository/SettingsRepository.kt && grep -q "SettingsRepository" app/src/main/kotlin/com/example/cookbook/data/repository/RepositoryModule.kt && ! grep -nE "catch \(\w+: *(kotlin\.)?(Exception|Throwable)\)|runCatching" app/src/main/kotlin/com/example/cookbook/data/repository/DefaultSettingsRepository.kt && test -f app/src/test/kotlin/com/example/cookbook/domain/repository/FakeSettingsRepository.kt
```

## Context

### Decisions

Made by the user during planning:

| Decision | Choice | Consequence |
|---|---|---|
| Scope | Setting only | Repository, DI, fake and tests. No ViewModel wiring, so "the UI reacts" is true of the Flow's contract, not yet of any screen. A follow-up plan consumes it. |
| Read failure | Fall back to the default (`false`) | A bad preferences file never reaches `MainScreenViewModel`'s `catch` and replaces the recipe list with the full-screen error. |
| Proof of "still there after reopen" | A JVM test with two DataStores on one file | The file is the only shared state, so this is the path a restart takes. No manual step, because nothing in the app shows the setting. |
| Branch | Stay on `main` | No feature branch. Commit in order; branch from the result before opening a pull request. |

Defaults adopted from research and flow analysis (review these; none contradicts a user decision):

| Default | Reason |
|---|---|
| Interface: `val favouritesOnly: Flow<Boolean>` and `suspend fun setFavouritesOnly(value: Boolean)`. | Matches "exposes a Flow" and the `RecipeRepository` shape. Plain values, no DataStore types leak out. |
| Absent key means `false` (all recipes). | The least surprising first launch. Stated in the KDoc. |
| Key `booleanPreferencesKey("favourites_only")`, file `settings` (stored as `datastore/settings.preferences_pb`). | A persistence contract: renaming either later loses users' stored choice, so both are named once in the implementation. |
| `androidx.datastore:datastore-preferences` **1.3.0** (stable, released 2026-10-21), version `androidxDatastore` in the catalog. It pulls in `-core` transitively. | Official docs. Nothing in the release notes mentions a Kotlin 2.4 or AGP 9.5 conflict, but `assembleDebug` is the check. |
| One `DataStore<Preferences>` per process, from `@Provides @Singleton` in a Hilt module, created with `PreferenceDataStoreFactory`. Not the `preferencesDataStore` delegate. | A second instance on the same file throws `IllegalStateException`. The docs' own Hilt snippet uses a `@Singleton` provider; preferring the factory over the delegate under DI is our inference, not stated outright by the docs. It also lets tests build a store on a temp file. |
| `createSettingsDataStore(scope, produceFile)` is a small `internal` function holding the factory call and the corruption handler. The Hilt module and the corruption test both call it. | The corruption test then covers the wiring the app really uses. |
| Corruption: `ReplaceFileCorruptionHandler { emptyPreferences() }`. | Documented in the DataStore guide. A corrupt file is replaced, so it reads as "nothing stored". |
| `IOException` on read: `.catch { if (it is IOException) emit(emptyPreferences()) else throw it }`. | The docs say `data` throws `IOException` on disk errors. The exact `catch` snippet is **not** on the current docs pages (the research agent could not confirm it), so the `IOException` test is the proof. Only `IOException` is caught, which keeps `CancellationException` and bugs propagating (AGENTS.md). |
| No injected dispatcher. Keep the factory's default scope (`Dispatchers.IO + SupervisorJob()`). | DataStore runs its own work on that scope, and `edit` and `data` are non-blocking, so calling the setter from `viewModelScope` is fine. The docs never say "main-safe", but nothing in them says the opposite. |
| `setFavouritesOnly` lets exceptions propagate (`IOException` on a disk failure). | There is no error channel to the UI yet. The ViewModel plan decides how a failed write shows up. |
| Do not rely on whether `data` re-emits when the same value is written again. | Not documented. The tests only assert on changed values. A `distinctUntilChanged()` is cheap if the ViewModel needs one. |
| `DefaultSettingsRepository` and its Hilt binding are `internal`, bound in the existing `RepositoryModule`. | Same as `DefaultRecipeRepository`. |
| Auto Backup is left alone. | `allowBackup="true"` means the file is backed up and restored. For a non-secret boolean that is acceptable under AGENTS.md. `data_extraction_rules.xml` exists but is a sample the manifest does not reference. |

### Test notes

- Unit tests build a real `DataStore<Preferences>` on a temp file (`TemporaryFolder`, file name ending in `.preferences_pb`) with `createSettingsDataStore`. `datastore-preferences-core` needs no Context and no Robolectric.
- DataStore only collects change notifications while observed, which can leave `UncompletedCoroutinesError` in `kotlinx-coroutines-test` (1.1.0-beta02 release note). Give the store `backgroundScope` from `runTest`.
- The restart test uses a separate `CoroutineScope(Job())` for the first store, writes, then cancels that scope, so the first instance is really gone before the second opens the same file. The docs do not describe this pattern; it follows from the `create` signature (same path each time, `.preferences_pb` extension).
- The read-failure test uses a tiny hand-written `DataStore<Preferences>` in the test source set whose `data` throws `IOException`. `DataStore` has two members (`data`, `updateData`), and AGENTS.md forbids a mocking library.
- The corruption test writes garbage bytes to the temp file, then reads through `createSettingsDataStore`.
- Test names are the ones in the success criteria. Add more only for behaviour they do not cover.

## MVP

Files (all under `app/src/main/kotlin/com/example/cookbook/` unless noted):

- `gradle/libs.versions.toml`: add `androidxDatastore = "1.3.0"` and `androidx-datastore-preferences`. `app/build.gradle.kts`: `implementation(libs.androidx.datastore.preferences)`.
- `domain/repository/SettingsRepository.kt`: the interface, with KDoc for the default and for write failures.
- `data/local/SettingsDataStore.kt`: `createSettingsDataStore(...)`, the key constant, and the `@Provides @Singleton` Hilt module (`internal`).
- `data/repository/DefaultSettingsRepository.kt`: `internal`, constructor takes `DataStore<Preferences>`.
- `data/repository/RepositoryModule.kt`: add `@Binds @Singleton bindSettingsRepository`.
- `app/src/test/kotlin/com/example/cookbook/domain/repository/FakeSettingsRepository.kt`: in-memory fake backed by a `MutableStateFlow(false)`. Nothing uses it yet; AGENTS.md wants one per interface, and the ViewModel plan will.
- `app/src/test/kotlin/com/example/cookbook/data/repository/DefaultSettingsRepositoryTest.kt`: the five tests above.

Sketch of the shape (not final code):

```kotlin
interface SettingsRepository {
  /** `true` when only favourite recipes should be listed. `false` until the user chooses. */
  val favouritesOnly: Flow<Boolean>

  /** Stores [value]. Throws [java.io.IOException] if the write fails. */
  suspend fun setFavouritesOnly(value: Boolean)
}
```

## Risks

- **Kotlin 2.4 / AGP 9.5 with DataStore 1.3.0:** docs list no conflict but never mention these versions. `assembleDebug` in the first command shows any problem.
- **Two instances on one file:** guarded by `@Singleton` and by only the Hilt module calling `createSettingsDataStore` in production code. Nothing else may create a store over `settings`.
- **Key rename:** changing `favourites_only` or the file name silently resets users to the default.
- **Backup restore:** a restored file brings the old choice to a new device. Accepted.
- **No consumer yet:** until the ViewModel plan lands, the stored value has no visible effect in the app.

## References

- Existing patterns: `data/repository/DefaultRecipeRepository.kt`, `data/repository/RepositoryModule.kt`, `data/repository/IoDispatcherModule.kt`, `data/local/DatabaseModule.kt`, `domain/repository/RecipeRepository.kt`.
- Test patterns: `app/src/test/kotlin/com/example/cookbook/data/repository/DefaultRecipeRepositoryTest.kt`, `app/src/test/kotlin/com/example/cookbook/domain/repository/FakeRecipeRepository.kt`, `app/src/test/kotlin/com/example/cookbook/ui/MainDispatcherRule.kt`.
- Data layer that a later plan will use: `RecipeEntity.isFavourite` (`is_favourite`), `RecipeDao.setFavourite`.
- Earlier plans: `docs/plan/2026-11-17-feat-recipe-repository-refresh-plan.md`.
- Docs (fetched 2026-11-17):
  - https://developer.android.com/topic/libraries/architecture/datastore
  - https://developer.android.com/jetpack/androidx/releases/datastore
  - https://developer.android.com/reference/kotlin/androidx/datastore/preferences/core/PreferenceDataStoreFactory
  - https://developer.android.com/reference/kotlin/androidx/datastore/core/DataStore
