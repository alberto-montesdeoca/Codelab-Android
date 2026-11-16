package com.example.cookbook.data.network

import kotlinx.serialization.Serializable

/** The paginated wrapper the API puts around a list of recipes. */
@Serializable
internal data class RecipePageDto(
  val recipes: List<RecipeDto>,
  val total: Int,
  val skip: Int,
  val limit: Int,
)
