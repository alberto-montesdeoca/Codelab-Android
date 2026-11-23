package com.example.cookbook.ui.navigation

import androidx.navigation3.runtime.NavKey
import org.junit.Assert.assertEquals
import org.junit.Test

class CloseNewRecipeTest {

  @Test
  fun open_fromList_pushesTheForm() {
    val backStack = mutableListOf<NavKey>(RecipeListKey)

    backStack.openNewRecipe()

    assertEquals(listOf(RecipeListKey, NewRecipeKey), backStack)
  }

  @Test
  fun open_twice_leavesOneForm() {
    val backStack = mutableListOf<NavKey>(RecipeListKey, NewRecipeKey)

    backStack.openNewRecipe()

    assertEquals(listOf(RecipeListKey, NewRecipeKey), backStack)
  }

  @Test
  fun fromForm_popsTheForm() {
    val backStack = mutableListOf<NavKey>(RecipeListKey, NewRecipeKey)

    backStack.closeNewRecipe()

    assertEquals(listOf(RecipeListKey), backStack)
  }

  @Test
  fun fromList_changesNothing() {
    val backStack = mutableListOf<NavKey>(RecipeListKey)

    backStack.closeNewRecipe()

    assertEquals(listOf(RecipeListKey), backStack)
  }
}
