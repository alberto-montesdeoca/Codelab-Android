package com.example.cookbook.ui.main

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.cookbook.R
import com.example.cookbook.domain.model.CookbookStats
import com.example.cookbook.domain.model.Recipe
import com.example.cookbook.domain.model.RecipeId
import com.example.cookbook.domain.model.sampleRecipe
import com.example.cookbook.ui.theme.CookbookTheme
import kotlin.math.roundToInt

/** Room below the last row, so the "New recipe" button never covers it. */
private val NewRecipeButtonClearance = 88.dp

/**
 * The recipe list. It draws [state] and reports user actions through the lambdas. The "New recipe"
 * button shows in every state, so a recipe can be written offline too.
 *
 * The grid state sits above the `when`, so a scroll position restored after process death survives
 * a first frame that is still Loading.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipeListScreen(
  state: MainScreenUiState,
  onRefresh: () -> Unit,
  onToggleFavourite: (Recipe) -> Unit,
  onFavouritesOnlyChange: (Boolean) -> Unit,
  onRecipeClick: (RecipeId) -> Unit,
  onNewRecipeClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val gridState = rememberLazyGridState()
  Scaffold(
    modifier = modifier,
    topBar = {
      CenterAlignedTopAppBar(
        title = { Text(stringResource(R.string.app_name)) },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          titleContentColor = MaterialTheme.colorScheme.primary,
        ),
      )
    },
    floatingActionButton = {
      // The content overload, because the text-and-icon one clears the text from semantics and
      // takes its label from the icon. Here the visible text is the label and the icon is
      // decorative.
      ExtendedFloatingActionButton(onClick = onNewRecipeClick) {
        Icon(imageVector = Icons.Filled.Add, contentDescription = null)
        Spacer(modifier = Modifier.width(12.dp))
        Text(text = stringResource(R.string.new_recipe))
      }
    },
  ) { innerPadding ->
    when (state) {
      MainScreenUiState.Loading -> {
        val loadingLabel = stringResource(R.string.loading_recipes)
        Box(
          modifier = Modifier.padding(innerPadding).fillMaxSize(),
          contentAlignment = Alignment.Center,
        ) {
          CircularProgressIndicator(
            modifier = Modifier.semantics { contentDescription = loadingLabel },
          )
        }
      }
      is MainScreenUiState.Success ->
        RecipeListContent(
          state = state,
          gridState = gridState,
          innerPadding = innerPadding,
          onToggleFavourite = onToggleFavourite,
          onFavouritesOnlyChange = onFavouritesOnlyChange,
          onRecipeClick = onRecipeClick,
          modifier = Modifier.fillMaxSize(),
        )
      is MainScreenUiState.Error ->
        RecipesErrorMessage(
          error = state.error,
          onRefresh = onRefresh,
          modifier = Modifier.padding(innerPadding).fillMaxSize(),
        )
    }
  }
}

/**
 * The header and the recipes share one grid, so the header scrolls away with the list. The
 * Scaffold's [innerPadding] goes to `contentPadding`, and the window insets it covers are consumed
 * so no child pads them again. The bottom padding also clears the "New recipe" button.
 */
@Composable
private fun RecipeListContent(
  state: MainScreenUiState.Success,
  gridState: LazyGridState,
  innerPadding: PaddingValues,
  onToggleFavourite: (Recipe) -> Unit,
  onFavouritesOnlyChange: (Boolean) -> Unit,
  onRecipeClick: (RecipeId) -> Unit,
  modifier: Modifier = Modifier,
) {
  val layoutDirection = LocalLayoutDirection.current
  LazyVerticalGrid(
    columns = GridCells.Adaptive(minSize = 360.dp),
    state = gridState,
    modifier = modifier.consumeWindowInsets(innerPadding),
    contentPadding =
      PaddingValues(
        start = innerPadding.calculateStartPadding(layoutDirection),
        top = innerPadding.calculateTopPadding(),
        end = innerPadding.calculateEndPadding(layoutDirection),
        bottom = innerPadding.calculateBottomPadding() + NewRecipeButtonClearance,
      ),
  ) {
    item(key = "header", contentType = "header", span = { GridItemSpan(maxLineSpan) }) {
      RecipeListHeader(
        stats = state.stats,
        favouritesOnly = state.favouritesOnly,
        onFavouritesOnlyChange = onFavouritesOnlyChange,
        modifier = Modifier.fillMaxWidth(),
      )
    }
    when {
      state.stats.totalRecipes == 0 ->
        item(key = "empty", contentType = "empty", span = { GridItemSpan(maxLineSpan) }) {
          EmptyRecipesMessage(
            text = stringResource(R.string.no_recipes_yet),
            modifier = Modifier.fillMaxWidth(),
          )
        }
      state.favouritesOnly && state.stats.favouriteCount == 0 ->
        item(key = "no-favourites", contentType = "empty", span = { GridItemSpan(maxLineSpan) }) {
          EmptyRecipesMessage(
            text = stringResource(R.string.no_favourites_yet),
            modifier = Modifier.fillMaxWidth(),
          )
        }
      else ->
        items(state.recipes, key = { it.id.value }, contentType = { "recipe" }) { recipe ->
          RecipeRow(
            recipe = recipe,
            onToggleFavourite = onToggleFavourite,
            onRecipeClick = onRecipeClick,
            modifier = Modifier.fillMaxWidth(),
          )
        }
    }
  }
}

