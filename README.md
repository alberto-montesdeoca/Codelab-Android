# Codelab Android (Cookbook)

A recipe book app for Android built with Jetpack Compose. Browse recipes, see their details in an adaptive list-detail layout, mark favourites and add your own. It is a codelab project that demonstrates a layered, offline-first architecture.

## Requirements

| Tool | Version |
| --- | --- |
| JDK | 17 |
| Android Studio | A recent stable release with AGP 9.5 support |
| Android SDK | `compileSdk` / `targetSdk` 37, `minSdk` 24 |
| Device | An emulator or physical device running API 24+ |

Dependency versions live in [`gradle/libs.versions.toml`](gradle/libs.versions.toml).

## Getting Started

```sh
git clone https://github.com/alberto-montesdeoca/Codelab-Android.git
cd Codelab-Android
./gradlew installDebug
```

`installDebug` builds the app and installs it on the connected device or running emulator. You can also open the project in Android Studio and run the `app` configuration.

Recipes are fetched from [dummyjson.com](https://dummyjson.com/) (see `API_BASE_URL` in `app/build.gradle.kts`). The network is HTTPS only.

## Stack

- Kotlin and Jetpack Compose with Material 3
- Navigation 3 (`NavDisplay`, `NavKey`) with adaptive list-detail
- Hilt for dependency injection, KSP for annotation processing
- Room 3 with the bundled SQLite driver
- Retrofit, OkHttp and kotlinx.serialization
- Coroutines and Flow

## Architecture

The package root is `com.example.cookbook`, organised by feature first and then by layer:

```
ui/<feature>/        Screen, ViewModel and UiState
ui/navigation/       NavKeys and the single NavDisplay
ui/theme/            Material 3 theme
domain/model/        Plain Kotlin models
domain/repository/   Repository interfaces
domain/usecase/      Logic shared by more than one screen
data/local/          Room database, DAOs and entities
data/network/        Retrofit API and DTOs
data/repository/     Repository implementations and Hilt bindings
```

Key decisions:

- **Repository as the single source of truth.** Room is the source of truth. The network writes into the database and the UI observes the database through a `Flow`.
- **Stateless screens.** Each screen is split into a thin route (ViewModel and `collectAsStateWithLifecycle()`) and a stateless screen that takes plain data and lambdas.
- **One `StateFlow` per ViewModel.** The `UiState` is an immutable `sealed interface` (`Loading`, `Success`, `Error`). Events are ViewModel functions.
- **One-way data flow.** State goes down, events go up. Navigation is decided in `ui/navigation`, never inside a screen.
- **One model per layer.** DTO, entity and domain models are mapped at the boundary.

The full set of conventions is in [`AGENTS.md`](AGENTS.md). Implementation plans for each feature are in [`docs/plan`](docs/plan), and review notes are in [`docs/code-review`](docs/code-review).

## Testing

| Type | Location | Command |
| --- | --- | --- |
| Unit tests (fakes, no mocking library) | `app/src/test` | `./gradlew testDebugUnitTest` |
| Instrumented and Compose UI tests | `app/src/androidTest` | `./gradlew connectedDebugAndroidTest` |
| Screenshot tests | `app/src/screenshotTest` | `./gradlew testDebugScreenshotTestDefaultTestSuite` |

Instrumented tests need a booted emulator or device. Screenshot references live in `app/src/screenshotTestDefaultDebug/reference/`. Review every diff before updating them with `./gradlew updateDebugScreenshotTestDefaultTestSuite`.

## Quality Checks

Before opening a pull request, all of these must pass:

```sh
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew lint
```

## Tooling Notes

- **Room schemas.** Exported schemas are committed in `app/schemas/`. Never edit them by hand. Add a migration test whenever the schema version changes.
- **KSP.** Hilt and Room generate code at build time. If generated code looks stale, run `./gradlew clean assembleDebug`.
- **Screenshot tests.** `app/build.gradle.kts` sets `unitTests.isIncludeAndroidResources = true` and enables unit tests on the `release` variant. Keep both when changing the test setup.
- **Secrets.** Never store tokens or passwords in DataStore or SharedPreferences. Use the Android Keystore.
- **`local.properties`.** It is machine specific and git-ignored. Do not commit it.

## Accessibility and Localisation

- All user-facing text comes from `stringResource` and `MaterialTheme.typography` so it follows the user's font size.
- Icons and images have a content description or are decorative. Touch targets are at least 48dp.
- Layouts do not lock orientation or assume a fixed width.
