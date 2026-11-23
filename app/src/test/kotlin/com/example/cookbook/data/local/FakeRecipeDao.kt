package com.example.cookbook.data.local

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * In-memory [RecipeDao] for repository tests. [cuisineNames] seeds the `cuisines` table the
 * real query joins.
 *
 * It rejects what the real schema rejects (unknown cuisine, duplicate remote id). Ordering, the
 * ingredient and step writes, the cascade delete and flow invalidation belong to the real DAO, so
 * they are covered by the instrumented DAO tests and are not simulated here. Rows come back in
 * insertion order.
 *
 * [saveServerRecipes] and [insertUserRecipe] are the real implementations. They run against
 * [insert] and the six protected helpers below, so the trim, the "Other" fallback and the
 * per-recipe loop are not copied here. Ingredient and step writes land in [ingredientTexts] and
 * [stepTexts], in position order, and a test may also seed those maps directly.
 */
class FakeRecipeDao(cuisineNames: Map<Long, String> = emptyMap()) : RecipeDao() {
  private val cuisines = cuisineNames.toMutableMap()
  private val recipes = MutableStateFlow<List<RecipeEntity>>(emptyList())

  /** When set, [observeAll] throws it. */
  var readFailure: Throwable? = null

  /** When set, [insert], [setFavourite] and [upsertServerRow] throw it and store nothing. */
  var writeFailure: Throwable? = null

  /** When set, [ingredientsFor] and [stepsFor] throw it. */
  var lineReadFailure: Throwable? = null

  /** Ingredient lines [ingredientsFor] returns, by local recipe id, in the order given. */
  val ingredientTexts = mutableMapOf<Long, List<String>>()

  /** Step lines [stepsFor] returns, by local recipe id, in the order given. */
  val stepTexts = mutableMapOf<Long, List<String>>()

  override fun observeAll(): Flow<List<RecipeWithCuisine>> =
    recipes
      .map { rows ->
        readFailure?.let { throw it }
        rows.map { RecipeWithCuisine(it, cuisines.getValue(it.cuisineId)) }
      }

  override fun observeById(id: Long): Flow<RecipeWithCuisine?> =
    observeAll().map { rows -> rows.firstOrNull { it.recipe.id == id } }

  override suspend fun insert(recipe: RecipeEntity): Long {
    writeFailure?.let { throw it }
    require(recipe.cuisineId in cuisines) { "Unknown cuisine ${recipe.cuisineId}" }
    require(recipe.remoteId == null || recipes.value.none { it.remoteId == recipe.remoteId }) {
      "Duplicate remote id ${recipe.remoteId}"
    }
    val id = if (recipe.id == 0L) nextId(recipes.value.map { it.id }) else recipe.id
    recipes.value = recipes.value + recipe.copy(id = id)
    return id
  }

  override suspend fun ingredientsFor(recipeId: Long): List<RecipeIngredientEntity> {
    lineReadFailure?.let { throw it }
    return ingredientTexts[recipeId].orEmpty().mapIndexed { position, text ->
      RecipeIngredientEntity(recipeId = recipeId, position = position, text = text)
    }
  }

  override suspend fun stepsFor(recipeId: Long): List<RecipeStepEntity> {
    lineReadFailure?.let { throw it }
    return stepTexts[recipeId].orEmpty().mapIndexed { position, text ->
      RecipeStepEntity(recipeId = recipeId, position = position, text = text)
    }
  }

  override suspend fun insertIngredients(ingredients: List<RecipeIngredientEntity>) {
    ingredients.groupBy { it.recipeId }.forEach { (recipeId, lines) ->
      ingredientTexts[recipeId] = lines.sortedBy { it.position }.map { it.text }
    }
  }

  override suspend fun insertSteps(steps: List<RecipeStepEntity>) {
    steps.groupBy { it.recipeId }.forEach { (recipeId, lines) ->
      stepTexts[recipeId] = lines.sortedBy { it.position }.map { it.text }
    }
  }

  override suspend fun delete(recipeId: Long) {
    recipes.value = recipes.value.filterNot { it.id == recipeId }
  }

  override suspend fun setFavourite(id: Long, isFavourite: Boolean) {
    writeFailure?.let { throw it }
    recipes.value =
      recipes.value.map { if (it.id == id) it.copy(isFavourite = isFavourite) else it }
  }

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

  override suspend fun deleteIngredientsOf(recipeId: Long) {
    ingredientTexts.remove(recipeId)
  }

  override suspend fun deleteStepsOf(recipeId: Long) {
    stepTexts.remove(recipeId)
  }

  private fun nextId(ids: Collection<Long>): Long = (ids.maxOrNull() ?: 0L) + 1
}
