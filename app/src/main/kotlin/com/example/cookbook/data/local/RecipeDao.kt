package com.example.cookbook.data.local

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import kotlinx.coroutines.flow.Flow

/** The cuisine of a recipe with a blank cuisine name, and of every recipe the user writes. */
internal const val OTHER_CUISINE = "Other"

/** Trims the name, and stores a blank one as [OTHER_CUISINE]. */
private fun String.toStoredCuisineName(): String = trim().ifEmpty { OTHER_CUISINE }

private const val RECIPE_WITH_CUISINE =
  """
    SELECT recipes.id, recipes.remote_id, recipes.cuisine_id, recipes.title, recipes.difficulty,
      recipes.prep_minutes, recipes.cook_minutes, recipes.servings, recipes.image_url,
      recipes.rating, recipes.is_favourite, recipes.created_by_user,
      cuisines.name AS cuisine_name
    FROM recipes
    JOIN cuisines ON cuisines.id = recipes.cuisine_id
  """

/**
 * An abstract class and not an interface, so [insertUserRecipe] can be a `@Transaction` method with
 * a body.
 */
@Dao
abstract class RecipeDao {
  @Query("$RECIPE_WITH_CUISINE ORDER BY recipes.title COLLATE NOCASE, recipes.id")
  abstract fun observeAll(): Flow<List<RecipeWithCuisine>>

  /** Emits `null` when no recipe has the local [id]. */
  @Query("$RECIPE_WITH_CUISINE WHERE recipes.id = :id")
  abstract fun observeById(id: Long): Flow<RecipeWithCuisine?>

  @Query(
    "SELECT id, recipe_id, position, text FROM recipe_ingredients " +
      "WHERE recipe_id = :recipeId ORDER BY position"
  )
  abstract suspend fun ingredientsFor(recipeId: Long): List<RecipeIngredientEntity>

  @Query(
    "SELECT id, recipe_id, position, text FROM recipe_steps " +
      "WHERE recipe_id = :recipeId ORDER BY position"
  )
  abstract suspend fun stepsFor(recipeId: Long): List<RecipeStepEntity>

  /**
   * The ingredient and step texts of [recipeId], each in order, read in one transaction so both
   * lists come from the same committed state.
   */
  @Transaction
  open suspend fun linesFor(recipeId: Long): RecipeLines =
    RecipeLines(
      ingredients = ingredientsFor(recipeId).map { it.text },
      steps = stepsFor(recipeId).map { it.text },
    )

  /** Returns the new local id. Throws when another recipe already has the same remote id. */
  @Insert abstract suspend fun insert(recipe: RecipeEntity): Long

  @Insert abstract suspend fun insertIngredients(ingredients: List<RecipeIngredientEntity>)

  @Insert abstract suspend fun insertSteps(steps: List<RecipeStepEntity>)

  /** Also deletes the recipe's ingredients and steps. */
  @Query("DELETE FROM recipes WHERE id = :recipeId") abstract suspend fun delete(recipeId: Long)

  /** Sets the flag to [isFavourite]. An unknown [id] changes nothing. */
  @Query("UPDATE recipes SET is_favourite = :isFavourite WHERE id = :id")
  abstract suspend fun setFavourite(id: Long, isFavourite: Boolean)

  /**
   * Stores a recipe the user wrote, with its ingredients and steps, and returns the new local id.
   * It has no remote id and is marked as user-created. Its cuisine is created when absent, in the
   * same transaction, so a failed insert leaves no orphan cuisine.
   */
  @Transaction
  open suspend fun insertUserRecipe(recipe: NewUserRecipe): Long {
    val cuisineName = recipe.cuisineName.toStoredCuisineName()
    insertCuisineIfAbsent(cuisineName)
    val id =
      insert(
        RecipeEntity(
          remoteId = null,
          cuisineId = cuisineIdByName(cuisineName),
          title = recipe.title,
          difficulty = recipe.difficulty.name,
          prepMinutes = recipe.prepMinutes,
          cookMinutes = recipe.cookMinutes,
          servings = recipe.servings,
          imageUrl = recipe.imageUrl,
          rating = recipe.rating,
          createdByUser = true,
        )
      )
    insertChildren(id, recipe.ingredients, recipe.steps)
    return id
  }

