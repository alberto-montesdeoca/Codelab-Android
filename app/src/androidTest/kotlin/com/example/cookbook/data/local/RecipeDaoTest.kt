package com.example.cookbook.data.local

import androidx.room3.Room
import androidx.room3.executeSQL
import androidx.room3.useReaderConnection
import androidx.room3.useWriterConnection
import androidx.sqlite.SQLiteException
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.platform.app.InstrumentationRegistry
import com.example.cookbook.domain.model.Difficulty
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The queries the app reads and writes recipes with, on the real SQLite engine. */
class RecipeDaoTest {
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
  fun observeAll_sortsByTitleThenId() = runTest {
    val italian = cuisineDao.insert(CuisineEntity(name = "Italian"))
    val pastaLowercase = recipeDao.insert(recipe(italian, title = "pasta"))
    val pastaCapitalised = recipeDao.insert(recipe(italian, title = "Pasta"))
    val risotto = recipeDao.insert(recipe(italian, title = "Risotto"))
    val gnocchi = recipeDao.insert(recipe(italian, title = "Gnocchi"))

    val ids = recipeDao.observeAll().firstMatching { it.size == 4 }.map { it.recipe.id }

    // "pasta" and "Pasta" are equal ignoring case, so the lower id comes first.
    assertEquals(listOf(gnocchi, pastaLowercase, pastaCapitalised, risotto), ids)
  }

  @Test
  fun observeById_emitsNull_whenIdIsMissing() = runTest {
    val found = recipeDao.observeById(999).firstMatching { true }

    assertNull(found)
  }

  @Test
  fun observeById_emitsRecipeWithCuisineName_whenIdExists() = runTest {
    val thai = cuisineDao.insert(CuisineEntity(name = "Thai"))
    val id = recipeDao.insert(recipe(thai, title = "Pad thai"))

    val found = storedRecipe(id)

    assertEquals("Pad thai", found.recipe.title)
    assertEquals("Thai", found.cuisineName)
  }

  @Test
  fun setFavourite_setsAndClearsTheFlag() = runTest {
    val id = insertRecipe()

    recipeDao.setFavourite(id, true)
    val afterSet = storedRecipe(id).recipe.isFavourite
    recipeDao.setFavourite(id, false)
    val afterClear = storedRecipe(id).recipe.isFavourite

    assertTrue(afterSet)
    assertFalse(afterClear)
  }

  @Test
  fun setFavourite_changesNothing_whenIdIsUnknown() = runTest {
    val id = insertRecipe()

    recipeDao.setFavourite(999, true)

    assertFalse(storedRecipe(id).recipe.isFavourite)
  }

  @Test
  fun insertUserRecipe_storesNoRemoteIdAndUserFlag() = runTest {
    val id = insertUserRecipe()

    val stored = storedRecipe(id).recipe

    assertNull(stored.remoteId)
    assertTrue(stored.createdByUser)
    assertFalse(stored.isFavourite)
  }

  @Test
  fun insertUserRecipe_storesIngredientsInOrder() = runTest {
    val id = insertUserRecipe(ingredients = listOf("water", "beans", "salt"))

    assertEquals(listOf("water", "beans", "salt"), recipeDao.ingredientsFor(id).map { it.text })
  }

  @Test
  fun insertUserRecipe_storesStepsInOrder() = runTest {
    val id = insertUserRecipe(steps = listOf("boil", "add beans"))

    assertEquals(listOf("boil", "add beans"), recipeDao.stepsFor(id).map { it.text })
  }

  @Test
  fun insertUserRecipe_createsOtherCuisine_whenAbsent() = runTest {
    val id = recipeDao.insertUserRecipe(newUserRecipe(cuisineName = "Other"))

    val stored = storedRecipe(id)

    assertEquals("Other" to true, stored.cuisineName to stored.recipe.createdByUser)
  }

  @Test
  fun insertUserRecipe_reusesCuisine_whenNameDiffersByCaseAndPadding() = runTest {
    val italian = cuisineDao.insert(CuisineEntity(name = "Italian"))

    val id = recipeDao.insertUserRecipe(newUserRecipe(cuisineName = "  italian "))

    assertEquals(italian, storedRecipe(id).recipe.cuisineId)
  }

  @Test
  fun insertUserRecipe_storesOtherCuisine_whenNameIsBlank() = runTest {
    val id = recipeDao.insertUserRecipe(newUserRecipe(cuisineName = "   "))

    assertEquals("Other", storedRecipe(id).cuisineName)
  }

