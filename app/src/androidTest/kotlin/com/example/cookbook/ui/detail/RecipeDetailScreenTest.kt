package com.example.cookbook.ui.detail

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.cookbook.domain.model.sampleRecipeDetail
import com.example.cookbook.ui.theme.CookbookTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** UI tests for the stateless [RecipeDetailScreen], with sample data and no ViewModel. */
class RecipeDetailScreenTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun loading_showsProgressIndicator() {
    setScreen(state = RecipeDetailUiState.Loading)

    composeTestRule.onNodeWithContentDescription("Loading recipe").assertIsDisplayed()
  }

  @Test
  fun success_showsIngredientsAndSteps() {
    setScreen(state = RecipeDetailUiState.Success(sampleRecipeDetail()))

    composeTestRule.onNodeWithText("Ingredients").assertIsDisplayed()
    composeTestRule.onNodeWithText("Steps").assertIsDisplayed()
    composeTestRule.onNodeWithText("spaghetti").assertIsDisplayed()
    composeTestRule.onNodeWithText("1. Boil the water").assertIsDisplayed()
  }

  @Test
  fun backArrow_callsOnBack() {
    var backCount = 0
    setScreen(state = RecipeDetailUiState.Success(sampleRecipeDetail()), onBack = { backCount++ })

    composeTestRule.onNodeWithContentDescription("Back").performClick()

    assertEquals(1, backCount)
  }

  @Test
  fun nullOnBack_hidesBackArrow() {
    setScreen(state = RecipeDetailUiState.Success(sampleRecipeDetail()), onBack = null)

    composeTestRule.onAllNodesWithContentDescription("Back").assertCountEquals(0)
  }

  @Test
  fun noSteps_hidesStepsHeading() {
    setScreen(state = RecipeDetailUiState.Success(sampleRecipeDetail(steps = emptyList())))

    composeTestRule.onAllNodesWithText("Steps").assertCountEquals(0)
  }

  @Test
  fun notFound_showsMessage() {
    setScreen(state = RecipeDetailUiState.Error(RecipeDetailError.NOT_FOUND))

    composeTestRule.onNodeWithText("This recipe is no longer available.").assertIsDisplayed()
  }

  @Test
  fun storageError_showsMessage() {
    setScreen(state = RecipeDetailUiState.Error(RecipeDetailError.STORAGE))

    composeTestRule
      .onNodeWithText("This recipe could not be read from this device.")
      .assertIsDisplayed()
  }

  private fun setScreen(state: RecipeDetailUiState, onBack: (() -> Unit)? = {}) {
    composeTestRule.setContent {
      CookbookTheme { RecipeDetailScreen(state = state, onBack = onBack) }
    }
  }
}
