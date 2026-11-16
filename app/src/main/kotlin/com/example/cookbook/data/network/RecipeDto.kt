package com.example.cookbook.data.network

import kotlinx.serialization.Serializable

/** A recipe as returned by the API. Mapped to the domain model at the repository boundary. */
@Serializable
internal data class RecipeDto(
  val id: Long,
  val name: String,
  val ingredients: List<String>,
  val instructions: List<String>,
  val prepTimeMinutes: Int,
  val cookTimeMinutes: Int,
  val servings: Int,
  val difficulty: String,
  val cuisine: String,
  val image: String,
  val rating: Double,
)
