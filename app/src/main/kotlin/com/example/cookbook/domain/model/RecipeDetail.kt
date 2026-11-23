package com.example.cookbook.domain.model

/** A [recipe] with its [ingredients] and [steps], each in the order the recipe lists them. */
data class RecipeDetail(
  val recipe: Recipe,
  val ingredients: List<String>,
  val steps: List<String>,
)
