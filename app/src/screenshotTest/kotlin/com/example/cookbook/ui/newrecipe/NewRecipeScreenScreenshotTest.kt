package com.example.cookbook.ui.newrecipe

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.example.cookbook.ui.theme.CookbookTheme

@PreviewTest
@Preview(widthDp = 400, heightDp = 800, showBackground = true)
@Composable
fun NewRecipeEmptyScreenshot() {
  NewRecipeScreenshotSample(NewRecipeUiState.Editing(NewRecipeSamples.empty()))
}

@PreviewTest
@Preview(widthDp = 400, heightDp = 800, showBackground = true)
@Composable
fun NewRecipeErrorsScreenshot() {
  NewRecipeScreenshotSample(NewRecipeUiState.Editing(NewRecipeSamples.withErrors()))
}

@Composable
private fun NewRecipeScreenshotSample(state: NewRecipeUiState) {
  CookbookTheme {
    NewRecipeScreen(state = state, onSave = {}, onClose = {})
  }
}
