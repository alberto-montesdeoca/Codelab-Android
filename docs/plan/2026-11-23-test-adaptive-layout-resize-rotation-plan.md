---
title: "test: adaptive list-detail across resize and rotation"
type: test
date: 2026-11-23
---

## test: adaptive list-detail across resize and rotation - Standard

## Overview

The app already chooses between one and two panes by window width. Commit 23d0565 added a
Navigation 3 `ListDetailSceneStrategy` driven by `currentWindowAdaptiveInfoV2()`: expanded windows
(≥840dp) show the list beside the detail, and narrower windows show one pane at a time. The back
stack is saved state, so the open recipe survives a rotation, though no test proves it in two-pane.

Tests prove only part of this. They cover shrinking a wide window with a detail open and
recreating a compact window. Growing a narrow window, recreating a window as it crosses the
breakpoint, the medium breakpoint, and closing the form in two-pane have no test. This plan adds
those tests, a debug-only Hilt host activity they need, and a manual tablet check. Production
code does not change.

## Problem Statement / Motivation

The user asked for an adaptive layout that switches between one and two panes on rotation or
resize "without losing the selected recipe", decided "by available width, not by device". The
behaviour exists, but a regression in `Navigation.kt` (a captured `Boolean`, a changed directive,
a non-saveable back stack) could break the narrow→wide path or tablet rotation while every current
test still passes.

## Decisions

| Decision | Choice |
|---|---|
| Scope | Close the test gaps; keep the current behaviour (user choice). No list highlight for the open recipe. |
| Breakpoint | Two panes only at expanded width (≥840dp), the Material default from `calculatePaneScaffoldDirective` (user choice). A portrait tablet at 800dp shows one pane; a new test locks this. A large phone in landscape (about 915dp) therefore gets two panes, which follows "width, not device". |
| Closing or saving the form in two-pane | Both call `closeNewRecipe`, which returns to the recipe that was open (`[List, A, Form]` → `[List, A]`). Kept; a test locks it through "Close". |
| Rotation test host | `createAndroidComposeRule<MainActivity>` cannot run `StateRestorationTester`: `MainActivity` sets its own content, and `AndroidComposeUiTest.setContent` checks that `android.R.id.content` is empty (ui-test 1.12.1, `ComposeUiTest.android.kt:936`). Add an empty `@AndroidEntryPoint class HiltTestActivity : ComponentActivity()` in `app/src/debug/kotlin/com/example/cookbook/HiltTestActivity.kt`, declared `android:exported="false"` in `app/src/debug/AndroidManifest.xml`. This is the Hilt testing guide's pattern; `hiltViewModel()` needs an `@AndroidEntryPoint` host. |
| Rotation emulation | `StateRestorationTester(composeTestRule).setContent { DeviceConfigurationOverride(DeviceConfigurationOverride.WindowSize(windowSize)) { CookbookTheme { MainNavigation() } } }` with `windowSize` held in `mutableStateOf`. A rotation test sets the new size, then calls `emulateSavedInstanceStateRestore()`. The resize recomposes first; the restore then rebuilds the composition at the new width from saved state. `rememberNavBackStack` saves through `androidx.compose.runtime.saveable.rememberSerializable` (navigation3-runtime 1.2.1, `RememberNavBackStack.android.kt:23`), so the tester's registry captures it. ViewModels stay alive, which matches a rotation, not a process death. |
| Test class | One new `app/src/androidTest/kotlin/com/example/cookbook/ui/navigation/AdaptiveLayoutTest.kt` holds every new window-size test on `HiltTestActivity`. The three window-size tests in `MainActivityWithFakesTest` stay where they are. |
| Left to the manual check | Process death in two-pane, split screen and freeform drag, plus optional detail-scroll, predictive back, TalkBack and large-phone checks. `StateRestorationTester` keeps ViewModels alive, and Compose tests cannot see accessibility focus or the predictive back preview. |

## Proposed Solution

### Debug host activity

```kotlin
// app/src/debug/kotlin/com/example/cookbook/HiltTestActivity.kt
package com.example.cookbook

/** Empty Hilt host for instrumented tests that set their own content. Debug builds only. */
@AndroidEntryPoint class HiltTestActivity : ComponentActivity()
```

```xml
<!-- app/src/debug/AndroidManifest.xml -->
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <application>
        <activity android:name=".HiltTestActivity" android:exported="false" />
    </application>
</manifest>
```

### `AdaptiveLayoutTest`

`@HiltAndroidTest`, `@OptIn(ExperimentalTestApi::class)`, rules `HiltAndroidRule` (order 0) and
`createAndroidComposeRule<HiltTestActivity>()` from `androidx.compose.ui.test.junit4.v2`
(order 1). It injects `FakeRecipeRepository` and seeds "Pasta" with the lines "spaghetti" and
"Boil the water", as `MainActivityWithFakesTest.storePastaWithLines` does. Helpers:
`setWindow(size)` builds the `StateRestorationTester` content above; `resize(size)` sets
`windowSize` on the UI thread and waits for idle; `waitForText(text)`.

