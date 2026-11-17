package com.example.cookbook.ui.main

import com.example.cookbook.domain.model.sampleRecipe
import com.example.cookbook.domain.repository.FakeRecipeRepository
import com.example.cookbook.ui.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MainScreenViewModelTest {
  @get:Rule val mainDispatcherRule = MainDispatcherRule()

  private val sample = sampleRecipe(id = 1, title = "Sample")

  @Test
  fun uiState_initiallyLoading() = runTest {
    val viewModel = MainScreenViewModel(FakeRecipeRepository(listOf(sample)))

    assertEquals(MainScreenUiState.Loading, viewModel.uiState.value)
  }

  @Test
  fun uiState_whenRepositorySucceeds_emitsStoredRecipes() = runTest {
    val viewModel = MainScreenViewModel(FakeRecipeRepository(listOf(sample)))
    collectInBackground(viewModel)

    assertEquals(MainScreenUiState.Success(listOf(sample)), viewModel.uiState.value)
  }

  @Test
  fun uiState_whenRepositoryFails_emitsError() = runTest {
    val repository = FakeRecipeRepository().apply { recipesFailure = IllegalStateException("boom") }
    val viewModel = MainScreenViewModel(repository)
    collectInBackground(viewModel)

    assertTrue(viewModel.uiState.value is MainScreenUiState.Error)
  }

  /** Starts the `WhileSubscribed` sharing, which only runs while something collects. */
  @OptIn(ExperimentalCoroutinesApi::class)
  private fun TestScope.collectInBackground(viewModel: MainScreenViewModel) {
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
  }
}
