package com.example.cookbook.data.local

import androidx.room3.Room
import androidx.sqlite.SQLiteException
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.platform.app.InstrumentationRegistry
import com.example.cookbook.domain.model.Difficulty
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Each test guards one rule of the schema, on the real SQLite engine with the bundled driver. */
class CuisineRecipeDaoTest {
  private lateinit var database: CookbookDatabase
  private lateinit var cuisineDao: CuisineDao
  private lateinit var recipeDao: RecipeDao

  @Before
  fun createDatabase() {
    database =
      Room.inMemoryDatabaseBuilder<CookbookDatabase>(
          InstrumentationRegistry.getInstrumentation().targetContext
        )
        .setDriver(BundledSQLiteDriver())
        .build()
    cuisineDao = database.cuisineDao()
    recipeDao = database.recipeDao()
  }

  @After
  fun closeDatabase() {
    database.close()
  }

  @Test
  fun cuisineWithTwoRecipes_readsBothBack() = runTest {
    val italian = cuisineDao.insert(CuisineEntity(name = "Italian"))
    recipeDao.insert(recipe(italian, title = "risotto"))
    recipeDao.insert(recipe(italian, title = "Pasta"))

    val rows = recipeDao.observeAll().first()

    assertEquals(listOf("Pasta", "risotto"), rows.map { it.recipe.title })
    assertEquals(listOf("Italian", "Italian"), rows.map { it.cuisineName })
  }

  @Test
  fun deletingCuisineWithRecipes_isRejectedAndKeepsRecipes() = runTest {
    val italian = cuisineDao.insert(CuisineEntity(name = "Italian"))
    recipeDao.insert(recipe(italian, title = "Pasta"))
    recipeDao.insert(recipe(italian, title = "Risotto"))

    val error = runCatching { cuisineDao.delete(italian) }.exceptionOrNull()

    assertTrue(error is SQLiteException)
    val rows = recipeDao.observeAll().first()
    assertEquals(listOf("Pasta", "Risotto"), rows.map { it.recipe.title })
    assertEquals(listOf("Italian", "Italian"), rows.map { it.cuisineName })
  }

  @Test
  fun newRecipe_isNotFavouriteNorUserCreated() = runTest {
    val italian = cuisineDao.insert(CuisineEntity(name = "Italian"))
    recipeDao.insert(recipe(italian))

    val stored = recipeDao.observeAll().first().single().recipe

    assertFalse(stored.isFavourite)
    assertFalse(stored.createdByUser)
  }

  @Test
  fun cuisineNameDifferingOnlyInCase_isRejected() = runTest {
    cuisineDao.insert(CuisineEntity(name = "Italian"))

    val error = runCatching { cuisineDao.insert(CuisineEntity(name = "italian")) }.exceptionOrNull()

    assertTrue(error is SQLiteException)
  }

  @Test
  fun duplicateRemoteId_isRejected() = runTest {
    val italian = cuisineDao.insert(CuisineEntity(name = "Italian"))
    recipeDao.insert(recipe(italian, title = "Pasta", remoteId = 5))

    val error =
      runCatching { recipeDao.insert(recipe(italian, title = "Risotto", remoteId = 5)) }
        .exceptionOrNull()

    assertTrue(error is SQLiteException)
  }

  @Test
  fun ingredientsAndSteps_comeBackInPositionOrder() = runTest {
    val recipeId = insertRecipe()
    recipeDao.insertIngredients(
      listOf(
        RecipeIngredientEntity(recipeId = recipeId, position = 2, text = "salt"),
        RecipeIngredientEntity(recipeId = recipeId, position = 0, text = "rice"),
        RecipeIngredientEntity(recipeId = recipeId, position = 1, text = "stock"),
      )
    )
    recipeDao.insertSteps(
      listOf(
        RecipeStepEntity(recipeId = recipeId, position = 1, text = "simmer"),
        RecipeStepEntity(recipeId = recipeId, position = 0, text = "toast the rice"),
      )
    )

    assertEquals(listOf("rice", "stock", "salt"), recipeDao.ingredientsFor(recipeId).map { it.text })
    assertEquals(listOf("toast the rice", "simmer"), recipeDao.stepsFor(recipeId).map { it.text })
  }

  @Test
  fun deletingRecipe_removesItsIngredientsAndSteps() = runTest {
    val recipeId = insertRecipe()
    recipeDao.insertIngredients(
      listOf(RecipeIngredientEntity(recipeId = recipeId, position = 0, text = "rice"))
    )
    recipeDao.insertSteps(listOf(RecipeStepEntity(recipeId = recipeId, position = 0, text = "cook")))

    recipeDao.delete(recipeId)

    assertTrue(recipeDao.ingredientsFor(recipeId).isEmpty())
    assertTrue(recipeDao.stepsFor(recipeId).isEmpty())
  }

  @Test
  fun deletingCuisineWithoutRecipes_succeeds() = runTest {
    val italian = cuisineDao.insert(CuisineEntity(name = "Italian"))

    cuisineDao.delete(italian)

    // The unique name index would reject this if the first row were still there.
    cuisineDao.insert(CuisineEntity(name = "Italian"))
  }

