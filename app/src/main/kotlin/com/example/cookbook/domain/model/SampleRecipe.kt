package com.example.cookbook.domain.model

/** Sample data for previews and tests. */
fun sampleRecipe(
  id: Long = 1,
  title: String = "Sample",
  totalMinutes: Int = 35,
  isFavourite: Boolean = false,
): Recipe =
  Recipe(
    id = RecipeId(id),
    title = title,
    cuisine = Cuisine("Italian"),
    difficulty = Difficulty.EASY,
    totalMinutes = totalMinutes,
    servings = 4,
    imageUrl = "https://example.com/recipe.webp",
    rating = 4.5,
    isFavourite = isFavourite,
  )
