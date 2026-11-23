package com.example.cookbook.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cookbook.domain.model.CookbookStats
import com.example.cookbook.domain.model.DataError
import com.example.cookbook.domain.model.DataResult
import com.example.cookbook.domain.model.Recipe
import com.example.cookbook.domain.model.RecipeStorageException
import com.example.cookbook.domain.repository.RecipeRepository
import com.example.cookbook.domain.repository.SettingsRepository
import com.example.cookbook.domain.usecase.GetCookbookStatsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class MainScreenViewModel
@Inject
constructor(
  private val recipeRepository: RecipeRepository,
  private val settingsRepository: SettingsRepository,
  getCookbookStats: GetCookbookStatsUseCase,
) : ViewModel() {
  private val refreshStatus = MutableStateFlow<RefreshStatus>(RefreshStatus.Running)

  val uiState: StateFlow<MainScreenUiState> =
    combine(
        recipeRepository.recipes,
        settingsRepository.favouritesOnly,
        getCookbookStats(),
        refreshStatus,
      ) { stored, favouritesOnly, stats, status ->
        deriveState(stored, favouritesOnly, stats, status)
      }
      .catch {
        if (it !is RecipeStorageException) throw it
        emit(MainScreenUiState.Error(RecipesError.STORAGE))
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MainScreenUiState.Loading)

  init {
    launchRefresh()
  }

  /** Refreshes the recipes. Does nothing while a refresh is already running. */
  fun onRefresh() {
    if (refreshStatus.value == RefreshStatus.Running) return
    launchRefresh()
  }

  /** Flips the favourite flag of [recipe]. The list and the stats update when Room re-emits. */
  fun onToggleFavourite(recipe: Recipe) {
    viewModelScope.launch {
      try {
        recipeRepository.setFavourite(recipe.id, !recipe.isFavourite)
      } catch (exception: RecipeStorageException) {
        // Silent by design: a failed favourite write leaves the list as stored, and the refresh
        // status belongs to launchRefresh alone.
      }
    }
  }

  /** Stores the filter. If the write fails, the stored choice stands and the switch snaps back. */
  fun onFavouritesOnlyChange(favouritesOnly: Boolean) {
    viewModelScope.launch {
      try {
        settingsRepository.setFavouritesOnly(favouritesOnly)
      } catch (exception: IOException) {
        // Nothing to show: the setting flow still holds the stored choice.
      }
    }
  }

  /**
   * Called from [init] directly, because [onRefresh] refuses to run while the status is Running.
   */
  private fun launchRefresh() {
    refreshStatus.value = RefreshStatus.Running
    viewModelScope.launch {
      refreshStatus.value =
        try {
          when (val result = recipeRepository.refresh()) {
            is DataResult.Success -> RefreshStatus.Idle
            is DataResult.Failure -> RefreshStatus.Failed(result.error.toRecipesError())
          }
        } catch (exception: RecipeStorageException) {
          RefreshStatus.Failed(RecipesError.STORAGE)
        }
    }
  }

  private fun deriveState(
    stored: List<Recipe>,
    favouritesOnly: Boolean,
    stats: CookbookStats,
    status: RefreshStatus,
  ): MainScreenUiState =
    if (stored.isEmpty()) {
      when (status) {
        RefreshStatus.Running -> MainScreenUiState.Loading
        is RefreshStatus.Failed -> MainScreenUiState.Error(status.error)
        RefreshStatus.Idle ->
          MainScreenUiState.Success(
            recipes = emptyList(),
            stats = stats,
            favouritesOnly = favouritesOnly,
            isRefreshing = false,
          )
      }
    } else {
      MainScreenUiState.Success(
        recipes = if (favouritesOnly) stored.filter { it.isFavourite } else stored,
        stats = stats,
        favouritesOnly = favouritesOnly,
        isRefreshing = status == RefreshStatus.Running,
      )
    }

  private fun DataError.toRecipesError(): RecipesError =
    when (this) {
      DataError.OFFLINE -> RecipesError.OFFLINE
      DataError.SERVER_ERROR -> RecipesError.SERVER_ERROR
      DataError.BAD_DATA -> RecipesError.BAD_DATA
    }
}

private sealed interface RefreshStatus {
  data object Running : RefreshStatus

  data object Idle : RefreshStatus

  data class Failed(val error: RecipesError) : RefreshStatus
}
