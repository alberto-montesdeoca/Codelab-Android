package com.example.cookbook.ui.main

import com.example.cookbook.domain.model.Recipe
import com.example.cookbook.domain.model.sampleRecipe
import com.example.cookbook.domain.repository.RecipeRepository
import junit.framework.TestCase.assertEquals
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test

class MainScreenViewModelTest {
  @Test
  fun uiState_initiallyLoading() = runTest {
    val viewModel = MainScreenViewModel(FakeRecipeRepository())
    assertEquals(MainScreenUiState.Loading, viewModel.uiState.first())
  }
}

private class FakeRecipeRepository : RecipeRepository {
  override val recipes: Flow<List<Recipe>> = flowOf(listOf(sampleRecipe(id = 1, title = "Sample")))
}
