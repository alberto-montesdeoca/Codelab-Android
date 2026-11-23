package com.example.cookbook.ui.main

import com.example.cookbook.domain.model.CookbookStats
import com.example.cookbook.domain.model.DataError
import com.example.cookbook.domain.model.DataResult
import com.example.cookbook.domain.model.RecipeStorageException
import com.example.cookbook.domain.model.sampleRecipe
import com.example.cookbook.domain.repository.FakeRecipeRepository
import com.example.cookbook.domain.repository.FakeSettingsRepository
import com.example.cookbook.domain.usecase.GetCookbookStatsUseCase
import com.example.cookbook.ui.MainDispatcherRule
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MainScreenViewModelTest {
  @get:Rule val mainDispatcherRule = MainDispatcherRule()

  private val pasta = sampleRecipe(id = 1, title = "Pasta", isFavourite = true)
  private val soup = sampleRecipe(id = 2, title = "Soup")

  @Test
  fun storedRecipes_afterLoading_showSuccess() = runTest {
    val viewModel = newViewModel(FakeRecipeRepository(listOf(pasta, soup)))
    collectInBackground(viewModel)

    assertEquals(
      MainScreenUiState.Success(
        recipes = listOf(pasta, soup),
        stats = CookbookStats(totalRecipes = 2, favouriteCount = 1, averageMinutes = 35.0),
        favouritesOnly = false,
        isRefreshing = false,
      ),
      viewModel.uiState.value,
    )
  }

  @Test
  fun emptyStore_whenFirstRefreshFails_showsError() = runTest {
    val repository =
      FakeRecipeRepository().apply { refreshResult = DataResult.Failure(DataError.OFFLINE) }
    val viewModel = newViewModel(repository)
    collectInBackground(viewModel)

    assertEquals(MainScreenUiState.Error(RecipesError.OFFLINE), viewModel.uiState.value)
  }

  @Test
  fun favouritesOnly_narrowsTheListButNotTheStats() = runTest {
    val viewModel = newViewModel(FakeRecipeRepository(listOf(pasta, soup)))
    collectInBackground(viewModel)

    viewModel.onFavouritesOnlyChange(true)

    assertEquals(
      MainScreenUiState.Success(
        recipes = listOf(pasta),
        stats = CookbookStats(totalRecipes = 2, favouriteCount = 1, averageMinutes = 35.0),
        favouritesOnly = true,
        isRefreshing = false,
      ),
      viewModel.uiState.value,
    )
  }

  @Test
  fun uiState_beforeCollection_isLoading() = runTest {
    val viewModel = newViewModel(FakeRecipeRepository(listOf(pasta)))

    assertEquals(MainScreenUiState.Loading, viewModel.uiState.value)
  }

  @Test
  fun emptyStore_whenFirstRefreshWritesRecipes_showsLoadingThenSuccess() = runTest {
    val gate = CompletableDeferred<Unit>()
    val repository =
      FakeRecipeRepository().apply {
        refreshGate = gate
        recipesAfterRefresh = listOf(pasta)
      }
    val viewModel = newViewModel(repository)
    collectInBackground(viewModel)
    assertEquals(MainScreenUiState.Loading, viewModel.uiState.value)

    gate.complete(Unit)

    assertEquals(
      MainScreenUiState.Success(
        recipes = listOf(pasta),
        stats = CookbookStats(totalRecipes = 1, favouriteCount = 1, averageMinutes = 35.0),
        favouritesOnly = false,
        isRefreshing = false,
      ),
      viewModel.uiState.value,
    )
  }

  @Test
  fun emptyServer_showsEmptySuccess() = runTest {
    val viewModel = newViewModel(FakeRecipeRepository())
    collectInBackground(viewModel)

    assertEquals(
      MainScreenUiState.Success(
        recipes = emptyList(),
        stats = CookbookStats(totalRecipes = 0, favouriteCount = 0, averageMinutes = 0.0),
        favouritesOnly = false,
        isRefreshing = false,
      ),
      viewModel.uiState.value,
    )
  }

  @Test
  fun storedRecipes_whenRefreshFails_staySuccess() = runTest {
    val repository =
      FakeRecipeRepository(listOf(pasta)).apply {
        refreshResult = DataResult.Failure(DataError.SERVER_ERROR)
      }
    val viewModel = newViewModel(repository)
    collectInBackground(viewModel)

    assertEquals(
      MainScreenUiState.Success(
        recipes = listOf(pasta),
        stats = CookbookStats(totalRecipes = 1, favouriteCount = 1, averageMinutes = 35.0),
        favouritesOnly = false,
        isRefreshing = false,
      ),
      viewModel.uiState.value,
    )
  }

  @Test
  fun storedRecipes_whileRefreshRuns_areRefreshing() = runTest {
    val repository =
      FakeRecipeRepository(listOf(pasta)).apply { refreshGate = CompletableDeferred() }
    val viewModel = newViewModel(repository)
    collectInBackground(viewModel)

    assertEquals(
      MainScreenUiState.Success(
        recipes = listOf(pasta),
        stats = CookbookStats(totalRecipes = 1, favouriteCount = 1, averageMinutes = 35.0),
        favouritesOnly = false,
        isRefreshing = true,
      ),
      viewModel.uiState.value,
    )
  }

  @Test
  fun refresh_afterError_retries() = runTest {
    val repository =
      FakeRecipeRepository().apply { refreshResult = DataResult.Failure(DataError.OFFLINE) }
    val viewModel = newViewModel(repository)
    collectInBackground(viewModel)
    assertEquals(MainScreenUiState.Error(RecipesError.OFFLINE), viewModel.uiState.value)

    repository.refreshResult = DataResult.Success(Unit)
    repository.recipesAfterRefresh = listOf(pasta)
    viewModel.onRefresh()

    assertEquals(
      MainScreenUiState.Success(
        recipes = listOf(pasta),
        stats = CookbookStats(totalRecipes = 1, favouriteCount = 1, averageMinutes = 35.0),
        favouritesOnly = false,
        isRefreshing = false,
      ),
      viewModel.uiState.value,
    )
  }

  @Test
  fun toggleFavourite_whileFiltered_removesTheRecipe() = runTest {
    val viewModel =
      newViewModel(
        FakeRecipeRepository(listOf(pasta, soup)),
        FakeSettingsRepository(initialFavouritesOnly = true),
      )
    collectInBackground(viewModel)

    viewModel.onToggleFavourite(pasta)

    assertEquals(
      MainScreenUiState.Success(
        recipes = emptyList(),
        stats = CookbookStats(totalRecipes = 2, favouriteCount = 0, averageMinutes = 35.0),
        favouritesOnly = true,
        isRefreshing = false,
      ),
      viewModel.uiState.value,
    )
  }

  @Test
  fun filterChange_whenWriteFails_keepsTheState() = runTest {
    val settings = FakeSettingsRepository().apply { writeFailure = IOException("disk full") }
    val viewModel = newViewModel(FakeRecipeRepository(listOf(pasta, soup)), settings)
    collectInBackground(viewModel)

    viewModel.onFavouritesOnlyChange(true)

    assertEquals(listOf(true), settings.attemptedWrites)
    assertEquals(
      MainScreenUiState.Success(
        recipes = listOf(pasta, soup),
        stats = CookbookStats(totalRecipes = 2, favouriteCount = 1, averageMinutes = 35.0),
        favouritesOnly = false,
        isRefreshing = false,
      ),
      viewModel.uiState.value,
    )
  }

  @Test
  fun recipesReadFails_showsStorageError() = runTest {
    val repository =
      FakeRecipeRepository().apply {
        recipesFailure = RecipeStorageException(IOException("boom"))
      }
    val viewModel = newViewModel(repository)
    collectInBackground(viewModel)

    assertEquals(MainScreenUiState.Error(RecipesError.STORAGE), viewModel.uiState.value)
  }

  @Test
  fun emptyStore_whenRefreshThrows_showsStorageError() = runTest {
    val repository =
      FakeRecipeRepository().apply {
        refreshFailure = RecipeStorageException(IOException("boom"))
      }
    val viewModel = newViewModel(repository)
    collectInBackground(viewModel)

    assertEquals(MainScreenUiState.Error(RecipesError.STORAGE), viewModel.uiState.value)
  }

  @Test
  fun toggleFavourite_whenWriteFails_keepsTheRecipes() = runTest {
    val repository =
      FakeRecipeRepository(listOf(pasta, soup)).apply {
        setFavouriteFailure = RecipeStorageException(IOException("disk full"))
      }
    val viewModel = newViewModel(repository)
    collectInBackground(viewModel)

    viewModel.onToggleFavourite(soup)

    assertEquals(
      MainScreenUiState.Success(
        recipes = listOf(pasta, soup),
        stats = CookbookStats(totalRecipes = 2, favouriteCount = 1, averageMinutes = 35.0),
        favouritesOnly = false,
        isRefreshing = false,
      ),
      viewModel.uiState.value,
    )
  }

  @Test
  fun onRefresh_whileRunning_doesNotStartAnotherRefresh() = runTest {
    val repository =
      FakeRecipeRepository(listOf(pasta)).apply { refreshGate = CompletableDeferred() }
    val viewModel = newViewModel(repository)
    collectInBackground(viewModel)

    viewModel.onRefresh()

    assertEquals(1, repository.refreshCalls)
  }

  private fun newViewModel(
    recipes: FakeRecipeRepository,
    settings: FakeSettingsRepository = FakeSettingsRepository(),
  ) = MainScreenViewModel(recipes, settings, GetCookbookStatsUseCase(recipes))

  /** Starts the `WhileSubscribed` sharing, which only runs while something collects. */
  @OptIn(ExperimentalCoroutinesApi::class)
  private fun TestScope.collectInBackground(viewModel: MainScreenViewModel) {
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
  }
}
