package com.example.cookbook.ui.detail

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.cookbook.R
import com.example.cookbook.domain.model.RecipeDetail
import com.example.cookbook.domain.model.sampleRecipeDetail
import com.example.cookbook.ui.theme.CookbookTheme

/**
 * One recipe with its ingredients and steps. It draws [state] and reports Back through [onBack].
 * A null [onBack] hides the back arrow, for when the detail sits beside the list.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipeDetailScreen(
  state: RecipeDetailUiState,
  onBack: (() -> Unit)?,
  modifier: Modifier = Modifier,
) {
  Scaffold(
    modifier = modifier,
    topBar = {
      TopAppBar(
        title = {
          if (state is RecipeDetailUiState.Success) {
            Text(
              text = state.detail.recipe.title,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        },
        navigationIcon = {
          if (onBack != null) {
            IconButton(onClick = onBack) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.back),
              )
            }
          }
        },
      )
    },
  ) { innerPadding ->
    when (state) {
      RecipeDetailUiState.Loading -> {
        val loadingLabel = stringResource(R.string.loading_recipe)
        Box(
          modifier = Modifier.padding(innerPadding).fillMaxSize(),
          contentAlignment = Alignment.Center,
        ) {
          CircularProgressIndicator(
            modifier = Modifier.semantics { contentDescription = loadingLabel },
          )
        }
      }
      is RecipeDetailUiState.Success ->
        RecipeDetailContent(
          detail = state.detail,
          innerPadding = innerPadding,
          modifier = Modifier.fillMaxSize(),
        )
      is RecipeDetailUiState.Error ->
        CenteredMessage(
          text =
            when (state.error) {
              RecipeDetailError.NOT_FOUND -> stringResource(R.string.error_recipe_not_found)
              RecipeDetailError.STORAGE -> stringResource(R.string.error_recipe_storage)
            },
          modifier = Modifier.padding(innerPadding).fillMaxSize(),
        )
    }
  }
}

/** Fills the detail pane beside the list until a recipe is selected. */
@Composable
fun RecipeDetailPlaceholder(modifier: Modifier = Modifier) {
  CenteredMessage(text = stringResource(R.string.select_recipe), modifier = modifier.fillMaxSize())
}

/**
 * The Scaffold's [innerPadding] goes to `contentPadding`, and the window insets it covers are
 * consumed so no child pads them again.
 */
@Composable
private fun RecipeDetailContent(
  detail: RecipeDetail,
  innerPadding: PaddingValues,
  modifier: Modifier = Modifier,
) {
  val recipe = detail.recipe
  LazyColumn(
    modifier = modifier.consumeWindowInsets(innerPadding),
    contentPadding = innerPadding,
  ) {
    item(key = "summary", contentType = "summary") {
      Text(
        text =
          pluralStringResource(
            R.plurals.recipe_summary,
            recipe.servings,
            recipe.cuisine.name,
            recipe.totalMinutes,
            recipe.servings,
          ),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        style = MaterialTheme.typography.bodyLarge,
      )
    }
    item(key = "ingredients-heading", contentType = "heading") {
      SectionHeading(text = stringResource(R.string.ingredients))
    }
    itemsIndexed(
      detail.ingredients,
      key = { index, _ -> "ingredient-$index" },
      contentType = { _, _ -> "line" },
    ) { _, ingredient ->
      LineText(text = ingredient)
    }
    // A user recipe may have no steps, and an empty heading looks broken.
    if (detail.steps.isNotEmpty()) {
      item(key = "steps-heading", contentType = "heading") {
        SectionHeading(text = stringResource(R.string.steps))
      }
    }
    itemsIndexed(
      detail.steps,
      key = { index, _ -> "step-$index" },
      contentType = { _, _ -> "line" },
    ) { index, step ->
      LineText(text = stringResource(R.string.step_number, index + 1, step))
    }
  }
}

@Composable
private fun SectionHeading(text: String, modifier: Modifier = Modifier) {
  Text(
    text = text,
    modifier =
      modifier
        .fillMaxWidth()
        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)
        .semantics { heading() },
    style = MaterialTheme.typography.titleMedium,
  )
}

@Composable
private fun LineText(text: String, modifier: Modifier = Modifier) {
  Text(
    text = text,
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    style = MaterialTheme.typography.bodyLarge,
  )
}

@Composable
private fun CenteredMessage(text: String, modifier: Modifier = Modifier) {
  Box(modifier = modifier.padding(24.dp), contentAlignment = Alignment.Center) {
    Text(text = text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
  }
}

@Preview(showBackground = true)
@Composable
private fun RecipeDetailLoadingPreview() {
  CookbookTheme { RecipeDetailScreen(state = RecipeDetailUiState.Loading, onBack = {}) }
}

@Preview(showBackground = true)
@Composable
private fun RecipeDetailContentPreview() {
  CookbookTheme {
    RecipeDetailScreen(state = RecipeDetailUiState.Success(sampleRecipeDetail()), onBack = {})
  }
}

@Preview(showBackground = true)
@Composable
private fun RecipeDetailNotFoundPreview() {
  CookbookTheme {
    RecipeDetailScreen(
      state = RecipeDetailUiState.Error(RecipeDetailError.NOT_FOUND),
      onBack = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun RecipeDetailStorageErrorPreview() {
  CookbookTheme {
    RecipeDetailScreen(
      state = RecipeDetailUiState.Error(RecipeDetailError.STORAGE),
      onBack = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun RecipeDetailPlaceholderPreview() {
  CookbookTheme { RecipeDetailPlaceholder() }
}