  /**
   * Inserts or refreshes the server's recipes in one transaction. A recipe is matched by remote id.
   * A refresh rewrites the server-owned fields, the cuisine and the ingredients and steps, and
   * keeps the local id, the favourite flag and the user-created flag. Recipes missing from [batch]
   * are kept, and user-created recipes are never touched. A blank cuisine name is stored as
   * "Other".
   */
  @Transaction
  open suspend fun saveServerRecipes(batch: List<ServerRecipe>) {
    batch.forEach { recipe ->
      val cuisineName = recipe.cuisineName.toStoredCuisineName()
      insertCuisineIfAbsent(cuisineName)
      upsertServerRow(
        remoteId = recipe.remoteId,
        cuisineId = cuisineIdByName(cuisineName),
        title = recipe.title,
        difficulty = recipe.difficulty,
        prepMinutes = recipe.prepMinutes,
        cookMinutes = recipe.cookMinutes,
        servings = recipe.servings,
        imageUrl = recipe.imageUrl,
        rating = recipe.rating,
      )
      val recipeId = idByRemoteId(recipe.remoteId)
      deleteIngredientsOf(recipeId)
      deleteStepsOf(recipeId)
      insertChildren(recipeId, recipe.ingredients, recipe.steps)
    }
  }

  private suspend fun insertChildren(
    recipeId: Long,
    ingredients: List<String>,
    steps: List<String>,
  ) {
    insertIngredients(
      ingredients.mapIndexed { position, text ->
        RecipeIngredientEntity(recipeId = recipeId, position = position, text = text)
      }
    )
    insertSteps(
      steps.mapIndexed { position, text ->
        RecipeStepEntity(recipeId = recipeId, position = position, text = text)
      }
    )
  }

  /** Lists only the server-owned columns, so a refresh cannot reset the favourite flag. */
  @Query(
    """
    INSERT INTO recipes (remote_id, cuisine_id, title, difficulty, prep_minutes, cook_minutes,
      servings, image_url, rating, is_favourite, created_by_user)
    VALUES (:remoteId, :cuisineId, :title, :difficulty, :prepMinutes, :cookMinutes, :servings,
      :imageUrl, :rating, 0, 0)
    ON CONFLICT(remote_id) DO UPDATE SET
      cuisine_id = excluded.cuisine_id,
      title = excluded.title,
      difficulty = excluded.difficulty,
      prep_minutes = excluded.prep_minutes,
      cook_minutes = excluded.cook_minutes,
      servings = excluded.servings,
      image_url = excluded.image_url,
      rating = excluded.rating
    """
  )
  protected abstract suspend fun upsertServerRow(
    remoteId: Long,
    cuisineId: Long,
    title: String,
    difficulty: String,
    prepMinutes: Int,
    cookMinutes: Int,
    servings: Int,
    imageUrl: String,
    rating: Double,
  )

  @Query("SELECT id FROM recipes WHERE remote_id = :remoteId")
  protected abstract suspend fun idByRemoteId(remoteId: Long): Long

  @Query("INSERT OR IGNORE INTO cuisines (name) VALUES (:name)")
  protected abstract suspend fun insertCuisineIfAbsent(name: String)

  @Query("SELECT id FROM cuisines WHERE name = :name")
  protected abstract suspend fun cuisineIdByName(name: String): Long

  @Query("DELETE FROM recipe_ingredients WHERE recipe_id = :recipeId")
  protected abstract suspend fun deleteIngredientsOf(recipeId: Long)

  @Query("DELETE FROM recipe_steps WHERE recipe_id = :recipeId")
  protected abstract suspend fun deleteStepsOf(recipeId: Long)
}
