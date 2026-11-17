package com.example.cookbook.domain.repository

import com.example.cookbook.domain.model.DataResult
import com.example.cookbook.domain.model.Recipe
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * In-memory [RecipeRepository]. [recipes] emits [initialRecipes], then whatever [setRecipes]
 * stores. [refresh] returns [refreshResult] and changes nothing else.
 */
class FakeRecipeRepository(initialRecipes: List<Recipe> = emptyList()) : RecipeRepository {
  private val stored = MutableStateFlow(initialRecipes)

  var refreshResult: DataResult<Unit> = DataResult.Success(Unit)

  override val recipes: Flow<List<Recipe>> = stored

  fun setRecipes(recipes: List<Recipe>) {
    stored.value = recipes
  }

  override suspend fun refresh(): DataResult<Unit> = refreshResult
}
