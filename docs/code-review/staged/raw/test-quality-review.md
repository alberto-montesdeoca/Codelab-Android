## Test Quality Review

Scope: staged Hilt test wiring (runner, FakeRepositoryModule, MainActivityWithFakesTest, androidTest source set, dispatcher injection in DatabaseModule and SettingsDataStore). Tests were not run: no device or emulator was used, and the plan states the instrumented run is a manual step.

### Coverage Summary
- Test run: not executed (instrumented test needs a device; unit tests unaffected by the diff except `DefaultSettingsRepositoryTest`, which already passes its own scope to `createSettingsDataStore`, so the removed default parameter does not break it)
- Files with tests: the new instrumented test covers the fake swap, runner and shared singleton. `DatabaseModule` and `provideSettingsDataStore` changes are DI plumbing with no behaviour change; the real graph is not exercised by any test (declared non-goal in the plan).
- Missing test files: none for new units.

### State Management Test Quality
- No ViewModel changes in this diff.

### UI Component Test Quality
- `MainActivityWithFakesTest`: Pass with minor notes.
  - Uses `createAndroidComposeRule` from `junit4.v2`, finds nodes by text, `HiltAndroidRule` at order 0 before the compose rule, fake injected and shared as a singleton. Matches AGENTS.md.
  - Seeds the fake after launch and uses `waitUntil`, so async settling is handled.
  - Only the success path is covered; the plan justifies this (failure path covered by ViewModel unit tests).

### Anti-Patterns Found
- **MainActivityWithFakesTest.kt:39-40** — Redundant assertions after waiting
  - Issue: `waitUntil` already proves both nodes exist; the trailing `assertExists()` calls repeat it, and the condition duplicates the `onAllNodesWithText` lookup.
  - Fix: keep `waitUntil` and drop the duplicate asserts, or keep only the asserts after `waitUntilAtLeastOneExists`.
- **app/build.gradle.kts:54** — Fragile shared source directory
  - Issue: AGENTS.md says a fake lives next to the interface's tests. Any test later added in `domain/repository` (for example a fake contract test) would be compiled into androidTest without JUnit-4 test deps like `kotlinx-coroutines-test` and fail the build.
  - Fix: move the fakes to a dedicated folder (e.g. `src/testFixtures`-style `src/sharedTest/kotlin`) added to both `test` and `androidTest` source sets.

### Recommendations
1. Run `./gradlew connectedDebugAndroidTest` on a device and record the result; the plan is not done until then.
2. Trim the redundant assertions in the new test.
3. Consider a dedicated shared-fakes directory to avoid the compile-leak risk.

### Verdict
No blocking issues; 2 suggestions.
