package com.example.cookbook.data.local

import com.example.cookbook.domain.model.Difficulty

/**
 * A recipe the user wrote on the device, with its ingredient and step text in display order.
 * [cuisineName] is matched ignoring case and surrounding spaces, and a blank name means "Other".
 */
data class NewUserRecipe(
  val cuisineName: String,
  val title: String,
  val difficulty: Difficulty,
  val prepMinutes: Int,
  val cookMinutes: Int,
  val servings: Int,
  val imageUrl: String,
  val rating: Double,
  val ingredients: List<String>,
  val steps: List<String>,
)
