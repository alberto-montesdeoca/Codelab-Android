package com.example.cookbook.ui.detail

import com.example.cookbook.domain.model.RecipeDetail

sealed interface RecipeDetailUiState {
  data object Loading : RecipeDetailUiState

  data class Success(val detail: RecipeDetail) : RecipeDetailUiState

  data class Error(val error: RecipeDetailError) : RecipeDetailUiState
}

/** Why a recipe cannot be shown. The screen decides the copy for each reason. */
enum class RecipeDetailError {
  /** No stored recipe has the id, for example because it was deleted. */
  NOT_FOUND,

  /** The recipe could not be read from the device. */
  STORAGE,
}
