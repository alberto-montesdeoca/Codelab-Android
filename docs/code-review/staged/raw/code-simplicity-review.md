## Simplification Analysis

### Core Purpose
Route all IO dispatching through `@IoDispatcher`, and let one instrumented test run the real `MainActivity` on in-memory fakes through a test-only Hilt module.

### Unnecessary Complexity Found
- `MainActivityWithFakesTest.kt:35-40`: the `waitUntil` already proves both nodes exist, then the two `assertExists()` calls re-check the same thing, with the same text repeated four times.
  - Simplification: drop the two trailing `assertExists()` lines, or replace the `waitUntil` with `onNodeWithText(...).assertExists()` after `waitForIdle()`.

### Code to Remove
- `MainActivityWithFakesTest.kt:39-40` - redundant re-assertion after `waitUntil`.
- Estimated LOC reduction: 2

### YAGNI Violations
- None. The two-step `@Provides` in `FakeRepositoryModule` is required (fakes have no `@Inject`, test needs the concrete type). `HiltTestRunner`, the source-set line and the dispatcher injection all serve the plan.

### Final Assessment
Total potential LOC reduction: about 3%
Complexity score: Low
Recommended action: Minor tweaks only
