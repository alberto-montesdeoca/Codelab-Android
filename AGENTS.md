# Cookbook (Android)

## Stack
- Kotlin 2.4, Jetpack Compose (BOM 2026.09), Material 3
- Hilt for DI, KSP for annotation processing
- Room 3 (`androidx.room3`) with the bundled SQLite driver
- Navigation 3 (`NavDisplay`, `NavKey`)
- Retrofit + OkHttp with kotlinx.serialization
- Coroutines and Flow; JUnit 4 and `kotlinx-coroutines-test`
- AGP 9.5, JDK 17, `compileSdk`/`targetSdk` 37, `minSdk` 24
- Dependency versions live in `gradle/libs.versions.toml`. Add new ones there, never inline.

## Layout
Package root: `com.example.cookbook`. Organise by feature first, then by layer.
```
ui/<feature>/        Screen + ViewModel + UiState
ui/navigation/       NavKeys and the single NavDisplay
ui/theme/            Material 3 theme
domain/model/        Plain Kotlin models
domain/repository/   Repository interfaces
data/local/          Room database, DAOs, entities
data/network/        Retrofit API, DTOs
data/repository/     Repository implementations and their Hilt bindings
```

## Architecture rules
1. **Stateless screens.** A screen composable takes plain data and lambdas and has no ViewModel.
   - Split each screen in two. The route is a thin composable that gets the ViewModel with `hiltViewModel()` and reads state with `collectAsStateWithLifecycle()`. The screen below it is stateless.
   - Every composable accepts a `modifier: Modifier = Modifier`.
   - Hoist state only as high as the lowest common parent that needs it. Use `rememberSaveable` for local UI state that must survive rotation.
   - Every screen has a `@Preview` fed with sample data, no database or network.
2. **One `StateFlow` per ViewModel.**
   - Expose a single `val uiState: StateFlow<XUiState>` built with `stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)`.
   - `UiState` is an immutable `sealed interface` (`Loading`, `Success`, `Error`). Do not use `isLoading`/`hasError` flags.
   - Handle UI events with ViewModel functions (`onToggleRead(...)`). Do not expose extra flows for them.
   - No `Context`, composables or `View` types in a ViewModel.
   - Never use `GlobalScope`. Launch work in `viewModelScope`.
   - Exception: a form's text lives in `TextFieldState` holders owned by the ViewModel and carried in `uiState` (see `ui/newrecipe`). A text field fed from an async `StateFlow` drops typed characters.
3. **Repository is the single source of truth.**
   - The UI only talks to repository interfaces in `domain/repository`.
   - Room is the source of truth. The network writes into the database and the UI observes the database through a `Flow`.
   - Repositories expose immutable domain models and are main-safe: the repository picks the dispatcher, not the caller.
   - Keep one model per layer (DTO, entity, domain). Map at the boundary so API changes never reach the UI.
4. **Fakes for tests, no mocking library.**
   - Write one in-memory `Fake<Name>Repository` per repository interface. Keep it next to the interface's tests and reuse it in unit tests, UI tests and previews.
   - Do not add Mockito or MockK.
5. **Data flows one way.** State goes down to the UI, events go up to the owner. Screens do not navigate by themselves: they take callbacks such as `onItemClick`, and `ui/navigation` decides what opens.

## Other practices
- Dependency injection: constructors only. Bind interfaces with `@Binds` in a Hilt module. Depend on the interface, never the concrete class.
  - Exception: `RecipeDao` is an `abstract class` so it can hold `@Transaction` methods with a body. Room DAOs are injected as that type; repositories are still the interfaces the UI depends on.
