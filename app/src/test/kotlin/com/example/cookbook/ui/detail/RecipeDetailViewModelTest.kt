package com.example.cookbook.ui.detail

import com.example.cookbook.domain.model.RecipeDetail
import com.example.cookbook.domain.model.RecipeStorageException
import com.example.cookbook.domain.model.sampleRecipe
import com.example.cookbook.domain.repository.FakeRecipeRepository
import com.example.cookbook.ui.MainDispatcherRule
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class RecipeDetailViewModelTest {
  @get:Rule val mainDispatcherRule = MainDispatcherRule()

  private val pasta = sampleRecipe(id = 1, title = "Pasta")

  @Test
  fun storedRecipe_isSuccess() = runTest {
    val repository = FakeRecipeRepository(listOf(pasta))
    repository.setDetailLines(pasta.id, listOf("spaghetti"), listOf("Boil the water"))
    val viewModel = RecipeDetailViewModel(pasta.id.value, repository)
    collectInBackground(viewModel)

    assertEquals(
      RecipeDetailUiState.Success(
        RecipeDetail(
          recipe = pasta,
          ingredients = listOf("spaghetti"),
          steps = listOf("Boil the water"),
        )
      ),
      viewModel.uiState.value,
    )
  }

  @Test
  fun unknownRecipe_isNotFound() = runTest {
    val viewModel = RecipeDetailViewModel(999L, FakeRecipeRepository(listOf(pasta)))
    collectInBackground(viewModel)

    assertEquals(RecipeDetailUiState.Error(RecipeDetailError.NOT_FOUND), viewModel.uiState.value)
  }

  @Test
  fun recipeDeletedWhileOpen_becomesNotFound() = runTest {
    val repository = FakeRecipeRepository(listOf(pasta))
    val viewModel = RecipeDetailViewModel(pasta.id.value, repository)
    collectInBackground(viewModel)
    check(viewModel.uiState.value is RecipeDetailUiState.Success)

    repository.setRecipes(emptyList())

    assertEquals(RecipeDetailUiState.Error(RecipeDetailError.NOT_FOUND), viewModel.uiState.value)
  }

  @Test
  fun storageFailure_isStorageError() = runTest {
    val repository =
      FakeRecipeRepository(listOf(pasta)).apply {
        recipeDetailFailure = RecipeStorageException(IOException("corrupt"))
      }
    val viewModel = RecipeDetailViewModel(pasta.id.value, repository)
    collectInBackground(viewModel)

    assertEquals(RecipeDetailUiState.Error(RecipeDetailError.STORAGE), viewModel.uiState.value)
  }

  /** Starts the `WhileSubscribed` sharing, which only runs while something collects. */
  @OptIn(ExperimentalCoroutinesApi::class)
  private fun TestScope.collectInBackground(viewModel: RecipeDetailViewModel) {
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
  }
}
