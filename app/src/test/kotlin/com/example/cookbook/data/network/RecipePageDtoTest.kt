package com.example.cookbook.data.network

import org.junit.Assert.assertEquals
import org.junit.Test

class RecipePageDtoTest {
  private val json = NetworkModule.provideJson()

  @Test
  fun sampleResponse_decodesToExpectedValues() {
    val page = json.decodeFromString<RecipePageDto>(SAMPLE_JSON)

    assertEquals(EXPECTED_PAGE, page)
  }

  @Test
  fun sampleResponse_withUnknownFields_decodesToSameValues() {
    val withUnknownFields =
      SAMPLE_JSON
        .replaceFirst("\"total\": 100,", "\"total\": 100, \"nextCursor\": \"abc\",")
        .replaceFirst("\"id\": 1,", "\"id\": 1, \"isFavorite\": true, \"nutrition\": {\"fat\": 2},")

    val page = json.decodeFromString<RecipePageDto>(withUnknownFields)

    assertEquals(EXPECTED_PAGE, page)
  }
}

private val EXPECTED_PAGE =
  RecipePageDto(
    recipes =
      listOf(
        RecipeDto(
          id = 1,
          name = "Classic Margherita Pizza",
          ingredients =
            listOf(
              "Pizza dough",
              "Tomato sauce",
              "Fresh mozzarella cheese",
              "Fresh basil leaves",
              "Olive oil",
              "Salt and pepper to taste",
            ),
          instructions =
            listOf(
              "Preheat the oven to 475°F (245°C).",
              "Roll out the pizza dough and spread tomato sauce evenly.",
              "Top with slices of fresh mozzarella and fresh basil leaves.",
              "Drizzle with olive oil and season with salt and pepper.",
              "Bake in the preheated oven for 12-15 minutes or until the crust is golden brown.",
              "Slice and serve hot.",
            ),
          prepTimeMinutes = 20,
          cookTimeMinutes = 15,
          servings = 4,
          difficulty = "Easy",
          cuisine = "Italian",
          image = "https://cdn.dummyjson.com/recipe-images/1.webp",
          rating = 4.6,
        ),
      ),
    total = 100,
    skip = 0,
    limit = 30,
  )

private val SAMPLE_JSON =
  """
  {
    "recipes": [
      {
        "id": 1,
        "name": "Classic Margherita Pizza",
        "ingredients": [
          "Pizza dough",
          "Tomato sauce",
          "Fresh mozzarella cheese",
          "Fresh basil leaves",
          "Olive oil",
          "Salt and pepper to taste"
        ],
        "instructions": [
          "Preheat the oven to 475°F (245°C).",
          "Roll out the pizza dough and spread tomato sauce evenly.",
          "Top with slices of fresh mozzarella and fresh basil leaves.",
          "Drizzle with olive oil and season with salt and pepper.",
          "Bake in the preheated oven for 12-15 minutes or until the crust is golden brown.",
          "Slice and serve hot."
        ],
        "prepTimeMinutes": 20,
        "cookTimeMinutes": 15,
        "servings": 4,
        "difficulty": "Easy",
        "cuisine": "Italian",
        "caloriesPerServing": 300,
        "tags": ["Pizza", "Italian"],
        "userId": 45,
        "image": "https://cdn.dummyjson.com/recipe-images/1.webp",
        "rating": 4.6,
        "reviewCount": 3,
        "mealType": ["Dinner"]
      }
    ],
    "total": 100,
    "skip": 0,
    "limit": 30
  }
  """.trimIndent()
