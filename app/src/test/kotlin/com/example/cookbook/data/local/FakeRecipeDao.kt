package com.example.cookbook.data.local

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * In-memory [RecipeDao] for repository tests. [cuisineNames] seeds the `cuisines` table the
 * real query joins.
 *
 * It rejects what the real schema rejects (unknown cuisine, duplicate remote id). Ordering, the
 * ingredient and step queries and the cascade delete belong to the real DAO, so they are covered by
 * the instrumented DAO tests and are not simulated here. Rows come back in insertion order.
 *
 * [saveServerRecipes] is the real implementation. It runs against the six protected helpers below,
 * so the trim, the "Other" fallback and the per-recipe loop are not copied here. Ingredients and
 * steps are not modelled. Writes that no caller uses yet throw, so a test that reaches one fails
 * loudly.
 */
class FakeRecipeDao(cuisineNames: Map<Long, String> = emptyMap()) : RecipeDao() {
  private val cuisines = cuisineNames.toMutableMap()
  private val recipes = MutableStateFlow<List<RecipeEntity>>(emptyList())

  /** When set, [observeAll] throws it. */
  var readFailure: Throwable? = null

  /** When set, [setFavourite] and [upsertServerRow] throw it and store nothing. */
  var writeFailure: Throwable? = null

  override fun observeAll(): Flow<List<RecipeWithCuisine>> =
    recipes
      .map { rows ->
        readFailure?.let { throw it }
        rows.map { RecipeWithCuisine(it, cuisines.getValue(it.cuisineId)) }
      }

  override fun observeById(id: Long): Flow<RecipeWithCuisine?> =
    observeAll().map { rows -> rows.firstOrNull { it.recipe.id == id } }

  override suspend fun insert(recipe: RecipeEntity): Long {
    require(recipe.cuisineId in cuisines) { "Unknown cuisine ${recipe.cuisineId}" }
    require(recipe.remoteId == null || recipes.value.none { it.remoteId == recipe.remoteId }) {
      "Duplicate remote id ${recipe.remoteId}"
    }
    val id = if (recipe.id == 0L) nextId(recipes.value.map { it.id }) else recipe.id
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

  override suspend fun setFavourite(id: Long, isFavourite: Boolean) {
    writeFailure?.let { throw it }
    recipes.value =
      recipes.value.map { if (it.id == id) it.copy(isFavourite = isFavourite) else it }
  }

  override suspend fun insertUserRecipe(recipe: NewUserRecipe): Long =
    notImplemented("insertUserRecipe")

  // The helper queries behind saveServerRecipes. They are protected in the real DAO.
  /** Keeps the local id, the favourite flag and the user-created flag of an existing remote id. */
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
  ) {
    writeFailure?.let { throw it }
    require(cuisineId in cuisines) { "Unknown cuisine $cuisineId" }
    val existing = recipes.value.firstOrNull { it.remoteId == remoteId }
    val row =
      RecipeEntity(
        id = existing?.id ?: nextId(recipes.value.map { it.id }),
        remoteId = remoteId,
        cuisineId = cuisineId,
        title = title,
        difficulty = difficulty,
        prepMinutes = prepMinutes,
        cookMinutes = cookMinutes,
        servings = servings,
        imageUrl = imageUrl,
        rating = rating,
        isFavourite = existing?.isFavourite ?: false,
        createdByUser = existing?.createdByUser ?: false,
      )
    recipes.value =
      if (existing == null) recipes.value + row
      else recipes.value.map { if (it.id == existing.id) row else it }
  }

  override suspend fun idByRemoteId(remoteId: Long): Long =
    recipes.value.first { it.remoteId == remoteId }.id

  /** Names match ignoring case, and a new cuisine gets an id above the current maximum. */
  override suspend fun insertCuisineIfAbsent(name: String) {
    if (cuisines.values.none { it.equals(name, ignoreCase = true) }) {
      cuisines[nextId(cuisines.keys)] = name
    }
  }

  override suspend fun cuisineIdByName(name: String): Long =
    cuisines.entries.first { it.value.equals(name, ignoreCase = true) }.key

  // Ingredients and steps are not modelled, so there is nothing to delete.
  override suspend fun deleteIngredientsOf(recipeId: Long) = Unit

  override suspend fun deleteStepsOf(recipeId: Long) = Unit

  private fun nextId(ids: Collection<Long>): Long = (ids.maxOrNull() ?: 0L) + 1

  private fun notImplemented(name: String): Nothing =
    throw UnsupportedOperationException("FakeRecipeDao.$name is not implemented")
}