  @Test
  fun insertUserRecipe_storesNoRecipeAndNoCuisine_whenALineWriteFails() = runTest {
    // Fails the ingredient insert, after the cuisine and the recipe row were written.
    database.useWriterConnection {
      it.executeSQL(
        "CREATE TRIGGER fail_ingredients BEFORE INSERT ON recipe_ingredients " +
          "BEGIN SELECT RAISE(ABORT, 'forced'); END"
      )
    }

    val failure =
      try {
        recipeDao.insertUserRecipe(newUserRecipe(cuisineName = "Thai"))
        null
      } catch (exception: SQLiteException) {
        exception
      }

    check(failure != null) { "The insert should have failed" }
    assertEquals(0L to 0L, count("recipes") to count("cuisines"))
  }

  @Test
  fun favouriteRecipe_staysFavouriteWhenServerBatchIsSavedAgain() = runTest {
    recipeDao.saveServerRecipes(listOf(serverRecipe(remoteId = 7, title = "Risotto")))
    val original = recipeDao.observeAll().firstMatching { it.size == 1 }.single().recipe
    recipeDao.setFavourite(original.id, true)

    recipeDao.saveServerRecipes(
      listOf(
        serverRecipe(remoteId = 7, title = "Mushroom risotto", rating = 4.9, cuisineName = "Thai")
      )
    )

    val stored =
      recipeDao.observeAll().firstMatching { it.single().recipe.title != "Risotto" }.single()
    assertEquals(original.id, stored.recipe.id)
    assertTrue(stored.recipe.isFavourite)
    assertFalse(stored.recipe.createdByUser)
    assertEquals(7L, stored.recipe.remoteId)
    assertEquals("Mushroom risotto", stored.recipe.title)
    assertEquals(4.9, stored.recipe.rating, 0.0)
    assertEquals("Thai", stored.cuisineName)
  }

  @Test
  fun userRecipe_isUntouchedByServerBatchSave() = runTest {
    val userId = insertUserRecipe(ingredients = listOf("water", "beans"), steps = listOf("boil"))
    val before = storedRecipe(userId)

    recipeDao.saveServerRecipes(
      listOf(
        serverRecipe(remoteId = 1, title = "Risotto"),
        serverRecipe(remoteId = 2, title = "Pad thai"),
      )
    )

    val all = recipeDao.observeAll().firstMatching { it.size == 3 }
    assertEquals(before, all.single { it.recipe.id == userId })
    assertEquals(listOf("water", "beans"), recipeDao.ingredientsFor(userId).map { it.text })
    assertEquals(listOf("boil"), recipeDao.stepsFor(userId).map { it.text })
  }

  @Test
  fun saveServerRecipes_replacesChildren_whenListGetsShorter() = runTest {
    recipeDao.saveServerRecipes(
      listOf(
        serverRecipe(
          remoteId = 7,
          ingredients = listOf("rice", "stock", "salt"),
          steps = listOf("toast", "simmer", "serve"),
        )
      )
    )
    val id = recipeDao.observeAll().firstMatching { it.size == 1 }.single().recipe.id

    recipeDao.saveServerRecipes(
      listOf(serverRecipe(remoteId = 7, ingredients = listOf("rice"), steps = listOf("toast")))
    )

    assertEquals(listOf("rice"), recipeDao.ingredientsFor(id).map { it.text })
    assertEquals(listOf("toast"), recipeDao.stepsFor(id).map { it.text })
  }

  @Test
  fun saveServerRecipes_keepsRecipe_whenItIsMissingFromLaterBatch() = runTest {
    recipeDao.saveServerRecipes(
      listOf(
        serverRecipe(remoteId = 1, title = "Risotto"),
        serverRecipe(remoteId = 2, title = "Pad thai", ingredients = listOf("noodles")),
      )
    )

    recipeDao.saveServerRecipes(listOf(serverRecipe(remoteId = 1, title = "Risotto")))

    val rows = recipeDao.observeAll().firstMatching { it.isNotEmpty() }
    assertEquals(listOf("Pad thai", "Risotto"), rows.map { it.recipe.title })
    val padThaiId = rows.single { it.recipe.remoteId == 2L }.recipe.id
    assertEquals(listOf("noodles"), recipeDao.ingredientsFor(padThaiId).map { it.text })
  }

  @Test
  fun saveServerRecipes_keepsTheLastRecipe_whenOneBatchRepeatsARemoteId() = runTest {
    recipeDao.saveServerRecipes(
      listOf(
        serverRecipe(remoteId = 7, title = "First"),
        serverRecipe(remoteId = 7, title = "Second"),
      )
    )

    val rows = recipeDao.observeAll().firstMatching { it.isNotEmpty() }

    assertEquals(listOf("Second"), rows.map { it.recipe.title })
  }

