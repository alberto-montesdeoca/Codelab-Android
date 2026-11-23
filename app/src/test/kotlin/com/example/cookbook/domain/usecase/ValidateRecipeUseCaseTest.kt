package com.example.cookbook.domain.usecase

import com.example.cookbook.domain.model.RecipeValidationResult
import com.example.cookbook.domain.usecase.ValidateRecipeUseCase.Companion.MAX_MINUTES
import com.example.cookbook.domain.usecase.ValidateRecipeUseCase.Companion.MAX_TITLE_LENGTH
import com.example.cookbook.domain.usecase.ValidateRecipeUseCase.Companion.MIN_MINUTES
import org.junit.Assert.assertEquals
import org.junit.Test

class ValidateRecipeUseCaseTest {
  private val validate = ValidateRecipeUseCase()

  @Test
  fun blankTitle_isBlankTitle() {
    val result =
      validate(title = "   ", totalMinutes = VALID_MINUTES, ingredients = VALID_INGREDIENTS)

    assertEquals(RecipeValidationResult.BLANK_TITLE, result)
  }

  @Test
  fun titleOf81Characters_isTitleTooLong() {
    val result =
      validate(
        title = "a".repeat(MAX_TITLE_LENGTH + 1),
        totalMinutes = VALID_MINUTES,
        ingredients = VALID_INGREDIENTS,
      )

    assertEquals(RecipeValidationResult.TITLE_TOO_LONG, result)
  }

  @Test
  fun zeroMinutes_isMinutesOutOfRange() {
    val result =
      validate(title = VALID_TITLE, totalMinutes = MIN_MINUTES - 1, ingredients = VALID_INGREDIENTS)

    assertEquals(RecipeValidationResult.MINUTES_OUT_OF_RANGE, result)
  }

  @Test
  fun minutesAboveMaximum_isMinutesOutOfRange() {
    val result =
      validate(title = VALID_TITLE, totalMinutes = MAX_MINUTES + 1, ingredients = VALID_INGREDIENTS)

    assertEquals(RecipeValidationResult.MINUTES_OUT_OF_RANGE, result)
  }

  @Test
  fun noIngredients_isNoIngredients() {
    val result =
      validate(title = VALID_TITLE, totalMinutes = VALID_MINUTES, ingredients = emptyList())

    assertEquals(RecipeValidationResult.NO_INGREDIENTS, result)
  }

  @Test
  fun onlyBlankIngredients_isNoIngredients() {
    val result =
      validate(title = VALID_TITLE, totalMinutes = VALID_MINUTES, ingredients = listOf("", "  "))

    assertEquals(RecipeValidationResult.NO_INGREDIENTS, result)
  }

  @Test
  fun validRecipe_isValid() {
    val result =
      validate(title = VALID_TITLE, totalMinutes = VALID_MINUTES, ingredients = VALID_INGREDIENTS)

    assertEquals(RecipeValidationResult.VALID, result)
  }

  @Test
  fun blankAndFilledIngredients_isValid() {
    val result =
      validate(
        title = VALID_TITLE,
        totalMinutes = VALID_MINUTES,
        ingredients = listOf("", "Spaghetti"),
      )

    assertEquals(RecipeValidationResult.VALID, result)
  }

  @Test
  fun titleAtMaximumLengthWithTrailingSpace_isTitleTooLong() {
    val result =
      validate(
        title = "a".repeat(MAX_TITLE_LENGTH) + " ",
        totalMinutes = VALID_MINUTES,
        ingredients = VALID_INGREDIENTS,
      )

    assertEquals(RecipeValidationResult.TITLE_TOO_LONG, result)
  }

  @Test
  fun limitValues_areValid() {
    val longestTitle = validate("a".repeat(MAX_TITLE_LENGTH), VALID_MINUTES, VALID_INGREDIENTS)
    val shortestTime = validate(VALID_TITLE, MIN_MINUTES, VALID_INGREDIENTS)
    val longestTime = validate(VALID_TITLE, MAX_MINUTES, VALID_INGREDIENTS)

    assertEquals(
      List(3) { RecipeValidationResult.VALID },
      listOf(longestTitle, shortestTime, longestTime),
    )
  }

  @Test
  fun title_blank_isBlankTitle() {
    assertEquals(RecipeValidationResult.BLANK_TITLE, validate.title(" "))
  }

  @Test
  fun title_of81Characters_isTitleTooLong() {
    assertEquals(
      RecipeValidationResult.TITLE_TOO_LONG,
      validate.title("a".repeat(MAX_TITLE_LENGTH + 1)),
    )
  }

  @Test
  fun minutes_null_isMinutesOutOfRange() {
    assertEquals(RecipeValidationResult.MINUTES_OUT_OF_RANGE, validate.minutes(null))
  }

  @Test
  fun ingredients_onlyBlank_isNoIngredients() {
    assertEquals(RecipeValidationResult.NO_INGREDIENTS, validate.ingredients(listOf("", " ")))
  }

  @Test
  fun fieldChecks_validValues_areValid() {
    val results =
      listOf(
        validate.title("a".repeat(MAX_TITLE_LENGTH)),
        validate.minutes(MIN_MINUTES),
        validate.minutes(MAX_MINUTES),
        validate.ingredients(VALID_INGREDIENTS),
      )

    assertEquals(List(4) { RecipeValidationResult.VALID }, results)
  }
}

private const val VALID_TITLE = "Pasta"
private const val VALID_MINUTES = 35
private val VALID_INGREDIENTS = listOf("Spaghetti")
