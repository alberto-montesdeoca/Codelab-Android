package com.example.cookbook.data.local

import com.example.cookbook.domain.model.Difficulty

/** A recipe the user wrote on the device, with its ingredient and step text in display order. */
data class NewUserRecipe(
  val cuisineId: Long,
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
