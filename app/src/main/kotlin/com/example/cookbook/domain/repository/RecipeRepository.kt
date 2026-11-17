package com.example.cookbook.domain.repository

import com.example.cookbook.domain.model.DataResult
import com.example.cookbook.domain.model.Recipe
import kotlinx.coroutines.flow.Flow

interface RecipeRepository {
  /** The stored recipes. Read from the database only, so they stay readable offline. */
  val recipes: Flow<List<Recipe>>

  /**
   * Downloads every page of recipes and saves them in one write.
   *
   * [DataResult.Success] means the database was updated. [DataResult.Failure] means nothing was
   * written and the stored recipes are unchanged. Unexpected storage failures propagate as
   * exceptions. Safe to call from the main thread, because the calls it makes move themselves off
   * it.
   */
  suspend fun refresh(): DataResult<Unit>
}
