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
 * the instrumented DAO tests and are not simulated here. Writes that no caller uses yet throw, so a
 * test that reaches one fails loudly.
 */
class FakeRecipeDao(private val cuisineNames: Map<Long, String> = emptyMap()) : RecipeDao() {
  private val recipes = MutableStateFlow<List<RecipeEntity>>(emptyList())

  override fun observeAll(): Flow<List<RecipeWithCuisine>> =
    recipes.map { rows ->
      rows.map { RecipeWithCuisine(it, cuisineNames.getValue(it.cuisineId)) }
    }

  override fun observeById(id: Long): Flow<RecipeWithCuisine?> =
    observeAll().map { rows -> rows.firstOrNull { it.recipe.id == id } }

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

  override suspend fun setFavourite(id: Long, isFavourite: Boolean): Unit =
    notImplemented("setFavourite")

  override suspend fun insertUserRecipe(recipe: NewUserRecipe): Long =
    notImplemented("insertUserRecipe")

  override suspend fun saveServerRecipes(batch: List<ServerRecipe>): Unit =
    notImplemented("saveServerRecipes")

  // The helper queries behind saveServerRecipes. They are protected in the real DAO, so the fake
  // must override them even though nothing calls them.
  override suspend fun upsertServerRow(
    remoteId: Long,
    cuisineId: Long,
    title: String,
    difficulty: String,
    prepMinutes: Int,
    cookMinutes: Int,
    servings: Int,
    imageUrl: String,
    rating: Double,
  ): Unit = notImplemented("upsertServerRow")

  override suspend fun idByRemoteId(remoteId: Long): Long = notImplemented("idByRemoteId")

  override suspend fun insertCuisineIfAbsent(name: String): Unit =
    notImplemented("insertCuisineIfAbsent")

  override suspend fun cuisineIdByName(name: String): Long = notImplemented("cuisineIdByName")

  override suspend fun deleteIngredientsOf(recipeId: Long): Unit =
    notImplemented("deleteIngredientsOf")

  override suspend fun deleteStepsOf(recipeId: Long): Unit = notImplemented("deleteStepsOf")

  private fun notImplemented(name: String): Nothing =
    throw UnsupportedOperationException("FakeRecipeDao.$name is not implemented")
}
