package com.example.cookbook.data.repository

import com.example.cookbook.data.local.FakeRecipeDao
import com.example.cookbook.data.local.RecipeEntity
import com.example.cookbook.domain.model.Cuisine
import com.example.cookbook.domain.model.Difficulty
import com.example.cookbook.domain.model.Recipe
import com.example.cookbook.domain.model.RecipeId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultRecipeRepositoryTest {
  private val dao = FakeRecipeDao(cuisineNames = mapOf(7L to "Italian", 8L to "Thai"))
  private val repository = DefaultRecipeRepository(dao)

  @Test
  fun emptyDatabase_emitsNoRecipes() = runTest {
    assertTrue(repository.recipes.first().isEmpty())
  }

  @Test
  fun storedRecipe_carriesLocalIdNotRemoteId() = runTest {
    val localId = dao.insert(entity(remoteId = 99))

    val recipe = repository.recipes.first().single()

    assertEquals(RecipeId(localId), recipe.id)
  }

  @Test
  fun storedRecipe_carriesCuisineName() = runTest {
    dao.insert(entity(cuisineId = 7))

    val recipe = repository.recipes.first().single()

    assertEquals(Cuisine("Italian"), recipe.cuisine)
  }

  @Test
  fun storedRecipe_totalMinutesIsPrepPlusCook() = runTest {
    dao.insert(entity(prepMinutes = 10, cookMinutes = 25))

    val recipe = repository.recipes.first().single()

    assertEquals(35, recipe.totalMinutes)
  }

  @Test
  fun storedRecipe_mapsToDomainModel() = runTest {
    val localId =
      dao.insert(
        entity(
          cuisineId = 8,
          title = "Pad Thai",
          difficulty = Difficulty.HARD.name,
          prepMinutes = 15,
          cookMinutes = 10,
          servings = 4,
          imageUrl = "https://example.com/pad-thai.png",
          rating = 4.5,
        )
      )

    val recipe = repository.recipes.first().single()

    assertEquals(
      Recipe(
        id = RecipeId(localId),
        title = "Pad Thai",
        cuisine = Cuisine("Thai"),
        difficulty = Difficulty.HARD,
        totalMinutes = 25,
        servings = 4,
        imageUrl = "https://example.com/pad-thai.png",
        rating = 4.5,
      ),
      recipe,
    )
  }

  @Test
  fun unknownStoredDifficulty_mapsToUnknown() = runTest {
    dao.insert(entity(difficulty = "Insane"))

    val recipe = repository.recipes.first().single()

    assertEquals(Difficulty.UNKNOWN, recipe.difficulty)
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  @Test
  fun databaseChange_isEmittedToAnActiveCollector() = runTest {
    val emissions = mutableListOf<List<Recipe>>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      repository.recipes.toList(emissions)
    }

    dao.insert(entity(title = "Risotto"))

    assertEquals(listOf(emptyList(), listOf("Risotto")), emissions.map { rows -> rows.map { it.title } })
  }

  private fun entity(
    remoteId: Long? = null,
    cuisineId: Long = 7,
    title: String = "Risotto",
    difficulty: String = Difficulty.EASY.name,
    prepMinutes: Int = 10,
    cookMinutes: Int = 20,
    servings: Int = 2,
    imageUrl: String = "https://example.com/r.png",
    rating: Double = 4.0,
  ) =
    RecipeEntity(
      remoteId = remoteId,
      cuisineId = cuisineId,
      title = title,
      difficulty = difficulty,
      prepMinutes = prepMinutes,
      cookMinutes = cookMinutes,
      servings = servings,
      imageUrl = imageUrl,
      rating = rating,
    )
}