- Domain layer: only models, repository interfaces and logic shared by more than one screen. Do not wrap a repository call in a use case that just forwards it.
- Null safety and types: no `!!`. Use enums and `@JvmInline value class` for closed sets and ids. Do not add an `else` branch to a `when` over your own sealed types.
- Coroutines: catch specific exceptions, never a blanket `catch (e: Exception)` that swallows `CancellationException`.
- Exceptions across layers: a repository translates library exceptions (SQLite, IO) into a domain exception. A ViewModel catches only that domain exception, never a library type, and never installs a `CoroutineExceptionHandler` to hide failures.
- Networking: HTTPS only, no cleartext exceptions.
- Room: name tables and columns explicitly. Filter and sort in the query. Never `SELECT *` (or `table.*`): list the columns each query needs. Commit exported schemas in `app/schemas/`, and add a migration test whenever the schema version changes.
- Secrets: never store tokens or passwords in DataStore or SharedPreferences. Use the Android Keystore.
- Lists: give `LazyColumn` items a stable `key`.
- UI text: use `stringResource` and `MaterialTheme.typography` (sp units) so text follows the user's size setting. Do not lock orientation or assume a fixed width.
- Accessibility:
  - Every icon and image has a `contentDescription` or is decorative.
  - Labels are short and leave out the control type ("Delete recipe", not "Delete recipe button").
  - Touch targets are at least 48dp.
  - Contrast is at least 4.5:1 for body text.
  - Reading order follows visual order.

## Testing
- Pyramid: many unit tests with fakes, a few DAO tests, a handful of UI tests.
- ViewModel tests use `runTest` and a `MainDispatcherRule`. Collect `uiState` in `backgroundScope` so `WhileSubscribed` starts. Test with a fake that succeeds and one that fails.
- UI tests use `createComposeRule` from `androidx.compose.ui.test.junit4.v2` on the stateless screen. Find nodes by text or role. If a node can't be found, fix the accessibility label before adding a test tag.
- DAO tests use the real Room in memory, with the bundled driver.
- Name a test after the behaviour (`blankTitle_isMissingTitle`). A test has one reason to fail and uses no real network, disk or clock.
- Write or update tests with every change to a ViewModel, repository or screen.
- Unit tests go in `app/src/test`. Instrumented and Compose UI tests go in `app/src/androidTest`.
- Screenshot tests are `@PreviewTest` functions in `app/src/screenshotTest` (AGP test suite `screenshotTest`). References are in `app/src/screenshotTestDefaultDebug/reference/`. Review every diff before updating references.
- `app/build.gradle.kts` has two settings the screenshot engine needs: `unitTests.isIncludeAndroidResources = true`, and `enableUnitTest` on the `release` variant (AGP 9 disables it by default; the cast to `HasUnitTestBuilder` is the documented API). Keep both when changing the test setup.

## Commands
- Build: `./gradlew assembleDebug`
- Unit tests: `./gradlew testDebugUnitTest`
- One test class: `./gradlew testDebugUnitTest --tests "com.example.cookbook.ui.main.MainScreenViewModelTest"`
- Instrumented and UI tests (a booted device or emulator is needed; start one with `android emulator start <name>`): `./gradlew connectedDebugAndroidTest`
- Lint: `./gradlew lint`
- Screenshot tests: `./gradlew testDebugScreenshotTestDefaultTestSuite`. Update references only after reviewing the diffs: `./gradlew updateDebugScreenshotTestDefaultTestSuite`.
- Before finishing a task, run `assembleDebug`, `testDebugUnitTest` and `lint`. All must pass.

## Workflow
- Use the `android` CLI (load the `android-cli` skill first) for any native Android work: SDK setup, emulators and devices, installing and running the app, screenshots and layout inspection, rendering Compose previews, analysing APKs/AABs, and docs lookups. Prefer it over raw `adb`, `emulator`, `sdkmanager` or web searches. Gradle commands above still build and test. After installing or running the app, confirm the package is present with `adb shell pm list packages`; if it is missing, reinstall with `adb install -r <apk>`.
- Search the official Android docs (`android docs`) before using an API you have not seen in this project. If the docs don't name a type or behaviour you rely on, confirm it in the library source or the dependency jar before you use it. Where the Android docs and this file disagree, this file wins; record the reason in the plan.
- Don't edit generated files (`build/`, `app/schemas/` by hand) or `local.properties`.
- Keep this file short. Put rules that matter only now and then in a skill.
