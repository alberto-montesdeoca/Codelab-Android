package com.example.cookbook.ui.main

import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.WindowSize
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import com.example.cookbook.MainActivity
import com.example.cookbook.domain.model.sampleRecipe
import com.example.cookbook.domain.repository.FakeRecipeRepository
import com.example.cookbook.ui.navigation.MainNavigation
import com.example.cookbook.ui.theme.CookbookTheme
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import javax.inject.Inject
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * Runs the real [MainActivity] and `hiltViewModel()` on the in-memory fakes. The device is assumed
 * compact; the expanded-window tests force their own window size.
 */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
class MainActivityWithFakesTest {

  @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)

  @get:Rule(order = 1) val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Inject lateinit var fakeRecipes: FakeRecipeRepository

  @Before
  fun setup() {
    hiltRule.inject()
  }

  @Test
  fun recipesInFake_appearOnRecipeList() {
    fakeRecipes.setRecipes(listOf(sampleRecipe(1, "Sample1"), sampleRecipe(2, "Sample2")))

    composeTestRule.waitUntil(timeoutMillis = 5_000) {
      composeTestRule.onAllNodesWithText("Sample1").fetchSemanticsNodes().isNotEmpty() &&
        composeTestRule.onAllNodesWithText("Sample2").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithText("Sample1").assertIsDisplayed()
  }

  @Test
  fun filterSwitch_hidesNonFavourites() {
    fakeRecipes.setRecipes(
      listOf(sampleRecipe(1, "Pasta", isFavourite = true), sampleRecipe(2, "Soup"))
    )
    composeTestRule.waitUntil(timeoutMillis = 5_000) {
      composeTestRule.onAllNodesWithText("Soup").fetchSemanticsNodes().isNotEmpty()
    }

    composeTestRule.onNodeWithText("Favourites only").performClick()
    composeTestRule.waitUntilDoesNotExist(hasText("Soup"), timeoutMillis = 5_000)

    composeTestRule.onNodeWithText("Pasta").assertIsDisplayed()
    composeTestRule.onNodeWithText("2 recipes").assertIsDisplayed()
  }

  @Test
  fun selectingRecipe_opensDetail() {
    storePastaWithLines()
    waitForText("Pasta")

    composeTestRule.onNodeWithText("Pasta").performClick()

    waitForText("spaghetti")
    composeTestRule.onNodeWithText("spaghetti").assertIsDisplayed()
    composeTestRule.onNodeWithText("1. Boil the water").assertIsDisplayed()
  }

  @Test
  fun back_restoresScrollPosition() {
    fakeRecipes.setRecipes((1L..30L).map { sampleRecipe(it, "Recipe $it") })
    waitForText("30 recipes")
    composeTestRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Recipe 25"))
    composeTestRule.onNodeWithText("Recipe 25").performClick()
    waitForText("Ingredients")

    Espresso.pressBack()

    waitForText("Recipe 25")
    composeTestRule.onNodeWithText("Recipe 25").assertIsDisplayed()
    // The header sits above Recipe 25, so its absence proves the grid kept its scroll position
    // instead of resetting to the top.
    composeTestRule.onAllNodesWithText("30 recipes").assertCountEquals(0)
  }

  @Test
  fun openDetail_survivesRecreate() {
    storePastaWithLines()
    waitForText("Pasta")
    composeTestRule.onNodeWithText("Pasta").performClick()
    waitForText("spaghetti")

    composeTestRule.activityRule.scenario.recreate()

    waitForText("spaghetti")
    composeTestRule.onNodeWithText("spaghetti").assertIsDisplayed()
  }

  @Test
  fun expandedWindow_showsPlaceholderThenDetailWithoutArrow() {
    storePastaWithLines()
    setExpandedContent()
    waitForText(PLACEHOLDER)

    composeTestRule.onNodeWithText("Pasta").performClick()

    waitForText("spaghetti")
    // One "Pasta" in the list row and one in the detail's top bar.
    composeTestRule.onAllNodesWithText("Pasta").assertCountEquals(2)
    composeTestRule.onAllNodesWithContentDescription("Back").assertCountEquals(0)
  }

  @Test
  fun expandedWindow_backClearsDetail() {
    storePastaWithLines()
    setExpandedContent()
    waitForText(PLACEHOLDER)
    composeTestRule.onNodeWithText("Pasta").performClick()
    waitForText("spaghetti")

    Espresso.pressBack()

    waitForText(PLACEHOLDER)
    composeTestRule.onNodeWithText(PLACEHOLDER).assertIsDisplayed()
    assertFalse(composeTestRule.activity.isFinishing)
  }

  @Test
  fun resizeWithDetailOpen_showsBackArrow() {
    storePastaWithLines()
    setExpandedContent()
    waitForText(PLACEHOLDER)
    composeTestRule.onNodeWithText("Pasta").performClick()
    waitForText("spaghetti")

    composeTestRule.runOnUiThread { windowSize.value = DpSize(400.dp, 800.dp) }
    composeTestRule.waitForIdle()

    composeTestRule.waitUntilAtLeastOneExists(hasContentDescription("Back"), timeoutMillis = 5_000)
    composeTestRule.onAllNodesWithText(PLACEHOLDER).assertCountEquals(0)
  }

  @Test
  fun newRecipe_savedAppearsInListMarkedYours() {
    waitForText("New recipe")
    composeTestRule.onNodeWithText("New recipe").performClick()
    waitForText("Title")

    composeTestRule.onNodeWithText("Title").performTextInput("Stew")
    composeTestRule.onNodeWithText("Minutes").performTextInput("30")
    composeTestRule.onNodeWithText("Ingredients").performTextInput("water")
    composeTestRule.onNodeWithText("Save").performClick()

    waitForText("Yours")
    composeTestRule.onAllNodesWithText("Minutes").assertCountEquals(0)
    composeTestRule.onNodeWithText("Stew").assertIsDisplayed()
    composeTestRule.onNodeWithText("Yours").assertIsDisplayed()
  }

  /** The form comes back after recreation only if `NewRecipeKey` serializes. */
  @Test
  fun newRecipe_formStaysOpenAfterRecreate() {
    waitForText("New recipe")
    composeTestRule.onNodeWithText("New recipe").performClick()
    waitForText("Title")
    composeTestRule.onNodeWithText("Title").performTextInput("Stew")

    composeTestRule.activityRule.scenario.recreate()

    waitForText("Stew")
    composeTestRule.onNodeWithText("Stew").assertIsDisplayed()
    composeTestRule.onNodeWithText("Minutes").assertIsDisplayed()
  }

  private val windowSize = mutableStateOf(DpSize(1200.dp, 800.dp))

  private fun storePastaWithLines() {
    val pasta = sampleRecipe(1, "Pasta")
    fakeRecipes.setDetailLines(pasta.id, listOf("spaghetti"), listOf("Boil the water"))
    fakeRecipes.setRecipes(listOf(pasta))
  }

  /** Replaces the activity content with [MainNavigation] in a window of [windowSize]. */
  private fun setExpandedContent() {
    composeTestRule.runOnUiThread {
      composeTestRule.activity.setContent {
        DeviceConfigurationOverride(DeviceConfigurationOverride.WindowSize(windowSize.value)) {
          CookbookTheme { MainNavigation() }
        }
      }
    }
    composeTestRule.waitForIdle()
  }

  private fun waitForText(text: String) {
    composeTestRule.waitUntilAtLeastOneExists(hasText(text), timeoutMillis = 5_000)
  }

  private companion object {
    const val PLACEHOLDER = "Select a recipe to see its ingredients and steps."
  }
}
