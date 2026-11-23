package com.example.cookbook.domain.repository

import com.example.cookbook.domain.model.Cuisine
import com.example.cookbook.domain.model.DataResult
import com.example.cookbook.domain.model.Difficulty
import com.example.cookbook.domain.model.NewRecipe
import com.example.cookbook.domain.model.Recipe
import com.example.cookbook.domain.model.RecipeDetail
import com.example.cookbook.domain.model.RecipeId
import com.example.cookbook.domain.model.RecipeStorageException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/**
 * In-memory [RecipeRepository]. [recipes] emits the stored list, or throws [recipesFailure] when
 * one is set. [recipeDetail] follows the same list, or throws [recipeDetailFailure]. [refresh]
 * returns [refreshResult] and changes nothing else, unless one of the hooks below is set. Every
 * hook is off by default. [refreshCalls] counts every call to [refresh]. [addRecipe] records the
 * call in [addedRecipes] and appends a stored recipe with the next id, the "Other" cuisine and
 * `isMine = true`.
 */
class FakeRecipeRepository(initialRecipes: List<Recipe> = emptyList()) : RecipeRepository {
  private val stored = MutableStateFlow(initialRecipes)

  var recipesFailure: Throwable? = null

  var refreshResult: DataResult<Unit> = DataResult.Success(Unit)

  /** When set, [refresh] suspends until this completes, so a test can observe a running refresh. */
  var refreshGate: CompletableDeferred<Unit>? = null

  /** When set and [refresh] returns [DataResult.Success], the stored recipes become this list. */
  var recipesAfterRefresh: List<Recipe>? = null

  /** When set, [refresh] throws this instead of returning [refreshResult]. */
  var refreshFailure: Throwable? = null

  /** When set, [setFavourite] throws it and changes nothing. */
  var setFavouriteFailure: RecipeStorageException? = null

  /** The number of times [refresh] was called, including calls that then suspend or throw. */
  var refreshCalls = 0

  /** When set, [recipeDetail] throws it instead of emitting. */
  var recipeDetailFailure: Throwable? = null

  /** When set, [addRecipe] suspends until this completes, so a test can observe a running save. */
  var addRecipeGate: CompletableDeferred<Unit>? = null

  /** When set, [addRecipe] throws it and stores nothing. */
  var addRecipeFailure: RecipeStorageException? = null

  /** Every recipe [addRecipe] stored, in call order. */
  val addedRecipes: List<NewRecipe>
    get() = added.toList()

  private val added = mutableListOf<NewRecipe>()

  private val ingredientsById = mutableMapOf<RecipeId, List<String>>()
  private val stepsById = mutableMapOf<RecipeId, List<String>>()

  override val recipes: Flow<List<Recipe>> = flow {
    recipesFailure?.let { throw it }
    emitAll(stored)
  }

  /**
   * The stored recipe [id] with the lines set by [setDetailLines], or `null` when no stored recipe
   * has that [id]. Emits again whenever the stored recipes change.
   */
  override fun recipeDetail(id: RecipeId): Flow<RecipeDetail?> = flow {
    recipeDetailFailure?.let { throw it }
    emitAll(
      stored.map { recipes ->
        recipes
          .firstOrNull { it.id == id }
          ?.let {
            RecipeDetail(
              recipe = it,
              ingredients = ingredientsById[id].orEmpty(),
              steps = stepsById[id].orEmpty(),
            )
          }
      }
    )
  }

  /** Sets the lines [recipeDetail] returns for [id]. Call it before collecting. */
  fun setDetailLines(id: RecipeId, ingredients: List<String>, steps: List<String>) {
    ingredientsById[id] = ingredients
    stepsById[id] = steps
  }

  /** Replaces the stored recipes. Active collectors of [recipes] receive the new list. */
  fun setRecipes(recipes: List<Recipe>) {
    stored.value = recipes
  }

  override suspend fun refresh(): DataResult<Unit> {
    refreshCalls++
    refreshGate?.await()
    refreshFailure?.let { throw it }
    val result = refreshResult
    if (result is DataResult.Success) recipesAfterRefresh?.let { stored.value = it }
    return result
  }

  /** Sets the flag on the stored recipe with [id]. An unknown [id] changes nothing. */
  override suspend fun setFavourite(id: RecipeId, isFavourite: Boolean) {
    setFavouriteFailure?.let { throw it }
    stored.value = stored.value.map { if (it.id == id) it.copy(isFavourite = isFavourite) else it }
  }

  override suspend fun addRecipe(recipe: NewRecipe) {
    addRecipeGate?.await()
    addRecipeFailure?.let { throw it }
    added += recipe
    val nextId = (stored.value.maxOfOrNull { it.id.value } ?: 0L) + 1
    stored.value +=
      Recipe(
        id = RecipeId(nextId),
        title = recipe.title,
        cuisine = Cuisine("Other"),
        difficulty = Difficulty.UNKNOWN,
        totalMinutes = recipe.totalMinutes,
        servings = 1,
        imageUrl = "",
        rating = 0.0,
        isFavourite = false,
        isMine = true,
      )
  }
}
