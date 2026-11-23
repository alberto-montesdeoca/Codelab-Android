package com.example.cookbook.ui.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cookbook.domain.model.RecipeId

/**
 * Connects [RecipeDetailViewModel] for [recipeId] to the stateless [RecipeDetailScreen]. A null
 * [onBack] hides the back arrow, for when the detail sits beside the list.
 */
@Composable
fun RecipeDetailRoute(
  recipeId: RecipeId,
  onBack: (() -> Unit)?,
  modifier: Modifier = Modifier,
  viewModel: RecipeDetailViewModel =
    hiltViewModel<RecipeDetailViewModel, RecipeDetailViewModel.Factory>(
      creationCallback = { factory -> factory.create(recipeId.value) }
    ),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  RecipeDetailScreen(state = uiState, onBack = onBack, modifier = modifier)
}
