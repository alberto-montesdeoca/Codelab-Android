package com.example.cookbook.data.network

import com.example.cookbook.data.local.ServerRecipe
import com.example.cookbook.domain.model.Difficulty

/**
 * Maps a DTO to the batch input of `RecipeDao.saveServerRecipes`. [RecipeDto.id] becomes the remote
 * id, the DAO's merge key; the local id is assigned by the database. The cuisine passes through
 * unchanged, because the DAO stores a blank one as "Other". The difficulty is stored as the enum
 * name, which is what the read mapper matches.
 */
internal fun RecipeDto.toServerRecipe(): ServerRecipe =
  ServerRecipe(
    remoteId = id,
    cuisineName = cuisine,
    title = name,
    difficulty = difficulty.toDifficulty().name,
    prepMinutes = prepTimeMinutes,
    cookMinutes = cookTimeMinutes,
    servings = servings,
    imageUrl = image,
    rating = rating,
    ingredients = ingredients,
    steps = instructions,
  )

/** Unknown or new server values map to [Difficulty.UNKNOWN] instead of failing the whole page. */
internal fun String.toDifficulty(): Difficulty {
  val value = trim()
  return Difficulty.entries.firstOrNull {
    it != Difficulty.UNKNOWN && it.name.equals(value, ignoreCase = true)
  } ?: Difficulty.UNKNOWN
}
