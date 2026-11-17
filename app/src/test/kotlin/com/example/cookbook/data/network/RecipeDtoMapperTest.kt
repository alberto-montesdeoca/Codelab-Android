package com.example.cookbook.data.network

import com.example.cookbook.domain.model.Difficulty
import org.junit.Assert.assertEquals
import org.junit.Test

class RecipeDtoMapperTest {
  @Test
  fun toServerRecipe_usesServerIdAsRemoteId() {
    assertEquals(7L, dto(id = 7).toServerRecipe().remoteId)
  }

  @Test
  fun toServerRecipe_usesNameAsTitle() {
    assertEquals("Pizza", dto(name = "Pizza").toServerRecipe().title)
  }

  @Test
  fun toServerRecipe_keepsPrepAndCookMinutesApart() {
    val recipe = dto(prep = 20, cook = 15).toServerRecipe()

    assertEquals(20 to 15, recipe.prepMinutes to recipe.cookMinutes)
  }

  @Test
  fun toServerRecipe_passesCuisineNameThrough() {
    assertEquals("Thai", dto(cuisine = "Thai").toServerRecipe().cuisineName)
  }

  @Test
  fun toServerRecipe_passesBlankCuisineThrough() {
    assertEquals("  ", dto(cuisine = "  ").toServerRecipe().cuisineName)
  }

  @Test
  fun toServerRecipe_mapsServings() {
    assertEquals(2, dto().toServerRecipe().servings)
  }

  @Test
  fun toServerRecipe_mapsImageUrl() {
    assertEquals("https://example.com/i.webp", dto().toServerRecipe().imageUrl)
  }

  @Test
  fun toServerRecipe_mapsRating() {
    assertEquals(4.0, dto().toServerRecipe().rating, 0.0)
  }

  @Test
  fun toServerRecipe_mapsIngredientsInOrder() {
    val recipe = dto(ingredients = listOf("Flour", "Water")).toServerRecipe()

    assertEquals(listOf("Flour", "Water"), recipe.ingredients)
  }

  @Test
  fun toServerRecipe_mapsInstructionsToStepsInOrder() {
    val recipe = dto(instructions = listOf("Mix", "Bake")).toServerRecipe()

    assertEquals(listOf("Mix", "Bake"), recipe.steps)
  }

  @Test
  fun toServerRecipe_storesKnownDifficultyAsEnumName() {
    assertEquals(Difficulty.HARD.name, dto(difficulty = "Hard").toServerRecipe().difficulty)
  }

  @Test
  fun toServerRecipe_storesUnknownDifficultyAsUnknown() {
    assertEquals(Difficulty.UNKNOWN.name, dto(difficulty = "Insane").toServerRecipe().difficulty)
  }

  @Test
  fun difficultyLiteralUnknown_mapsToUnknown() {
    assertEquals(Difficulty.UNKNOWN, "UNKNOWN".toDifficulty())
  }

  @Test
  fun difficulty_isCaseInsensitive() {
    assertEquals(Difficulty.MEDIUM, "medium".toDifficulty())
  }

  @Test
  fun difficultyWithSurroundingWhitespace_isTrimmed() {
    assertEquals(Difficulty.EASY, " Easy ".toDifficulty())
  }

  private fun dto(
    id: Long = 1,
    name: String = "Name",
    prep: Int = 1,
    cook: Int = 1,
    difficulty: String = "Easy",
    cuisine: String = "Italian",
    ingredients: List<String> = emptyList(),
    instructions: List<String> = emptyList(),
  ) =
    RecipeDto(
      id = id,
      name = name,
      ingredients = ingredients,
      instructions = instructions,
      prepTimeMinutes = prep,
      cookTimeMinutes = cook,
      servings = 2,
      difficulty = difficulty,
      cuisine = cuisine,
      image = "https://example.com/i.webp",
      rating = 4.0,
    )
}
