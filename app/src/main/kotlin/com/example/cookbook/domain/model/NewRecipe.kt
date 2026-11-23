package com.example.cookbook.domain.model

/**
 * A recipe the user wrote, before it is stored. [ingredients] and [steps] are in display order,
 * with blank lines already dropped.
 */
data class NewRecipe(
  val title: String,
  val totalMinutes: Int,
  val ingredients: List<String>,
  val steps: List<String>,
)
