package com.example.cookbook.data.local

import androidx.room3.ColumnInfo
import androidx.room3.Embedded
import com.example.cookbook.domain.model.Cuisine
import com.example.cookbook.domain.model.Difficulty
import com.example.cookbook.domain.model.Recipe
import com.example.cookbook.domain.model.RecipeId

/**
 * A recipe joined with its cuisine name.
 *
 * The cuisine is a plain column and not a second `@Embedded` entity, because the embedded recipe
 * already holds `cuisine_id`.
 */
data class RecipeWithCuisine(
  @Embedded val recipe: RecipeEntity,
  @ColumnInfo(name = "cuisine_name") val cuisineName: String,
)

fun RecipeWithCuisine.toDomain(): Recipe =
  Recipe(
    id = RecipeId(recipe.id),
    title = recipe.title,
    cuisine = Cuisine(cuisineName),
    difficulty = recipe.difficulty.toDifficulty(),
    totalMinutes = recipe.prepMinutes + recipe.cookMinutes,
    servings = recipe.servings,
    imageUrl = recipe.imageUrl,
    rating = recipe.rating,
    isFavourite = recipe.isFavourite,
    isMine = recipe.createdByUser,
  )

/** A stored value this version of the app does not know maps to [Difficulty.UNKNOWN]. */
private fun String.toDifficulty(): Difficulty =
  Difficulty.entries.firstOrNull { it.name == this } ?: Difficulty.UNKNOWN