Sizes: `PHONE = DpSize(400.dp, 800.dp)`, `TABLET_PORTRAIT = DpSize(800.dp, 1280.dp)`,
`TABLET_LANDSCAPE = DpSize(1280.dp, 800.dp)`.

Nodes are found by text and content description ("Back", "Close", "New recipe", the placeholder
"Select a recipe to see its ingredients and steps."). Two-pane with Pasta open shows two "Pasta"
nodes: the list row and the detail top bar.

## Technical Considerations

- **Architecture:** no production change. `HiltTestActivity` lives in the debug source set, so the
  release APK never contains it. The fakes come from the existing `FakeRepositoryModule`.
- **State restoration:** the rotation tests prove that the saved back stack restores into a
  composition at the new width, and that the scene follows that width. Process death also drops
  ViewModels; the manual check covers it.
- **Accessibility:** unchanged. TalkBack focus after a rotation is an optional manual step.
- **Performance and security:** none. Test-only code; the debug activity is not exported.

## Tests

Instrumented, `app/src/androidTest/kotlin/com/example/cookbook/ui/navigation/AdaptiveLayoutTest.kt`:

| Test | Steps | Expected |
|---|---|---|
| `shrinkWithNothingSelected_showsListOnly` | `TABLET_LANDSCAPE`, wait for the placeholder, `resize(PHONE)` | no placeholder node, and "Pasta" still displayed |
| `growWithDetailOpen_showsBothPanes` | `PHONE`, click "Pasta", wait for "spaghetti", `resize(TABLET_LANDSCAPE)` | two "Pasta" nodes |
| `growWithDetailOpen_hidesBackArrow` | same steps | no "Back" node |
| `mediumWindow_showsOnePane` | `TABLET_PORTRAIT`, click "Pasta", wait for "spaghetti" | one "Pasta" node |
| `rotateToLandscape_keepsSelectedRecipe` | `TABLET_PORTRAIT`, open "Pasta", set `TABLET_LANDSCAPE`, `emulateSavedInstanceStateRestore()` | two "Pasta" nodes |
| `rotateToPortrait_keepsSelectedRecipe` | `TABLET_LANDSCAPE`, open "Pasta", set `TABLET_PORTRAIT`, `emulateSavedInstanceStateRestore()` | "spaghetti" displayed and no placeholder node |
| `closingFormInTwoPane_returnsToOpenRecipe` | `TABLET_LANDSCAPE`, open "Pasta", click "New recipe", wait for "Close", click "Close" | "spaghetti" displayed |

No unit, DAO or screenshot test changes: no ViewModel, repository or screen changes.

## Success Criteria

```success-criteria
GOAL: Tests prove that the list-detail layout follows window width, switches between one and two panes on resize and rotation without losing the selected recipe, and stays single-pane at medium width.

SUCCESS CRITERIA:
- The app builds, unit tests pass, lint is clean, and the androidTest sources compile | verify: ./gradlew assembleDebug testDebugUnitTest lint compileDebugAndroidTestKotlin
- Production code is unchanged by this plan | verify: git diff --quiet da8e9c8 -- app/src/main && test -z "$(git status --porcelain -- app/src/main)"
- The layout decides by window width, with no device or orientation checks | verify: grep -q "currentWindowAdaptiveInfoV2" app/src/main/kotlin/com/example/cookbook/ui/navigation/Navigation.kt && { grep -rnE 'screenOrientation|resizeableActivity="false"|smallestScreenWidthDp|isTablet|ORIENTATION_' app/src/main; [ $? -eq 1 ]; }
- The Hilt test host exists only in the debug source set and is not exported | verify: grep -q "class HiltTestActivity" app/src/debug/kotlin/com/example/cookbook/HiltTestActivity.kt && grep -q 'HiltTestActivity" android:exported="false"' app/src/debug/AndroidManifest.xml && { grep -rq "HiltTestActivity" app/src/main; [ $? -eq 1 ]; }
- Resizing either way, the medium breakpoint, rotation both ways, and closing the form in two-pane behave as planned | verify: ./gradlew connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.cookbook.ui.navigation.AdaptiveLayoutTest"
- The existing end-to-end tests still pass | verify: ./gradlew connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.cookbook.ui.main.MainActivityWithFakesTest"
- On a real tablet, rotation, resizing and process death keep the selected recipe | verify: manual 1. Start a Pixel Tablet emulator with android emulator start <name>, install the debug build, and confirm the package with adb shell pm list packages. 2. In portrait (800dp) open a recipe: it fills the window with a back arrow. 3. Rotate to landscape: list and detail show side by side, the same recipe is open, and there is no back arrow. 4. Rotate back: the same recipe fills the window with a back arrow. 5. In landscape with a recipe open, background the app, run adb shell am kill com.example.cookbook, and reopen: the same recipe shows in two panes. 6. Put the app in split screen (each half single-pane), open a recipe, then drag the divider to full screen: two panes show the same recipe. Optional: detail scroll kept across a rotation, the predictive back preview showing the placeholder, TalkBack focus after a rotation, and two panes on a large phone in landscape.

NON-GOALS:
- Changing the breakpoint, or two panes at medium width
- Highlighting the open recipe in the list
- Opening the newly saved recipe after saving the form in two-pane
- List scroll position across a resize
- Foldable posture and hinge handling
- Automated process-death tests and accessibility-focus assertions
- Moving the existing window-size tests out of MainActivityWithFakesTest
```

