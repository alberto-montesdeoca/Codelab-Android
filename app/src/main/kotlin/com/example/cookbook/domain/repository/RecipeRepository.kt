package com.example.cookbook.domain.repository

import com.example.cookbook.domain.model.DataResult
import com.example.cookbook.domain.model.NewRecipe
import com.example.cookbook.domain.model.Recipe
import com.example.cookbook.domain.model.RecipeDetail
import com.example.cookbook.domain.model.RecipeId
import kotlinx.coroutines.flow.Flow

interface RecipeRepository {
  /**
   * The stored recipes. Read from the database only, so they stay readable offline. A failed
   * read is thrown as [com.example.cookbook.domain.model.RecipeStorageException].
   */
  val recipes: Flow<List<Recipe>>

  /**
   * The stored recipe [id] with its ordered ingredients and steps, following the database: it
   * emits again when the recipe changes, and `null` when no stored recipe has that [id]. A failed
   * read is thrown as [com.example.cookbook.domain.model.RecipeStorageException].
   */
  fun recipeDetail(id: RecipeId): Flow<RecipeDetail?>

  /**
   * Downloads every page of recipes and saves them in one write.
   *
   * [DataResult.Success] means the database was updated. [DataResult.Failure] means nothing was
   * written and the stored recipes are unchanged. A failed database write is thrown as
   * [com.example.cookbook.domain.model.RecipeStorageException]. Safe to call from the main thread,
   * because the calls it makes move themselves off it.
   */
  suspend fun refresh(): DataResult<Unit>

  /**
   * Sets the favourite flag of the stored recipe [id] to [isFavourite]. An unknown [id] changes
   * nothing. A failed write is thrown as [com.example.cookbook.domain.model.RecipeStorageException]
   * and changes nothing. Safe to call from the main thread.
   */
  suspend fun setFavourite(id: RecipeId, isFavourite: Boolean)

  /**
   * Stores [recipe] as a recipe the user wrote. It has no server id, so a refresh never changes
   * it, and it is listed with `isMine = true`. The fields the form does not ask for get defaults:
   * the "Other" cuisine, [com.example.cookbook.domain.model.Difficulty.UNKNOWN], all minutes as
   * preparation time, one serving, no image and no rating. A failed write is thrown as
   * [com.example.cookbook.domain.model.RecipeStorageException] and stores nothing. Safe to call
   * from the main thread.
   */
  suspend fun addRecipe(recipe: NewRecipe)
}
