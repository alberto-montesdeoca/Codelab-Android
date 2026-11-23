package com.example.cookbook.ui.main

import com.example.cookbook.domain.model.CookbookStats
import com.example.cookbook.domain.model.Recipe

sealed interface MainScreenUiState {
  data object Loading : MainScreenUiState

  /** [recipes] is already filtered. [stats] always covers the whole cookbook. */
  data class Success(
    val recipes: List<Recipe>,
    val stats: CookbookStats,
    val favouritesOnly: Boolean,
    val isRefreshing: Boolean,
  ) : MainScreenUiState

  data class Error(val error: RecipesError) : MainScreenUiState
}

/** Why the recipe list could not be loaded. The screen decides the copy for each reason. */
enum class RecipesError {
  OFFLINE,
  SERVER_ERROR,
  BAD_DATA,
  STORAGE,
}
