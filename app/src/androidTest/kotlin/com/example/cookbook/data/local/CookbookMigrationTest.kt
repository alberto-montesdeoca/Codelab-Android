package com.example.cookbook.data.local

import androidx.room3.Room
import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteException
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Migrates a real v1 database to v2 and lets Room validate the result against `2.json`. */
class CookbookMigrationTest {
  private val instrumentation = InstrumentationRegistry.getInstrumentation()
  private val context = instrumentation.targetContext

  @get:Rule
  val helper =
    MigrationTestHelper(
      instrumentation = instrumentation,
      databaseClass = CookbookDatabase::class,
      driver = BundledSQLiteDriver(),
      file = context.getDatabasePath(TEST_DB),
    )

  // The helper does not delete its database file, and a leftover file fails the next test.
  @Before
  @After
  fun deleteTestDatabase() {
    context.deleteDatabase(TEST_DB)
  }

  @Test
  fun v1Database_migratesToV2AndPassesRoomValidation() = runBlocking {
    migrateFromV1WithStubRow().close()
  }

  @Test
  fun stubRecipeRow_isDroppedByMigration() = runBlocking {
    val connection = migrateFromV1WithStubRow()

    assertEquals(0L, connection.count("SELECT COUNT(*) FROM recipes"))
    connection.close()
  }

  @Test
  fun migratedDatabase_hasNoForeignKeyViolations() = runBlocking {
    val connection = migrateFromV1WithStubRow()

    assertEquals(0L, connection.count("SELECT COUNT(*) FROM pragma_foreign_key_check"))
    connection.close()
  }

  @Test
  fun migratedDatabase_acceptsCuisineAndRecipeThatIsNotFavourite() = runBlocking {
    val connection = migrateFromV1WithStubRow()

    connection.execSQL("INSERT INTO cuisines (name) VALUES ('Italian')")
    connection.execSQL(
      "INSERT INTO recipes (cuisine_id, title, difficulty, prep_minutes, cook_minutes, " +
        "servings, image_url, rating) VALUES (1, 'Risotto', 'EASY', 10, 20, 2, 'url', 4.0)"
    )

    assertEquals(
      1L,
      connection.count("SELECT COUNT(*) FROM recipes WHERE is_favourite = 0 AND created_by_user = 0"),
    )
    connection.close()
  }

  @Test
  fun migratedDatabase_rejectsCuisineNameDifferingOnlyInCase() = runBlocking {
    val connection = migrateFromV1WithStubRow()
    connection.execSQL("INSERT INTO cuisines (name) VALUES ('Italian')")

    assertRejected { connection.execSQL("INSERT INTO cuisines (name) VALUES ('italian')") }
    connection.close()
  }

  // The helper's raw connection does not turn on foreign keys. Room's own open path does, so the
  // RESTRICT and CASCADE rules are checked through a database Room opens and migrates itself.
  @Test
  fun migratedDatabase_rejectsDeletingCuisineWithRecipes() = runBlocking {
    val database = openMigratedDatabase()
    val cuisineId = database.cuisineDao().insert(CuisineEntity(name = "Italian"))
    database.recipeDao().insert(recipe(cuisineId))

    val error = runCatching { database.cuisineDao().delete(cuisineId) }.exceptionOrNull()

    assertTrue("Expected SQLiteException but was $error", error is SQLiteException)
    assertEquals(1, database.recipeDao().observeAll().first().size)
    database.close()
  }

  @Test
  fun migratedDatabase_deletingRecipeRemovesItsIngredients() = runBlocking {
    val database = openMigratedDatabase()
    val cuisineId = database.cuisineDao().insert(CuisineEntity(name = "Italian"))
    val recipeId = database.recipeDao().insert(recipe(cuisineId))
    database
      .recipeDao()
      .insertIngredients(
        listOf(RecipeIngredientEntity(recipeId = recipeId, position = 0, text = "rice"))
      )

    database.recipeDao().delete(recipeId)

    assertTrue(database.recipeDao().ingredientsFor(recipeId).isEmpty())
    database.close()
  }

  private fun assertRejected(block: () -> Unit) {
    val error = runCatching { block() }.exceptionOrNull()
    assertTrue("Expected SQLiteException but was $error", error is SQLiteException)
  }

  private suspend fun openMigratedDatabase(): CookbookDatabase {
    helper.createDatabase(1).close()
    return Room.databaseBuilder<CookbookDatabase>(context, TEST_DB)
      .setDriver(BundledSQLiteDriver())
      .addMigrations(Migration1To2)
      .build()
  }

  private fun recipe(cuisineId: Long) =
    RecipeEntity(
      cuisineId = cuisineId,
      title = "Risotto",
      difficulty = "EASY",
      prepMinutes = 10,
      cookMinutes = 20,
      servings = 2,
      imageUrl = "url",
      rating = 4.0,
    )

  private suspend fun migrateFromV1WithStubRow(): SQLiteConnection {
    val v1 = helper.createDatabase(1)
    v1.execSQL("INSERT INTO recipes (id, title) VALUES (1, 'Stub')")
    v1.close()
    return helper.runMigrationsAndValidate(2, listOf(Migration1To2))
  }

  private fun SQLiteConnection.count(sql: String): Long =
    prepare(sql).use { statement ->
      statement.step()
      statement.getLong(0)
    }

  private companion object {
    const val TEST_DB = "migration-test.db"
  }
}
