package com.example.cookbook.ui.navigation

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.WindowSize
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.example.cookbook.HiltTestActivity
import com.example.cookbook.domain.model.sampleRecipe
import com.example.cookbook.domain.repository.FakeRecipeRepository
import com.example.cookbook.ui.theme.CookbookTheme
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import javax.inject.Inject
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * Drives [MainNavigation] through window-size changes on the in-memory fakes. A rotation is a new
 * window size followed by a saved-state restore; ViewModels survive it, as they do a real rotation.
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
class AdaptiveLayoutTest {

  @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)

  @get:Rule(order = 1) val composeTestRule = createAndroidComposeRule<HiltTestActivity>()

  @Inject lateinit var fakeRecipes: FakeRecipeRepository

  private val windowSize = mutableStateOf(PHONE)

  private val restorationTester = StateRestorationTester(composeTestRule)

  @Before
  fun setup() {
    hiltRule.inject()
    val pasta = sampleRecipe(1, "Pasta")
    fakeRecipes.setDetailLines(pasta.id, listOf("spaghetti"), listOf("Boil the water"))
    fakeRecipes.setRecipes(listOf(pasta))
  }

  @Test
  fun shrinkWithNothingSelected_showsListOnly() {
    setWindow(TABLET_LANDSCAPE)
    waitFor(hasText(PLACEHOLDER))

    resize(PHONE)

    composeTestRule.onAllNodesWithText(PLACEHOLDER).assertCountEquals(0)
    composeTestRule.onNodeWithText("Pasta").assertIsDisplayed()
  }

  @Test
  fun growWithDetailOpen_showsBothPanes() {
    setWindow(PHONE)
    openPasta()

    resize(TABLET_LANDSCAPE)

    // One "Pasta" in the list row and one in the detail's top bar.
    composeTestRule.onAllNodesWithText("Pasta").assertCountEquals(2)
  }

  @Test
  fun growWithDetailOpen_hidesBackArrow() {
    setWindow(PHONE)
    openPasta()

    resize(TABLET_LANDSCAPE)

    composeTestRule.onNodeWithText("spaghetti").assertIsDisplayed()
    composeTestRule.onAllNodesWithContentDescription("Back").assertCountEquals(0)
  }

  @Test
  fun mediumWindow_showsOnePane() {
    setWindow(TABLET_PORTRAIT)
    openPasta()

    composeTestRule.onAllNodesWithText("Pasta").assertCountEquals(1)
  }

  @Test
  fun rotateToLandscape_keepsSelectedRecipe() {
    setWindow(TABLET_PORTRAIT)
    openPasta()

    rotate(TABLET_LANDSCAPE)

    waitFor(hasText("spaghetti"))
    composeTestRule.onAllNodesWithText("Pasta").assertCountEquals(2)
  }

  @Test
  fun rotateToPortrait_keepsSelectedRecipe() {
    setWindow(TABLET_LANDSCAPE)
    openPasta()

    rotate(TABLET_PORTRAIT)

    waitFor(hasText("spaghetti"))
    composeTestRule.onNodeWithText("spaghetti").assertIsDisplayed()
    composeTestRule.onAllNodesWithText("Pasta").assertCountEquals(1)
  }

  @Test
  fun closingFormInTwoPane_returnsToOpenRecipe() {
    setWindow(TABLET_LANDSCAPE)
    openPasta()
    composeTestRule.onNodeWithText("New recipe").performClick()
    waitFor(hasContentDescription("Close"))

    composeTestRule.onNodeWithContentDescription("Close").performClick()

    waitFor(hasText("spaghetti"))
    composeTestRule.onNodeWithText("spaghetti").assertIsDisplayed()
  }

  /** Shows [MainNavigation] in a window of [size] that the test can later resize or restore. */
  private fun setWindow(size: DpSize) {
    composeTestRule.runOnUiThread { windowSize.value = size }
    restorationTester.setContent {
      DeviceConfigurationOverride(DeviceConfigurationOverride.WindowSize(windowSize.value)) {
        CookbookTheme { MainNavigation() }
      }
    }
    composeTestRule.waitForIdle()
  }

  private fun resize(size: DpSize) {
    composeTestRule.runOnUiThread { windowSize.value = size }
    composeTestRule.waitForIdle()
  }

  /**
   * A rotation: the window takes its new size, then the composition saves its state, is disposed and
   * comes back from that saved state. The activity and its ViewModels stay alive.
   */
  private fun rotate(size: DpSize) {
    resize(size)
    restorationTester.emulateSavedInstanceStateRestore()
  }

  private fun openPasta() {
    waitFor(hasText("Pasta"))
    composeTestRule.onNodeWithText("Pasta").performClick()
    waitFor(hasText("spaghetti"))
  }

  private fun waitFor(matcher: SemanticsMatcher) {
    composeTestRule.waitUntilAtLeastOneExists(matcher, timeoutMillis = 5_000)
  }

  private companion object {
    const val PLACEHOLDER = "Select a recipe to see its ingredients and steps."
    val PHONE = DpSize(400.dp, 800.dp)
    val TABLET_PORTRAIT = DpSize(800.dp, 1280.dp)
    val TABLET_LANDSCAPE = DpSize(1280.dp, 800.dp)
  }
}
