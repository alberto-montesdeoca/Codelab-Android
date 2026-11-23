package com.example.cookbook.ui.detail

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.example.cookbook.domain.model.sampleRecipeDetail
import com.example.cookbook.ui.theme.CookbookTheme

@PreviewTest
@Preview(widthDp = 400, heightDp = 800, showBackground = true)
@Composable
fun RecipeDetailContentScreenshot() {
  RecipeDetailSample(RecipeDetailUiState.Success(sampleRecipeDetail()))
}

@PreviewTest
@Preview(widthDp = 400, heightDp = 800, fontScale = 1.5f, showBackground = true)
@Composable
fun RecipeDetailContentLargeFontScreenshot() {
  RecipeDetailSample(RecipeDetailUiState.Success(sampleRecipeDetail()))
}

@PreviewTest
@Preview(widthDp = 400, heightDp = 800, showBackground = true)
@Composable
fun RecipeDetailNotFoundScreenshot() {
  RecipeDetailSample(RecipeDetailUiState.Error(RecipeDetailError.NOT_FOUND))
}

@PreviewTest
@Preview(widthDp = 400, heightDp = 800, showBackground = true)
@Composable
fun RecipeDetailPlaceholderScreenshot() {
  CookbookTheme { RecipeDetailPlaceholder() }
}

@Composable
private fun RecipeDetailSample(state: RecipeDetailUiState) {
  CookbookTheme { RecipeDetailScreen(state = state, onBack = {}) }
}
