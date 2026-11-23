package com.example.cookbook.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** The recipe list, at the bottom of every back stack. */
@Serializable data object RecipeListKey : NavKey

/**
 * One recipe's detail. [recipeId] is the raw local id, so the domain `RecipeId` needs no
 * serialization annotation; `Navigation.kt` wraps it before handing it to the route.
 */
@Serializable data class RecipeDetailKey(val recipeId: Long) : NavKey

/** The new-recipe form. It has no scene metadata, so it fills the window at every size. */
@Serializable data object NewRecipeKey : NavKey
