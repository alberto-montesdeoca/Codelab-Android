## Architecture Review

### Layer Separation
- Violations found: 1
  - `app/src/main/kotlin/com/example/cookbook/data/local/DatabaseModule.kt:6` and `app/src/main/kotlin/com/example/cookbook/data/local/SettingsDataStore.kt:11` — `data/local` now imports `IoDispatcher` from `data/repository`. `data/repository` already imports `data/local` (`DefaultRecipeRepository.kt:3-4`, `DefaultSettingsRepository.kt:7`), so the two packages form a cycle. The qualifier is generic infrastructure, not a repository concern, and lives in the wrong package.
- Clean files: HiltTestRunner.kt, FakeRepositoryModule.kt, MainActivityWithFakesTest.kt (the test imports only domain models/repositories and `MainActivity`), build.gradle.kts, libs.versions.toml.

### State Management Assessment
- No ViewModel, UiState or screen changed. MainActivityWithFakesTest drives the real `hiltViewModel()` through the repository interfaces, which matches rules 3 and 4 in AGENTS.md. No Mockito/MockK added.

### Dependency Direction
- Direction violations: 1
  - `data.local` -> `data.repository` -> `data.local` (package-level cycle, see above).
- Clean dependencies: androidTest -> domain (fakes, models); `FakeRepositoryModule` sits in package `data.repository` only to reach the `internal` `RepositoryModule`, which is acceptable. Shared fakes depend only on `domain.model`, so sharing the folder with androidTest leaks no data-layer code.

### Package Structure
- app module: Complete. Version catalog entry added, `hilt-android-testing` and `kspAndroidTest` wired, runner registered, fakes shared by source-set directory with a guarding comment.

### Verdict
Fix 1 violation before merging: move `IoDispatcher` (and `IoDispatcherModule`) out of `data/repository` so `data/local` no longer depends on it.
