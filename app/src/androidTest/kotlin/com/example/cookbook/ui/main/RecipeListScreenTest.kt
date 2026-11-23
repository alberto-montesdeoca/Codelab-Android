package com.example.cookbook.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.example.cookbook.domain.model.CookbookStats
import com.example.cookbook.domain.model.Recipe
import com.example.cookbook.domain.model.RecipeId
import com.example.cookbook.domain.model.sampleRecipe
import com.example.cookbook.ui.theme.CookbookTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** UI tests for the stateless [RecipeListScreen], with sample data and no ViewModel. */
class RecipeListScreenTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun loading_showsProgressIndicator() {
    setScreen(state = MainScreenUiState.Loading)

    composeTestRule.onNodeWithContentDescription("Loading recipes").assertIsDisplayed()
  }

  @Test
  fun loading_hidesHeader() {
    setScreen(state = MainScreenUiState.Loading)

    composeTestRule.onAllNodesWithText("Favourites only").assertCountEquals(0)
    composeTestRule.onAllNodesWithText("min average", substring = true).assertCountEquals(0)
  }

  @Test
  fun success_showsRecipeTitles() {
    setScreen(state = contentState())

    composeTestRule.onNodeWithText("Pasta").assertIsDisplayed()
    composeTestRule.onNodeWithText("Soup").assertIsDisplayed()
  }

  @Test
  fun success_showsStatistics() {
    setScreen(state = contentState())

    composeTestRule.onNodeWithText("2 recipes").assertIsDisplayed()
    composeTestRule.onNodeWithText("1 favourite").assertIsDisplayed()
    composeTestRule.onNodeWithText("35 min average").assertIsDisplayed()
  }

  @Test
  fun emptyCookbook_showsEmptyCopy() {
    setScreen(
      state =
        successState(
          recipes = emptyList(),
          stats = CookbookStats(totalRecipes = 0, favouriteCount = 0, averageMinutes = 0.0),
        )
    )

    composeTestRule.onNodeWithText("No recipes yet.").assertIsDisplayed()
  }

  @Test
  fun emptyCookbook_showsNoAverageAndHidesSwitch() {
    setScreen(
      state =
        successState(
          recipes = emptyList(),
          stats = CookbookStats(totalRecipes = 0, favouriteCount = 0, averageMinutes = 0.0),
        )
    )

    composeTestRule.onNodeWithText("No average yet").assertIsDisplayed()
    composeTestRule.onAllNodesWithText("Favourites only").assertCountEquals(0)
  }

  @Test
  fun favouritesEmpty_showsFilterHint() {
    setScreen(
      state =
        successState(
          recipes = emptyList(),
          stats = CookbookStats(totalRecipes = 2, favouriteCount = 0, averageMinutes = 35.0),
          favouritesOnly = true,
        )
    )

    composeTestRule
      .onNodeWithText("No favourites yet. Turn off the favourites filter to see every recipe.")
      .assertIsDisplayed()
  }

  @Test
  fun error_showsOfflineCopy() {
    setScreen(state = MainScreenUiState.Error(RecipesError.OFFLINE))

    composeTestRule
      .onNodeWithText("You are offline. Check your connection and try again.")
      .assertIsDisplayed()
  }

  @Test
  fun error_retryCallsOnRefresh() {
    var refreshCount = 0
    setScreen(
      state = MainScreenUiState.Error(RecipesError.OFFLINE),
      onRefresh = { refreshCount++ },
    )

    composeTestRule.onNodeWithText("Retry").performClick()

    assertEquals(1, refreshCount)
  }

  @Test
  fun serverError_showsServerCopy() {
    setScreen(state = MainScreenUiState.Error(RecipesError.SERVER_ERROR))

    composeTestRule
      .onNodeWithText("The server could not load recipes. Try again later.")
      .assertIsDisplayed()
  }

  @Test
  fun badData_showsBadDataCopy() {
    setScreen(state = MainScreenUiState.Error(RecipesError.BAD_DATA))

    composeTestRule
      .onNodeWithText("The server sent recipes this app cannot read. Try again later.")
      .assertIsDisplayed()
  }

  @Test
  fun storageError_showsStorageCopy() {
    setScreen(state = MainScreenUiState.Error(RecipesError.STORAGE))

    composeTestRule
      .onNodeWithText("Recipes could not be read from this device. Try again later.")
      .assertIsDisplayed()
  }

  @Test
  fun favouritesSwitch_reportsNewValue() {
    var reported: Boolean? = null
    setScreen(
      state = contentState(),
      onFavouritesOnlyChange = { reported = it },
    )

    composeTestRule.onNodeWithText("Favourites only").performClick()

    assertEquals(true, reported)
  }

  @Test
  fun favouriteButton_reportsToggledRecipe() {
    var toggled: Recipe? = null
    setScreen(
      state = contentState(),
      onToggleFavourite = { toggled = it },
    )

    composeTestRule.onNodeWithContentDescription("Favourite Soup").performClick()

    assertEquals(soup, toggled)
  }

  @Test
  fun clickingRecipe_reportsItsId() {
    var clicked: RecipeId? = null
    setScreen(state = contentState(), onRecipeClick = { clicked = it })

    composeTestRule.onNodeWithText("Soup").performClick()

    assertEquals(RecipeId(2), clicked)
  }

  @Test
  fun compactWidth_showsRecipeTitles() {
    setScreen(
      state = contentState(),
      configuration = DeviceConfigurationOverride.ForcedSize(DpSize(400.dp, 800.dp)),
    )

    composeTestRule.onNodeWithText("Pasta").assertIsDisplayed()
    composeTestRule.onNodeWithText("Soup").assertIsDisplayed()
  }

  @Test
  fun expandedWidth_showsRecipeTitles() {
    setScreen(
      state = contentState(),
      configuration = DeviceConfigurationOverride.ForcedSize(DpSize(900.dp, 800.dp)),
    )

    composeTestRule.onNodeWithText("Pasta").assertIsDisplayed()
    composeTestRule.onNodeWithText("Soup").assertIsDisplayed()
  }

  @Test
  fun largeFontScale_showsFavouritesSwitchLabel() {
    setScreen(
      state = contentState(),
      configuration = DeviceConfigurationOverride.FontScale(1.5f),
    )

    composeTestRule.onNodeWithText("Favourites only").assertIsDisplayed()
  }

  @Test
  fun mineRecipe_showsYours() {
    setScreen(
      state =
        successState(
          recipes = listOf(pasta, sampleRecipe(id = 3, title = "Stew", isMine = true)),
          stats = CookbookStats(totalRecipes = 2, favouriteCount = 1, averageMinutes = 35.0),
        )
    )

    composeTestRule.onAllNodesWithText("Yours").assertCountEquals(1)
  }

  @Test
  fun success_newRecipeCallsOnNewRecipeClick() {
    var clickCount = 0
    setScreen(state = contentState(), onNewRecipeClick = { clickCount++ })

    composeTestRule.onNodeWithText("New recipe").performClick()

    assertEquals(1, clickCount)
  }

  @Test
  fun loading_newRecipeCallsOnNewRecipeClick() {
    var clickCount = 0
    setScreen(state = MainScreenUiState.Loading, onNewRecipeClick = { clickCount++ })

    composeTestRule.onNodeWithText("New recipe").performClick()

    assertEquals(1, clickCount)
  }

  @Test
  fun error_newRecipeCallsOnNewRecipeClick() {
    var clickCount = 0
    setScreen(
      state = MainScreenUiState.Error(RecipesError.OFFLINE),
      onNewRecipeClick = { clickCount++ },
    )

    composeTestRule.onNodeWithText("New recipe").performClick()

    assertEquals(1, clickCount)
  }

  private fun setScreen(
    state: MainScreenUiState,
    onRefresh: () -> Unit = {},
    onToggleFavourite: (Recipe) -> Unit = {},
    onFavouritesOnlyChange: (Boolean) -> Unit = {},
    onRecipeClick: (RecipeId) -> Unit = {},
    onNewRecipeClick: () -> Unit = {},
    configuration: DeviceConfigurationOverride? = null,
  ) {
    val screen: @Composable () -> Unit = {
      CookbookTheme {
        RecipeListScreen(
          state = state,
          onRefresh = onRefresh,
          onToggleFavourite = onToggleFavourite,
          onFavouritesOnlyChange = onFavouritesOnlyChange,
          onRecipeClick = onRecipeClick,
          onNewRecipeClick = onNewRecipeClick,
        )
      }
    }
    composeTestRule.setContent {
      if (configuration == null) {
        screen()
      } else {
        DeviceConfigurationOverride(configuration) { screen() }
      }
    }
  }

  private fun contentState(): MainScreenUiState.Success =
    successState(
      recipes = listOf(pasta, soup),
      stats = CookbookStats(totalRecipes = 2, favouriteCount = 1, averageMinutes = 35.0),
    )

  private fun successState(
    recipes: List<Recipe>,
    stats: CookbookStats,
    favouritesOnly: Boolean = false,
  ): MainScreenUiState.Success =
    MainScreenUiState.Success(
      recipes = recipes,
      stats = stats,
      favouritesOnly = favouritesOnly,
      isRefreshing = false,
    )

  private val pasta = sampleRecipe(id = 1, title = "Pasta", isFavourite = true)
  private val soup = sampleRecipe(id = 2, title = "Soup")
}