@Composable
private fun RecipeListHeader(
  stats: CookbookStats,
  favouritesOnly: Boolean,
  onFavouritesOnlyChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val averageText =
    if (stats.totalRecipes == 0) {
      stringResource(R.string.no_average_yet)
    } else {
      stringResource(R.string.average_minutes, stats.averageMinutes.roundToInt())
    }
  Column(
    modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Row(modifier = Modifier.fillMaxWidth()) {
      Text(
        text = pluralStringResource(R.plurals.recipe_count, stats.totalRecipes, stats.totalRecipes),
        modifier = Modifier.weight(1f),
        style = MaterialTheme.typography.titleMedium,
      )
      Text(
        text =
          pluralStringResource(
            R.plurals.favourite_count,
            stats.favouriteCount,
            stats.favouriteCount,
          ),
        modifier = Modifier.weight(1f),
        style = MaterialTheme.typography.titleMedium,
      )
      Text(
        text = averageText,
        modifier = Modifier.weight(1f),
        style = MaterialTheme.typography.titleMedium,
      )
    }
    if (stats.totalRecipes > 0) {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(
              value = favouritesOnly,
              role = Role.Switch,
              onValueChange = onFavouritesOnlyChange,
            ),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.favourites_only),
          modifier = Modifier.weight(1f),
          style = MaterialTheme.typography.bodyLarge,
        )
        Switch(checked = favouritesOnly, onCheckedChange = null)
      }
    }
  }
}

/**
 * The text column opens the recipe. The favourite toggle stays a separate 48dp target, so TalkBack
 * reaches each action on its own.
 */
@Composable
private fun RecipeRow(
  recipe: Recipe,
  onToggleFavourite: (Recipe) -> Unit,
  onRecipeClick: (RecipeId) -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.padding(horizontal = 16.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(
      modifier =
        Modifier.weight(1f)
          .clickable(
            onClickLabel = stringResource(R.string.open_recipe),
            role = Role.Button,
            onClick = { onRecipeClick(recipe.id) },
          )
          .padding(vertical = 12.dp)
    ) {
      Text(text = recipe.title, style = MaterialTheme.typography.bodyLarge)
      if (recipe.isMine) {
        Text(text = stringResource(R.string.yours), style = MaterialTheme.typography.labelMedium)
      }
      Text(
        text = stringResource(R.string.recipe_subtitle, recipe.cuisine.name, recipe.totalMinutes),
        style = MaterialTheme.typography.bodyMedium,
      )
    }
    IconToggleButton(
      checked = recipe.isFavourite,
      onCheckedChange = { onToggleFavourite(recipe) },
    ) {
      Icon(
        imageVector =
          if (recipe.isFavourite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
        contentDescription = stringResource(R.string.favourite_recipe, recipe.title),
      )
    }
  }
}

@Composable
private fun EmptyRecipesMessage(text: String, modifier: Modifier = Modifier) {
  Box(
    modifier = modifier.padding(24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.bodyLarge,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
private fun RecipesErrorMessage(
  error: RecipesError,
  onRefresh: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val message =
    when (error) {
      RecipesError.OFFLINE -> stringResource(R.string.error_offline)
      RecipesError.SERVER_ERROR -> stringResource(R.string.error_server)
      RecipesError.BAD_DATA -> stringResource(R.string.error_bad_data)
      RecipesError.STORAGE -> stringResource(R.string.error_storage)
    }
  Column(
    modifier = modifier.padding(24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Text(
      text = message,
      style = MaterialTheme.typography.bodyLarge,
      textAlign = TextAlign.Center,
    )
    Button(onClick = onRefresh) { Text(stringResource(R.string.retry)) }
  }
}

@Preview(showBackground = true)
@Composable
private fun RecipeListLoadingPreview() {
  CookbookTheme {
    RecipeListScreen(
      state = MainScreenUiState.Loading,
      onRefresh = {},
      onToggleFavourite = {},
      onFavouritesOnlyChange = {},
      onRecipeClick = {},
      onNewRecipeClick = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun RecipeListContentPreview() {
  CookbookTheme {
    RecipeListScreen(
      state =
        MainScreenUiState.Success(
          recipes =
            listOf(
              sampleRecipe(id = 1, title = "Pasta", isFavourite = true),
              sampleRecipe(id = 2, title = "Soup"),
            ),
          stats = CookbookStats(totalRecipes = 2, favouriteCount = 1, averageMinutes = 35.0),
          favouritesOnly = false,
          isRefreshing = false,
        ),
      onRefresh = {},
      onToggleFavourite = {},
      onFavouritesOnlyChange = {},
      onRecipeClick = {},
      onNewRecipeClick = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun RecipeListEmptyPreview() {
  CookbookTheme {
    RecipeListScreen(
      state =
        MainScreenUiState.Success(
          recipes = emptyList(),
          stats = CookbookStats(totalRecipes = 0, favouriteCount = 0, averageMinutes = 0.0),
          favouritesOnly = false,
          isRefreshing = false,
        ),
      onRefresh = {},
      onToggleFavourite = {},
      onFavouritesOnlyChange = {},
      onRecipeClick = {},
      onNewRecipeClick = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun RecipeListErrorPreview() {
  CookbookTheme {
    RecipeListScreen(
      state = MainScreenUiState.Error(RecipesError.OFFLINE),
      onRefresh = {},
      onToggleFavourite = {},
      onFavouritesOnlyChange = {},
      onRecipeClick = {},
      onNewRecipeClick = {},
    )
  }
}
