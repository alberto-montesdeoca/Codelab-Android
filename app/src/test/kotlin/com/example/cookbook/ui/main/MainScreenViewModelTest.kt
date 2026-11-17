package com.example.cookbook.ui.main

import com.example.cookbook.domain.model.sampleRecipe
import com.example.cookbook.domain.repository.FakeRecipeRepository
import junit.framework.TestCase.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test

class MainScreenViewModelTest {
  @Test
  fun uiState_initiallyLoading() = runTest {
    val viewModel = MainScreenViewModel(FakeRecipeRepository(listOf(sampleRecipe(id = 1, title = "Sample"))))
    assertEquals(MainScreenUiState.Loading, viewModel.uiState.first())
  }
}
