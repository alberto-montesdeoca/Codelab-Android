package com.example.cookbook.data.network

import com.example.cookbook.domain.model.Cuisine
import com.example.cookbook.domain.model.Difficulty
import com.example.cookbook.domain.model.Recipe
import com.example.cookbook.domain.model.RecipeId

internal fun RecipeDto.toDomain(): Recipe =
  Recipe(
    id = RecipeId(id),
    title = name,
    cuisine = Cuisine(cuisine),
    difficulty = difficulty.toDifficulty(),
    totalMinutes = prepTimeMinutes + cookTimeMinutes,
    servings = servings,
    imageUrl = image,
    rating = rating,
  )

/** Unknown or new server values map to [Difficulty.UNKNOWN] instead of failing the whole page. */
internal fun String.toDifficulty(): Difficulty {
  val value = trim()
  return Difficulty.entries.firstOrNull {
    it != Difficulty.UNKNOWN && it.name.equals(value, ignoreCase = true)
  } ?: Difficulty.UNKNOWN
}
