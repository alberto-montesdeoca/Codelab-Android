package com.example.cookbook.data.network

import com.example.cookbook.domain.model.Cuisine
import com.example.cookbook.domain.model.Difficulty
import com.example.cookbook.domain.model.Recipe
import com.example.cookbook.domain.model.RecipeId

/**
 * Maps a DTO straight to the domain model. The resulting [RecipeId] carries the **server** id,
 * not the local database id, so nothing stored may be built from it. The sync step replaces this
 * with a DTO-to-entity mapper.
 */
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