  @Test
  fun saveServerRecipes_reusesCuisine_whenNameDiffersByCaseAndPadding() = runTest {
    val italian = cuisineDao.insert(CuisineEntity(name = "Italian"))

    recipeDao.saveServerRecipes(listOf(serverRecipe(remoteId = 1, cuisineName = "  italian ")))

    val row = recipeDao.observeAll().firstMatching { it.isNotEmpty() }.single()
    assertEquals(italian, row.recipe.cuisineId)
    assertEquals("Italian", row.cuisineName)
  }

  @Test
  fun saveServerRecipes_storesOtherCuisine_whenCuisineIsBlank() = runTest {
    recipeDao.saveServerRecipes(
      listOf(
        serverRecipe(remoteId = 1, title = "Mystery", cuisineName = "   "),
        serverRecipe(remoteId = 2, title = "Another", cuisineName = ""),
      )
    )

    val rows = recipeDao.observeAll().firstMatching { it.size == 2 }
    assertEquals(listOf("Other", "Other"), rows.map { it.cuisineName })
    assertEquals(1, rows.map { it.recipe.cuisineId }.distinct().size)
  }

  @Test
  fun linesFor_returnsIngredientsAndStepsInOrder() = runTest {
    val id =
      insertUserRecipe(ingredients = listOf("water", "beans"), steps = listOf("boil", "serve"))

    assertEquals(
      RecipeLines(ingredients = listOf("water", "beans"), steps = listOf("boil", "serve")),
      recipeDao.linesFor(id),
    )
  }

  @Test
  fun observeById_reEmitsAfterServerSaveRewritesSteps() = runTest {
    recipeDao.saveServerRecipes(listOf(serverRecipe(remoteId = 7, steps = listOf("toast"))))
    val id = recipeDao.observeAll().firstMatching { it.size == 1 }.single().recipe.id

    // Times out, and fails, when the save does not make observeById emit a second time.
    val reEmitted =
      withContext(Dispatchers.Default) {
        withTimeout(5_000) {
          val received = Channel<RecipeWithCuisine?>(Channel.UNLIMITED)
          val collector = launch { recipeDao.observeById(id).collect { received.send(it) } }
          received.receive()
          recipeDao.saveServerRecipes(
            listOf(serverRecipe(remoteId = 7, steps = listOf("toast", "simmer")))
          )
          received.receive().also { collector.cancel() }
        }
      }

    assertEquals(id, reEmitted?.recipe?.id)
    assertEquals(listOf("toast", "simmer"), recipeDao.stepsFor(id).map { it.text })
  }

  /**
   * Room runs real-database Flows on its own dispatcher, so virtual time would expire the timeout
   * before the first emission. Waits on the real clock instead.
   */
  private suspend fun <T> Flow<T>.firstMatching(predicate: (T) -> Boolean): T =
    withContext(Dispatchers.Default) { withTimeout(5_000) { first(predicate) } }

  private suspend fun count(table: String): Long =
    database.useReaderConnection { connection ->
      connection.usePrepared("SELECT COUNT(*) FROM $table") { statement ->
        statement.step()
        statement.getLong(0)
      }
    }

  private suspend fun storedRecipe(id: Long): RecipeWithCuisine =
    recipeDao.observeById(id).firstMatching { it != null } ?: error("No recipe with id $id")

  private suspend fun insertRecipe(): Long =
    recipeDao.insert(recipe(cuisineDao.insert(CuisineEntity(name = "Italian"))))

  private suspend fun insertUserRecipe(
    ingredients: List<String> = listOf("water"),
    steps: List<String> = listOf("boil"),
  ): Long =
    recipeDao.insertUserRecipe(
      newUserRecipe(cuisineName = "Italian", ingredients = ingredients, steps = steps)
    )

  private fun newUserRecipe(
    cuisineName: String,
    ingredients: List<String> = listOf("water"),
    steps: List<String> = listOf("boil"),
  ) =
    NewUserRecipe(
      cuisineName = cuisineName,
      title = "Nonna's soup",
      difficulty = Difficulty.EASY,
      prepMinutes = 5,
      cookMinutes = 30,
      servings = 4,
      imageUrl = "https://example.com/soup.png",
      rating = 4.5,
      ingredients = ingredients,
      steps = steps,
    )

  private fun serverRecipe(
    remoteId: Long,
    title: String = "Risotto",
    rating: Double = 4.0,
    cuisineName: String = "Italian",
    ingredients: List<String> = listOf("rice"),
    steps: List<String> = listOf("cook"),
  ) =
    ServerRecipe(
      remoteId = remoteId,
      cuisineName = cuisineName,
      title = title,
      difficulty = Difficulty.EASY.name,
      prepMinutes = 10,
      cookMinutes = 20,
      servings = 2,
      imageUrl = "https://example.com/recipe.png",
      rating = rating,
      ingredients = ingredients,
      steps = steps,
    )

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
