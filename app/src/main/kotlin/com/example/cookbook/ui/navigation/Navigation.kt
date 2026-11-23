package com.example.cookbook.ui.navigation

import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.material3.adaptive.navigation.BackNavigationBehavior
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.example.cookbook.domain.model.RecipeId
import com.example.cookbook.ui.detail.RecipeDetailPlaceholder
import com.example.cookbook.ui.detail.RecipeDetailRoute
import com.example.cookbook.ui.main.RecipeListRoute

/**
 * The only place that reads or writes the back stack. Compact and medium windows show one pane;
 * expanded windows show the list beside the detail.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun MainNavigation(modifier: Modifier = Modifier) {
  val backStack = rememberNavBackStack(RecipeListKey)
  val windowInfo = currentWindowAdaptiveInfoV2()
  val directive = remember(windowInfo) { calculatePaneScaffoldDirective(windowInfo) }
  // The default PopUntilScaffoldValueChange disables Back in two-pane, because [List] and
  // [List, Detail] give the same scaffold value, so Back would close the app.
  val listDetail =
    rememberListDetailSceneStrategy<NavKey>(
      backNavigationBehavior = BackNavigationBehavior.PopUntilCurrentDestinationChange,
      directive = directive,
    )
  // State, not a plain Boolean: Navigation 3 caches entries per back stack, so a captured value
  // would keep its creation-time value after a resize.
  val isTwoPane by rememberUpdatedState(directive.maxHorizontalPartitions > 1)

  NavDisplay(
    backStack = backStack,
    modifier = modifier,
    onBack = { backStack.removeLastOrNull() },
    // Passing entryDecorators replaces the defaults, so the saveable decorator is listed first.
    entryDecorators =
      listOf(
        rememberSaveableStateHolderNavEntryDecorator(),
        rememberViewModelStoreNavEntryDecorator(),
      ),
    sceneStrategies = listOf(listDetail),
    entryProvider =
      entryProvider {
        entry<RecipeListKey>(
          metadata =
            ListDetailSceneStrategy.listPane(detailPlaceholder = { RecipeDetailPlaceholder() })
        ) {
          RecipeListRoute(onRecipeClick = { id -> backStack.openRecipe(id) })
        }
        entry<RecipeDetailKey>(metadata = ListDetailSceneStrategy.detailPane()) { key ->
          RecipeDetailRoute(
            recipeId = RecipeId(key.recipeId),
            // The adaptive guidance forbids a back arrow on a detail pane beside its list.
            onBack = if (isTwoPane) null else { { backStack.removeLastOrNull() } },
          )
        }
      },
  )
}

/**
 * Opens recipe [id]. An open detail is replaced, so Back from any detail lands on the list and a
 * double tap never stacks two details.
 */
internal fun MutableList<NavKey>.openRecipe(id: RecipeId) {
  if (lastOrNull() is RecipeDetailKey) removeAt(lastIndex)
  add(RecipeDetailKey(id.value))
}
