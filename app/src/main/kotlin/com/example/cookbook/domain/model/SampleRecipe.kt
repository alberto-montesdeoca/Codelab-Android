package com.example.cookbook.domain.model

/** Sample data for previews and tests. */
fun sampleRecipe(
  id: Long = 1,
  title: String = "Sample",
  totalMinutes: Int = 35,
  isFavourite: Boolean = false,
  isMine: Boolean = false,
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
    isMine = isMine,
  )

/** Sample detail for previews and tests: [recipe] with three ingredients and three steps. */
fun sampleRecipeDetail(
  recipe: Recipe = sampleRecipe(title = "Pasta"),
  ingredients: List<String> = listOf("spaghetti", "2 cloves of garlic", "olive oil"),
  steps: List<String> =
    listOf("Boil the water", "Cook the spaghetti", "Toss with the garlic and oil"),
): RecipeDetail = RecipeDetail(recipe = recipe, ingredients = ingredients, steps = steps)