VERIFICATION COMMAND: ./gradlew assembleDebug testDebugUnitTest lint compileDebugAndroidTestKotlin && git diff --quiet da8e9c8 -- app/src/main && test -z "$(git status --porcelain -- app/src/main)" && grep -q "currentWindowAdaptiveInfoV2" app/src/main/kotlin/com/example/cookbook/ui/navigation/Navigation.kt && { grep -rnE 'screenOrientation|resizeableActivity="false"|smallestScreenWidthDp|isTablet|ORIENTATION_' app/src/main; [ $? -eq 1 ]; } && grep -q "class HiltTestActivity" app/src/debug/kotlin/com/example/cookbook/HiltTestActivity.kt && grep -q 'HiltTestActivity" android:exported="false"' app/src/debug/AndroidManifest.xml && { grep -rq "HiltTestActivity" app/src/main; [ $? -eq 1 ]; } && ./gradlew connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.example.cookbook.ui.navigation.AdaptiveLayoutTest,com.example.cookbook.ui.main.MainActivityWithFakesTest"

## Success Metrics

All seven `AdaptiveLayoutTest` tests pass on a booted compact emulator, and the existing suite
still passes. The manual check passes on a tablet emulator. A future change that breaks
narrow→wide, restoration across the breakpoint or the breakpoint itself fails a test.

## Dependencies & Risks

- **Emulator:** connected tests need a booted device; the manual check needs a tablet emulator.
- **Window-size override:** `DeviceConfigurationOverride.WindowSize` already drives the directive
  in `MainActivityWithFakesTest`, so the new tests rely on proven setup.
- **`StateRestorationTester` with Hilt:** if `hiltViewModel()` or the ViewModel-store decorator
  fails under the tester's re-emitted composition, record the cause in the PR, drop the two
  rotation tests, and let manual steps 2–4 carry rotation. Do not weaken their assertions.
- **A test may find a bug:** if one fails against the current code, fix `Navigation.kt` in the
  same PR and update the "production code unchanged" criterion to name the change.

## Plan review notes

Scope check: about 300 lines, test and debug source sets only. No split.

Simplicity findings applied: dropped `backAfterGrowing_clearsDetail` (same back stack as
`expandedWindow_backClearsDetail`), the list-scroll test (outside the request, weak assertion),
and `resizeWithFormOpen_keepsTypedText`; trimmed the close test to one assertion; cut the manual
check from ten steps to six plus optional notes; folded two decision rows.

Simplicity findings not applied: kept `rotateToPortrait_keepsSelectedRecipe`, since the user asked
for rotation both ways and no test restores a two-pane window into one pane; kept the
width-not-device grep, which checks the user's "decide by width, not by device" requirement
directly.

VGV findings applied: negated greps pass only on exit 1, so a typo or missing path fails; the
form-resize test was dropped (the form has no pane metadata, so it passed whatever
`Navigation.kt` did); the save decision now names both close and save; the column-count claim was
removed with the scroll test; the host-activity greps match the class name and its own manifest
line; the back-arrow assertion moved to its own test.

## References & Research

- Navigation and scene strategy: `app/src/main/kotlin/com/example/cookbook/ui/navigation/Navigation.kt:31`
- Existing window-size tests: `app/src/androidTest/kotlin/com/example/cookbook/ui/main/MainActivityWithFakesTest.kt` (`expandedWindow_*`, `resizeWithDetailOpen_showsBackArrow`, `setExpandedContent`)
- Fakes wiring: `app/src/androidTest/kotlin/com/example/cookbook/data/repository/FakeRepositoryModule.kt`
- Prior plan, with known limits and non-goals: `docs/plan/2026-11-23-feat-recipe-detail-navigation-plan.md`
- Commit 23d0565 (list-detail navigation), da8e9c8 (new recipe form)
- Sources checked: ui-test 1.12.1 `ComposeUiTest.android.kt:930–949` (`setContent` rejects an activity that already has content); ui-test-junit4 1.12.1 `StateRestorationTester.android.kt`; navigation3-runtime 1.2.1 `RememberNavBackStack.android.kt` (`rememberSerializable`)
- Hilt testing guide, "HiltTestActivity" for Compose tests: https://developer.android.com/training/dependency-injection/hilt-testing
- Project rules: `AGENTS.md`
