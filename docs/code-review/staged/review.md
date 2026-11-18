# Code Review — staged changes (wire the dependencies)

3 findings · 🔴 0 critical · 🟡 1 important · 🔵 2 suggestions
Across 3 files. Agents: vgv-review-agent, architecture-review-agent, test-quality-review-agent, code-simplicity-review-agent.

## Findings Index

| ID | Severity | Rule | Location | Finding |
|----|----------|------|----------|---------|
| FINDING-01 | 🟡 Important | `architecture/package-dependency-cycle` | `app/src/main/kotlin/com/example/cookbook/data/local/DatabaseModule.kt:6` | Move IoDispatcher qualifier out of data/repository to break the data.local cycle |
| FINDING-02 | 🔵 Suggestion | `vgv/fragile-shared-source-set` | `app/build.gradle.kts:54` | Make the fakes-only shared folder rule structural |
| FINDING-03 | 🔵 Suggestion | `vgv/redundant-assertions` | `app/src/androidTest/kotlin/com/example/cookbook/ui/main/MainActivityWithFakesTest.kt:39` | Drop duplicate existence checks after waitUntil |

## Important

### FINDING-01 · `architecture/package-dependency-cycle` · `app/src/main/kotlin/com/example/cookbook/data/local/DatabaseModule.kt:6`
Move IoDispatcher qualifier out of data/repository to break the data.local cycle.
- **Why**: `data/local` now imports `data/repository` (`DatabaseModule.kt:6`, `SettingsDataStore.kt:11`) while `data/repository` already imports `data/local` (`DefaultRecipeRepository.kt:3`, `DefaultSettingsRepository.kt:7`), a circular package dependency; a generic qualifier is not a repository concern.
- **Fix**: Move `IoDispatcher` and `IoDispatcherModule` to a neutral package (e.g. `com.example.cookbook.di` or `data/dispatcher`) that both import. Note: the plan's success criteria name `data/repository/IoDispatcherModule.kt` in a grep, so moving it means updating that path.
- **Reported by**: architecture-review-agent · [details](raw/architecture-review.md)

## Suggestions

### FINDING-02 · `vgv/fragile-shared-source-set` · `app/build.gradle.kts:54`
Make the fakes-only shared folder rule structural.
- **Why**: The "only fakes here" guard is just a comment; any future file in `src/test/.../domain/repository` silently compiles into androidTest, without JUnit and coroutines-test, and breaks the build.
- **Fix**: Move the fakes to a dedicated shared folder (e.g. `src/sharedTest`) added to both the test and androidTest source sets, or accept the risk knowingly.
- **Reported by**: vgv-review-agent, test-quality-review-agent · [details](raw/vgv-review.md)

### FINDING-03 · `vgv/redundant-assertions` · `app/src/androidTest/kotlin/com/example/cookbook/ui/main/MainActivityWithFakesTest.kt:39`
Drop duplicate existence checks after waitUntil.
- **Why**: The `waitUntil` predicate already proves both nodes exist, so the trailing `assertExists` calls add no signal.
- **Fix**: Remove the two `assertExists` lines (39-40), or keep them and drop the predicate in favour of `waitUntilAtLeastOneExists`.
- **Reported by**: vgv-review-agent, test-quality-review-agent, code-simplicity-review-agent · [details](raw/vgv-review.md)

## Why this matters

Nothing blocks the merge. The one lever worth pulling is FINDING-01: moving the dispatcher qualifier now is a small change, and it stops `data/local` and `data/repository` from depending on each other before more code builds on it.