  @Test
  fun recipesWithoutRemoteId_canCoexist() = runTest {
    val italian = cuisineDao.insert(CuisineEntity(name = "Italian"))
    recipeDao.insert(recipe(italian, title = "Pasta", remoteId = null))
    recipeDao.insert(recipe(italian, title = "Risotto", remoteId = null))

    val titles = recipeDao.observeAll().first().map { it.recipe.title }

    assertEquals(listOf("Pasta", "Risotto"), titles)
  }

  @Test
  fun recipeWithUnknownCuisine_isRejected() = runTest {
    assertRejected { recipeDao.insert(recipe(cuisineId = 999)) }
  }

  @Test
  fun ingredientForUnknownRecipe_isRejected() = runTest {
    assertRejected {
      recipeDao.insertIngredients(
        listOf(RecipeIngredientEntity(recipeId = 999, position = 0, text = "rice"))
      )
    }
  }

  @Test
  fun stepForUnknownRecipe_isRejected() = runTest {
    assertRejected {
      recipeDao.insertSteps(listOf(RecipeStepEntity(recipeId = 999, position = 0, text = "cook")))
    }
  }

  @Test
  fun duplicateIngredientPositionInOneRecipe_isRejected() = runTest {
    val recipeId = insertRecipe()
    recipeDao.insertIngredients(
      listOf(RecipeIngredientEntity(recipeId = recipeId, position = 0, text = "rice"))
    )

    assertRejected {
      recipeDao.insertIngredients(
        listOf(RecipeIngredientEntity(recipeId = recipeId, position = 0, text = "stock"))
      )
    }
  }

  @Test
  fun duplicateStepPositionInOneRecipe_isRejected() = runTest {
    val recipeId = insertRecipe()
    recipeDao.insertSteps(
      listOf(RecipeStepEntity(recipeId = recipeId, position = 0, text = "toast"))
    )

    assertRejected {
      recipeDao.insertSteps(
        listOf(RecipeStepEntity(recipeId = recipeId, position = 0, text = "simmer"))
      )
    }
  }

  @Test
  fun samePositionInDifferentRecipes_isAllowedAndFilteredPerRecipe() = runTest {
    val italian = cuisineDao.insert(CuisineEntity(name = "Italian"))
    val risotto = recipeDao.insert(recipe(italian, title = "Risotto"))
    val pasta = recipeDao.insert(recipe(italian, title = "Pasta"))
    recipeDao.insertIngredients(
      listOf(
        RecipeIngredientEntity(recipeId = risotto, position = 0, text = "rice"),
        RecipeIngredientEntity(recipeId = pasta, position = 0, text = "spaghetti"),
      )
    )
    recipeDao.insertSteps(
      listOf(
        RecipeStepEntity(recipeId = risotto, position = 0, text = "toast the rice"),
        RecipeStepEntity(recipeId = pasta, position = 0, text = "boil the water"),
      )
    )

    assertEquals(listOf("rice"), recipeDao.ingredientsFor(risotto).map { it.text })
    assertEquals(listOf("spaghetti"), recipeDao.ingredientsFor(pasta).map { it.text })
    assertEquals(listOf("toast the rice"), recipeDao.stepsFor(risotto).map { it.text })
    assertEquals(listOf("boil the water"), recipeDao.stepsFor(pasta).map { it.text })
  }

  @Test
  fun deletingRecipe_keepsOtherRecipesIngredientsAndSteps() = runTest {
    val italian = cuisineDao.insert(CuisineEntity(name = "Italian"))
    val risotto = recipeDao.insert(recipe(italian, title = "Risotto"))
    val pasta = recipeDao.insert(recipe(italian, title = "Pasta"))
    recipeDao.insertIngredients(
      listOf(
        RecipeIngredientEntity(recipeId = risotto, position = 0, text = "rice"),
        RecipeIngredientEntity(recipeId = pasta, position = 0, text = "spaghetti"),
      )
    )
    recipeDao.insertSteps(
      listOf(
        RecipeStepEntity(recipeId = risotto, position = 0, text = "toast the rice"),
        RecipeStepEntity(recipeId = pasta, position = 0, text = "boil the water"),
      )
    )

    recipeDao.delete(risotto)

    assertEquals(listOf("spaghetti"), recipeDao.ingredientsFor(pasta).map { it.text })
    assertEquals(listOf("boil the water"), recipeDao.stepsFor(pasta).map { it.text })
  }

  private suspend fun assertRejected(block: suspend () -> Unit) {
    val error = runCatching { block() }.exceptionOrNull()
    assertTrue("Expected SQLiteException but was $error", error is SQLiteException)
  }

  private suspend fun insertRecipe(): Long =
    recipeDao.insert(recipe(cuisineDao.insert(CuisineEntity(name = "Italian"))))

  private fun recipe(cuisineId: Long, title: String = "Risotto", remoteId: Long? = null) =
    RecipeEntity(
      remoteId = remoteId,
      cuisineId = cuisineId,
      title = title,
      difficulty = Difficulty.EASY.name,
      prepMinutes = 10,
      cookMinutes = 20,
      servings = 2,
      imageUrl = "https://example.com/recipe.png",
      rating = 4.0,
    )
}
