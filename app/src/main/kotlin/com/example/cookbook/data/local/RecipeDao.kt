package com.example.cookbook.data.local

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RecipeDao {
  @Query(
    """
    SELECT recipes.id, recipes.remote_id, recipes.cuisine_id, recipes.title, recipes.difficulty,
      recipes.prep_minutes, recipes.cook_minutes, recipes.servings, recipes.image_url,
      recipes.rating, recipes.is_favourite, recipes.created_by_user,
      cuisines.name AS cuisine_name
    FROM recipes
    JOIN cuisines ON cuisines.id = recipes.cuisine_id
    ORDER BY recipes.title COLLATE NOCASE
    """
  )
  fun observeAll(): Flow<List<RecipeWithCuisine>>

  @Query(
    "SELECT id, recipe_id, position, text FROM recipe_ingredients " +
      "WHERE recipe_id = :recipeId ORDER BY position"
  )
  suspend fun ingredientsFor(recipeId: Long): List<RecipeIngredientEntity>

  @Query(
    "SELECT id, recipe_id, position, text FROM recipe_steps " +
      "WHERE recipe_id = :recipeId ORDER BY position"
  )
  suspend fun stepsFor(recipeId: Long): List<RecipeStepEntity>

  /** Returns the new local id. Throws when another recipe already has the same remote id. */
  @Insert suspend fun insert(recipe: RecipeEntity): Long

  @Insert suspend fun insertIngredients(ingredients: List<RecipeIngredientEntity>)

  @Insert suspend fun insertSteps(steps: List<RecipeStepEntity>)

  /** Also deletes the recipe's ingredients and steps. */
  @Query("DELETE FROM recipes WHERE id = :recipeId") suspend fun delete(recipeId: Long)
}
