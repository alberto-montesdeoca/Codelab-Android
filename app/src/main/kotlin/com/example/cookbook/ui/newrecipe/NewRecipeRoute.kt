package com.example.cookbook.ui.newrecipe

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * Connects [NewRecipeViewModel] to the stateless [NewRecipeScreen]. [onClose] runs when the user
 * closes the form, and [onSaved] once the recipe is stored.
 */
@Composable
fun NewRecipeRoute(
  onClose: () -> Unit,
  onSaved: () -> Unit,
  modifier: Modifier = Modifier,
  viewModel: NewRecipeViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val currentOnSaved by rememberUpdatedState(onSaved)
  val isSaved = uiState is NewRecipeUiState.Saved
  LaunchedEffect(isSaved) { if (isSaved) currentOnSaved() }

  NewRecipeScreen(
    state = uiState,
    onSave = viewModel::onSave,
    onClose = onClose,
    modifier = modifier,
  )
}
