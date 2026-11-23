package com.example.cookbook.domain.repository

import com.example.cookbook.domain.model.DataResult
import com.example.cookbook.domain.model.Recipe
import com.example.cookbook.domain.model.RecipeId
import com.example.cookbook.domain.model.RecipeStorageException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

/**
 * In-memory [RecipeRepository]. [recipes] emits the stored list, or throws [recipesFailure] when
 * one is set. [refresh] returns [refreshResult] and changes nothing else, unless one of the hooks
 * below is set. Every hook is off by default. [refreshCalls] counts every call to [refresh].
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

  override val recipes: Flow<List<Recipe>> = flow {
    recipesFailure?.let { throw it }
    emitAll(stored)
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
}
