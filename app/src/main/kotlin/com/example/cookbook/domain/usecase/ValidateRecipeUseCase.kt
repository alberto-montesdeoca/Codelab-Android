package com.example.cookbook.domain.usecase

import com.example.cookbook.domain.model.RecipeValidationResult
import javax.inject.Inject

/**
 * Checks the fields of a new recipe and returns the first rule that fails, in this order: title is
 * not blank, title length, minutes, ingredients. The title length is read as typed, without
 * trimming.
 */
class ValidateRecipeUseCase @Inject constructor() {
  operator fun invoke(
    title: String,
    totalMinutes: Int,
    ingredients: List<String>,
  ): RecipeValidationResult =
    when {
      title.isBlank() -> RecipeValidationResult.BLANK_TITLE
      title.length > MAX_TITLE_LENGTH -> RecipeValidationResult.TITLE_TOO_LONG
      totalMinutes !in MIN_MINUTES..MAX_MINUTES -> RecipeValidationResult.MINUTES_OUT_OF_RANGE
      ingredients.none { it.isNotBlank() } -> RecipeValidationResult.NO_INGREDIENTS
      else -> RecipeValidationResult.VALID
    }

  companion object {
    const val MAX_TITLE_LENGTH = 80
    const val MIN_MINUTES = 1
    const val MAX_MINUTES = 600
  }
}
