package com.example.cookbook.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cookbook.domain.model.RecipeId
import com.example.cookbook.domain.model.RecipeStorageException
import com.example.cookbook.domain.repository.RecipeRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Follows one stored recipe, so a refresh or a deletion shows up while the detail is open.
 *
 * [recipeId] is the raw [RecipeId.value]: Dagger cannot inject a value-class parameter, because
 * Kotlin hides the constructor and mangles the factory method that take one.
 */
@HiltViewModel(assistedFactory = RecipeDetailViewModel.Factory::class)
class RecipeDetailViewModel
@AssistedInject
constructor(
  @Assisted recipeId: Long,
  repository: RecipeRepository,
) : ViewModel() {
  val uiState: StateFlow<RecipeDetailUiState> =
    repository
      .recipeDetail(RecipeId(recipeId))
      .map<_, RecipeDetailUiState> { detail ->
        if (detail == null) {
          RecipeDetailUiState.Error(RecipeDetailError.NOT_FOUND)
        } else {
          RecipeDetailUiState.Success(detail)
        }
      }
      .catch {
        if (it !is RecipeStorageException) throw it
        emit(RecipeDetailUiState.Error(RecipeDetailError.STORAGE))
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecipeDetailUiState.Loading)

  @AssistedFactory
  interface Factory {
    fun create(recipeId: Long): RecipeDetailViewModel
  }
}
