package com.example.cookbook.domain.usecase

import com.example.cookbook.domain.model.RecipeValidationResult
import javax.inject.Inject

/**
 * Checks the fields of a new recipe. [invoke] returns the first rule that fails, in this order:
 * title is not blank, title length, minutes, ingredients. [title], [minutes] and [ingredients]
 * check one field each, so a form can show each field's outcome on its own. The title length is
 * read as typed, without trimming.
 */
class ValidateRecipeUseCase @Inject constructor() {
  operator fun invoke(
    title: String,
    totalMinutes: Int,
    ingredients: List<String>,
  ): RecipeValidationResult =
    listOf(title(title), minutes(totalMinutes), ingredients(ingredients)).firstOrNull {
      it != RecipeValidationResult.VALID
    } ?: RecipeValidationResult.VALID

  /** [RecipeValidationResult.BLANK_TITLE], [RecipeValidationResult.TITLE_TOO_LONG] or valid. */
  fun title(title: String): RecipeValidationResult =
    when {
      title.isBlank() -> RecipeValidationResult.BLANK_TITLE
      title.length > MAX_TITLE_LENGTH -> RecipeValidationResult.TITLE_TOO_LONG
      else -> RecipeValidationResult.VALID
    }

  /**
   * [RecipeValidationResult.MINUTES_OUT_OF_RANGE] or valid. `null` means the text is not a whole
   * number, which is out of range.
   */
  fun minutes(totalMinutes: Int?): RecipeValidationResult =
    if (totalMinutes != null && totalMinutes in MIN_MINUTES..MAX_MINUTES) {
      RecipeValidationResult.VALID
    } else {
      RecipeValidationResult.MINUTES_OUT_OF_RANGE
    }

  /** [RecipeValidationResult.NO_INGREDIENTS] or valid. */
  fun ingredients(ingredients: List<String>): RecipeValidationResult =
    if (ingredients.any { it.isNotBlank() }) {
      RecipeValidationResult.VALID
    } else {
      RecipeValidationResult.NO_INGREDIENTS
    }

  companion object {
    const val MAX_TITLE_LENGTH = 80
    const val MIN_MINUTES = 1
    const val MAX_MINUTES = 600
  }
}
