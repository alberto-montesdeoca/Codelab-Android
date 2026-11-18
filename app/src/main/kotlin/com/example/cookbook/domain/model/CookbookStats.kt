package com.example.cookbook.domain.model

/**
 * The three header figures of the cookbook. [averageMinutes] is the raw average of every recipe's
 * total minutes, or 0.0 for an empty cookbook. The UI decides how to format it.
 */
data class CookbookStats(
  val totalRecipes: Int,
  val favouriteCount: Int,
  val averageMinutes: Double,
)
