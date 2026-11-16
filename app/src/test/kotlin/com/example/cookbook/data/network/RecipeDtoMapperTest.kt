package com.example.cookbook.data.network

import com.example.cookbook.domain.model.Cuisine
import com.example.cookbook.domain.model.Difficulty
import com.example.cookbook.domain.model.RecipeId
import org.junit.Assert.assertEquals
import org.junit.Test

class RecipeDtoMapperTest {
  @Test
  fun toDomain_usesNameAsTitle() {
    assertEquals("Pizza", dto(name = "Pizza").toDomain().title)
  }

  @Test
  fun toDomain_sumsPrepAndCookMinutes() {
    assertEquals(35, dto(prep = 20, cook = 15).toDomain().totalMinutes)
  }

  @Test
  fun toDomain_wrapsServerIdInRecipeId() {
    assertEquals(RecipeId(7), dto(id = 7).toDomain().id)
  }

  @Test
  fun toDomain_wrapsCuisineName() {
    assertEquals(Cuisine("Thai"), dto(cuisine = "Thai").toDomain().cuisine)
  }

  @Test
  fun knownDifficulty_mapsToMatchingEnum() {
    assertEquals(Difficulty.HARD, dto(difficulty = "Hard").toDomain().difficulty)
  }

  @Test
  fun unknownDifficulty_mapsToUnknownWithoutCrashing() {
    assertEquals(Difficulty.UNKNOWN, dto(difficulty = "Insane").toDomain().difficulty)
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
  ) =
    RecipeDto(
      id = id,
      name = name,
      ingredients = emptyList(),
      instructions = emptyList(),
      prepTimeMinutes = prep,
      cookTimeMinutes = cook,
      servings = 2,
      difficulty = difficulty,
      cuisine = cuisine,
      image = "https://example.com/i.webp",
      rating = 4.0,
    )
}
