package com.example.cookbook.ui.newrecipe

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.cookbook.domain.model.RecipeValidationResult
import com.example.cookbook.ui.theme.CookbookTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** UI tests for the stateless [NewRecipeScreen], with sample forms and no ViewModel. */
class NewRecipeScreenTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun invalidForm_disablesSave() {
    setScreen(state = NewRecipeUiState.Editing(NewRecipeSamples.empty()))

    composeTestRule.onNodeWithText("Save").assertIsNotEnabled()
  }

  @Test
  fun validForm_saveCallsOnSave() {
    var saveCount = 0
    setScreen(state = NewRecipeUiState.Editing(NewRecipeSamples.valid()), onSave = { saveCount++ })

    composeTestRule.onNodeWithText("Save").performClick()

    assertEquals(1, saveCount)
  }

  @Test
  fun saving_disablesSave() {
    setScreen(state = NewRecipeUiState.Saving(NewRecipeSamples.valid()))

    composeTestRule.onNodeWithText("Save").assertIsNotEnabled()
  }

  @Test
  fun untouchedForm_showsHints() {
    setScreen(state = NewRecipeUiState.Editing(NewRecipeSamples.empty()))

    composeTestRule.onNodeWithText("Required").assertIsDisplayed()
    composeTestRule.onNodeWithText("1 to 600").assertIsDisplayed()
  }

  @Test
  fun titleError_showsMessage() {
    setScreen(
      state =
        NewRecipeUiState.Editing(
          NewRecipeSamples.empty().copy(titleError = RecipeValidationResult.BLANK_TITLE)
        )
    )

    composeTestRule.onNodeWithText("Enter a title").assertIsDisplayed()
  }

  @Test
  fun titleError_isTheFieldsErrorForAccessibility() {
    setScreen(
      state =
        NewRecipeUiState.Editing(
          NewRecipeSamples.empty().copy(titleError = RecipeValidationResult.BLANK_TITLE)
        )
    )

    composeTestRule
      .onNodeWithText("Title")
      .assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, "Enter a title"))
  }

  @Test
  fun titleTooLong_showsMessage() {
    setScreen(
      state =
        NewRecipeUiState.Editing(
          NewRecipeSamples.empty().copy(titleError = RecipeValidationResult.TITLE_TOO_LONG)
        )
    )

    composeTestRule.onNodeWithText("Use 80 characters or fewer").assertIsDisplayed()
  }

  @Test
  fun minutesError_showsMessage() {
    setScreen(
      state =
        NewRecipeUiState.Editing(
          NewRecipeSamples.empty().copy(minutesError = RecipeValidationResult.MINUTES_OUT_OF_RANGE)
        )
    )

    composeTestRule.onNodeWithText("Enter whole minutes from 1 to 600").assertIsDisplayed()
  }

  @Test
  fun ingredientsError_showsMessage() {
    setScreen(
      state =
        NewRecipeUiState.Editing(
          NewRecipeSamples.empty().copy(ingredientsError = RecipeValidationResult.NO_INGREDIENTS)
        )
    )

    composeTestRule.onNodeWithText("Add at least one ingredient").assertIsDisplayed()
  }

  @Test
  fun saveFailed_enablesSaveForARetry() {
    setScreen(state = NewRecipeUiState.SaveFailed(NewRecipeSamples.valid()))

    composeTestRule.onNodeWithText("Save").assertIsEnabled()
  }

  @Test
  fun typing_editsEachField() {
    val form = NewRecipeSamples.empty()
    setScreen(state = NewRecipeUiState.Editing(form))

    composeTestRule.onNodeWithText("Title").performTextInput("Soup")
    composeTestRule.onNodeWithText("Minutes").performTextInput("30")
    composeTestRule.onNodeWithText("Ingredients").performTextInput("water")
    composeTestRule.onNodeWithText("Steps").performTextInput("Boil")

    assertEquals(
      listOf("Soup", "30", "water", "Boil"),
      form.fields.let { listOf(it.title, it.minutes, it.ingredients, it.steps) }
        .map { it.text.toString() },
    )
  }

  @Test
  fun saveFailed_showsMessage() {
    setScreen(state = NewRecipeUiState.SaveFailed(NewRecipeSamples.valid()))

    composeTestRule.onNodeWithText("The recipe could not be saved. Try again.").assertIsDisplayed()
  }

  @Test
  fun close_callsOnClose() {
    var closeCount = 0
    setScreen(
      state = NewRecipeUiState.Editing(NewRecipeSamples.empty()),
      onClose = { closeCount++ },
    )

    composeTestRule.onNodeWithContentDescription("Close").performClick()

    assertEquals(1, closeCount)
  }

  private fun setScreen(
    state: NewRecipeUiState,
    onSave: () -> Unit = {},
    onClose: () -> Unit = {},
  ) {
    composeTestRule.setContent {
      CookbookTheme {
        NewRecipeScreen(state = state, onSave = onSave, onClose = onClose)
      }
    }
  }
}
