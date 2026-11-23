package com.example.cookbook.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cookbook.domain.model.RecipeId

/** Connects [MainScreenViewModel] to the stateless [RecipeListScreen]. */
@Composable
fun RecipeListRoute(
  onRecipeClick: (RecipeId) -> Unit,
  onNewRecipeClick: () -> Unit,
  modifier: Modifier = Modifier,
  viewModel: MainScreenViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  RecipeListScreen(
    state = uiState,
    onRefresh = viewModel::onRefresh,
    onToggleFavourite = viewModel::onToggleFavourite,
    onFavouritesOnlyChange = viewModel::onFavouritesOnlyChange,
    onRecipeClick = onRecipeClick,
    onNewRecipeClick = onNewRecipeClick,
    modifier = modifier,
  )
}
