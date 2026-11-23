package com.example.cookbook.data.repository

import androidx.sqlite.SQLiteException
import com.example.cookbook.data.dispatcher.IoDispatcher
import com.example.cookbook.data.local.NewUserRecipe
import com.example.cookbook.data.local.OTHER_CUISINE
import com.example.cookbook.data.local.RecipeDao
import com.example.cookbook.data.local.toDomain
import com.example.cookbook.data.network.CookbookApi
import com.example.cookbook.data.network.RecipeDto
import com.example.cookbook.data.network.safeApiCall
import com.example.cookbook.data.network.toServerRecipe
import com.example.cookbook.domain.model.DataError
import com.example.cookbook.domain.model.DataResult
import com.example.cookbook.domain.model.Difficulty
import com.example.cookbook.domain.model.NewRecipe
import com.example.cookbook.domain.model.Recipe
import com.example.cookbook.domain.model.RecipeDetail
import com.example.cookbook.domain.model.RecipeId
import com.example.cookbook.domain.model.RecipeStorageException
import com.example.cookbook.domain.repository.RecipeRepository
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** DummyJSON's own default. Positive, so the `limit = 0` ("return everything") trap is avoided. */
private const val PAGE_SIZE = 30

internal class DefaultRecipeRepository
@Inject
constructor(
  private val recipeDao: RecipeDao,
  private val api: CookbookApi,
  @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : RecipeRepository {
  override val recipes: Flow<List<Recipe>> =
    recipeDao
      .observeAll()
      .map { rows -> rows.map { it.toDomain() } }
      .catch { cause -> throw storageFailure(cause) }

  /**
   * Observes the `recipes` row and reads the lines after each emission. This relies on an
   * invariant of [RecipeDao]: every write that changes a recipe's ingredients or steps also writes
   * its `recipes` row in the same transaction (`saveServerRecipes` upserts it, `insertUserRecipe`
   * inserts it, `delete` cascades from it). The row write makes `observeById` emit again, and the
   * lines are read after the commit, in one transaction. A future write that changes only the lines
   * would not refresh an open detail.
   */
  override fun recipeDetail(id: RecipeId): Flow<RecipeDetail?> =
    recipeDao
      .observeById(id.value)
      .map { row ->
        row?.let {
          val lines = recipeDao.linesFor(id.value)
          RecipeDetail(recipe = it.toDomain(), ingredients = lines.ingredients, steps = lines.steps)
        }
      }
      .flowOn(ioDispatcher)
      .catch { cause -> throw storageFailure(cause) }

  override suspend fun refresh(): DataResult<Unit> = withContext(ioDispatcher) { downloadAndSave() }

  override suspend fun setFavourite(id: RecipeId, isFavourite: Boolean) {
    withContext(ioDispatcher) { storage { recipeDao.setFavourite(id.value, isFavourite) } }
  }

  override suspend fun addRecipe(recipe: NewRecipe) {
    withContext(ioDispatcher) { storage { recipeDao.insertUserRecipe(recipe.toNewUserRecipe()) } }
  }

  private suspend fun downloadAndSave(): DataResult<Unit> {
    val received = mutableListOf<RecipeDto>()
    while (true) {
      val result = safeApiCall { api.getRecipes(limit = PAGE_SIZE, skip = received.size) }
      val page =
        when (result) {
          is DataResult.Failure -> return result
          is DataResult.Success -> result.data
        }
      // An empty page before the total is reached would loop forever and hide a partial set.
      if (page.recipes.isEmpty() && received.size < page.total) {
        return DataResult.Failure(DataError.BAD_DATA)
      }
      received += page.recipes
      if (received.size >= page.total) break
    }
    storage { recipeDao.saveServerRecipes(received.map { it.toServerRecipe() }) }
    return DataResult.Success(Unit)
  }
}

/**
 * Fills the fields the form does not ask for. All minutes count as preparation, so the stored
 * total is what the user typed.
 */
private fun NewRecipe.toNewUserRecipe(): NewUserRecipe =
  NewUserRecipe(
    cuisineName = OTHER_CUISINE,
    title = title,
    difficulty = Difficulty.UNKNOWN,
    prepMinutes = totalMinutes,
    cookMinutes = 0,
    servings = 1,
    imageUrl = "",
    rating = 0.0,
    ingredients = ingredients,
    steps = steps,
  )

/** Runs a database write and rethrows its storage failures as [RecipeStorageException]. */
private inline fun <T> storage(write: () -> T): T =
  try {
    write()
  } catch (exception: SQLiteException) {
    throw RecipeStorageException(exception)
  } catch (exception: IOException) {
    throw RecipeStorageException(exception)
  }

/** Wraps a storage failure seen on a read flow. Any other exception passes through unchanged. */
private fun storageFailure(cause: Throwable): Throwable =
  if (cause is SQLiteException || cause is IOException) RecipeStorageException(cause) else cause
