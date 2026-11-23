package com.example.cookbook.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.example.cookbook.domain.model.CookbookStats
import com.example.cookbook.domain.model.sampleRecipe
import com.example.cookbook.ui.theme.CookbookTheme

/** One preview per major form factor, as the adaptive guidance asks. */
@Preview(name = "Phone", device = Devices.PHONE, showBackground = true)
@Preview(name = "Foldable", device = Devices.FOLDABLE, showBackground = true)
@Preview(name = "Tablet", device = Devices.TABLET, showBackground = true)
@Preview(name = "Desktop", device = Devices.DESKTOP, showBackground = true)
annotation class FormFactorPreviews

/** The nine window sizes: compact, medium and expanded widths against three heights. */
@Preview(widthDp = 400, heightDp = 400, showBackground = true)
@Preview(widthDp = 400, heightDp = 500, showBackground = true)
@Preview(widthDp = 400, heightDp = 1000, showBackground = true)
@Preview(widthDp = 610, heightDp = 400, showBackground = true)
@Preview(widthDp = 610, heightDp = 500, showBackground = true)
@Preview(widthDp = 610, heightDp = 1000, showBackground = true)
@Preview(widthDp = 900, heightDp = 400, showBackground = true)
@Preview(widthDp = 900, heightDp = 500, showBackground = true)
@Preview(widthDp = 900, heightDp = 1000, showBackground = true)
annotation class NineWindowSizes

@PreviewTest
@NineWindowSizes
@Composable
fun RecipeListContentWindowSizesScreenshot() {
  RecipeListSample(contentState())
}

@PreviewTest
@FormFactorPreviews
@Composable
fun RecipeListContentFormFactorsScreenshot() {
  RecipeListSample(contentState())
}

@PreviewTest
@Preview(widthDp = 400, heightDp = 500, fontScale = 1.5f, showBackground = true)
@Composable
fun RecipeListContentLargeFontScreenshot() {
  RecipeListSample(contentState())
}

@PreviewTest
@Preview(widthDp = 400, heightDp = 500, showBackground = true)
@Composable
fun RecipeListLoadingScreenshot() {
  RecipeListSample(MainScreenUiState.Loading)
}

@PreviewTest
@Preview(widthDp = 400, heightDp = 500, showBackground = true)
@Composable
fun RecipeListEmptyScreenshot() {
  RecipeListSample(
    MainScreenUiState.Success(
      recipes = emptyList(),
      stats = CookbookStats(totalRecipes = 0, favouriteCount = 0, averageMinutes = 0.0),
      favouritesOnly = false,
      isRefreshing = false,
    )
  )
}

@PreviewTest
@Preview(widthDp = 400, heightDp = 500, showBackground = true)
@Composable
fun RecipeListErrorScreenshot() {
  RecipeListSample(MainScreenUiState.Error(RecipesError.OFFLINE))
}

@Composable
private fun RecipeListSample(state: MainScreenUiState) {
  CookbookTheme {
    RecipeListScreen(
      state = state,
      onRefresh = {},
      onToggleFavourite = {},
      onFavouritesOnlyChange = {},
      onRecipeClick = {},
      onNewRecipeClick = {},
    )
  }
}

private fun contentState(): MainScreenUiState.Success =
  MainScreenUiState.Success(
    recipes =
      listOf(
        sampleRecipe(id = 1, title = "Pasta", isFavourite = true),
        sampleRecipe(id = 2, title = "Soup"),
      ),
    stats = CookbookStats(totalRecipes = 2, favouriteCount = 1, averageMinutes = 35.0),
    favouritesOnly = false,
    isRefreshing = false,
  )
