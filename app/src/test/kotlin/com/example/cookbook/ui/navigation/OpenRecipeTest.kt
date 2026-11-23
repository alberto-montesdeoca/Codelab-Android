package com.example.cookbook.ui.navigation

import androidx.navigation3.runtime.NavKey
import com.example.cookbook.domain.model.RecipeId
import org.junit.Assert.assertEquals
import org.junit.Test

class OpenRecipeTest {

  @Test
  fun fromList_pushesDetail() {
    val backStack = mutableListOf<NavKey>(RecipeListKey)

    backStack.openRecipe(RecipeId(1))

    assertEquals(listOf(RecipeListKey, RecipeDetailKey(1)), backStack)
  }

  @Test
  fun fromDetail_replacesDetail() {
    val backStack = mutableListOf<NavKey>(RecipeListKey, RecipeDetailKey(1))

    backStack.openRecipe(RecipeId(2))

    assertEquals(listOf(RecipeListKey, RecipeDetailKey(2)), backStack)
  }

  @Test
  fun sameRecipe_leavesOneDetail() {
    val backStack = mutableListOf<NavKey>(RecipeListKey, RecipeDetailKey(1))

    backStack.openRecipe(RecipeId(1))

    assertEquals(listOf(RecipeListKey, RecipeDetailKey(1)), backStack)
  }
}
