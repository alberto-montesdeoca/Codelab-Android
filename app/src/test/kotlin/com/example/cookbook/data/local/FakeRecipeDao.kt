package com.example.cookbook.data.local

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * In-memory [RecipeDao] for repository tests. [cuisineNames] stands in for the `cuisines` table the
 * real query joins.
 *
 * It rejects what the real schema rejects (unknown cuisine, duplicate remote id). Ordering, the
 * ingredient and step queries and the cascade delete belong to the real DAO, so they are covered by
 * the instrumented DAO tests and are not simulated here.
 */
class FakeRecipeDao(private val cuisineNames: Map<Long, String> = emptyMap()) : RecipeDao {
  private val recipes = MutableStateFlow<List<RecipeEntity>>(emptyList())

  override fun observeAll(): Flow<List<RecipeWithCuisine>> =
    recipes.map { rows ->
      rows.map { RecipeWithCuisine(it, cuisineNames.getValue(it.cuisineId)) }
    }

  override suspend fun insert(recipe: RecipeEntity): Long {
    require(recipe.cuisineId in cuisineNames) { "Unknown cuisine ${recipe.cuisineId}" }
    require(recipe.remoteId == null || recipes.value.none { it.remoteId == recipe.remoteId }) {
      "Duplicate remote id ${recipe.remoteId}"
    }
    val id = if (recipe.id == 0L) (recipes.value.maxOfOrNull { it.id } ?: 0L) + 1 else recipe.id
    recipes.value = recipes.value + recipe.copy(id = id)
    return id
  }

  override suspend fun ingredientsFor(recipeId: Long): List<RecipeIngredientEntity> = emptyList()

  override suspend fun stepsFor(recipeId: Long): List<RecipeStepEntity> = emptyList()

  override suspend fun insertIngredients(ingredients: List<RecipeIngredientEntity>) = Unit

  override suspend fun insertSteps(steps: List<RecipeStepEntity>) = Unit

  override suspend fun delete(recipeId: Long) {
    recipes.value = recipes.value.filterNot { it.id == recipeId }
  }
}
