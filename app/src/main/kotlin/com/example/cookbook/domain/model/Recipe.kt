package com.example.cookbook.domain.model

data class Recipe(
  val id: RecipeId,
  val title: String,
  val cuisine: Cuisine,
  val difficulty: Difficulty,
  val totalMinutes: Int,
  val servings: Int,
  val imageUrl: String,
  val rating: Double,
  val isFavourite: Boolean,
)
