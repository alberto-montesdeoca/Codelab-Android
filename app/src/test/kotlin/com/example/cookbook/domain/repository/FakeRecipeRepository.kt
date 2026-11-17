package com.example.cookbook.domain.repository

import com.example.cookbook.domain.model.DataResult
import com.example.cookbook.domain.model.Recipe
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

/**
 * In-memory [RecipeRepository]. [recipes] emits [initialRecipes], or throws [recipesFailure] when
 * one is set. [refresh] returns [refreshResult] and changes nothing else.
 */
class FakeRecipeRepository(initialRecipes: List<Recipe> = emptyList()) : RecipeRepository {
  private val stored = MutableStateFlow(initialRecipes)

  var recipesFailure: Throwable? = null

  var refreshResult: DataResult<Unit> = DataResult.Success(Unit)

  override val recipes: Flow<List<Recipe>> = flow {
    recipesFailure?.let { throw it }
    emitAll(stored)
  }

  override suspend fun refresh(): DataResult<Unit> = refreshResult
}
