package com.example.cookbook.data.repository

import androidx.sqlite.SQLiteException
import com.example.cookbook.data.local.FakeRecipeDao
import com.example.cookbook.data.local.RecipeEntity
import com.example.cookbook.data.network.FakeCookbookApi
import com.example.cookbook.data.network.RecipeDto
import com.example.cookbook.data.network.fakeRecipeDtos
import com.example.cookbook.domain.model.Cuisine
import com.example.cookbook.domain.model.DataError
import com.example.cookbook.domain.model.DataResult
import com.example.cookbook.domain.model.Difficulty
import com.example.cookbook.domain.model.NewRecipe
import com.example.cookbook.domain.model.Recipe
import com.example.cookbook.domain.model.RecipeDetail
import com.example.cookbook.domain.model.RecipeId
import com.example.cookbook.domain.model.RecipeStorageException
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class DefaultRecipeRepositoryTest {
  private val dao = FakeRecipeDao(cuisineNames = mapOf(7L to "Italian", 8L to "Thai"))
  private val api = FakeCookbookApi()
  private val repository = DefaultRecipeRepository(dao, api, Dispatchers.Unconfined)

  @Test
  fun emptyDatabase_emitsNoRecipes() = runTest {
    assertTrue(repository.recipes.first().isEmpty())
  }

  @Test
  fun storedRecipe_carriesLocalIdNotRemoteId() = runTest {
    val localId = dao.insert(entity(remoteId = 99))

    val recipe = repository.recipes.first().single()

    assertEquals(RecipeId(localId), recipe.id)
  }

  @Test
  fun storedRecipe_carriesCuisineName() = runTest {
    dao.insert(entity(cuisineId = 7))

    val recipe = repository.recipes.first().single()

    assertEquals(Cuisine("Italian"), recipe.cuisine)
  }

  @Test
  fun storedRecipe_totalMinutesIsPrepPlusCook() = runTest {
    dao.insert(entity(prepMinutes = 10, cookMinutes = 25))

    val recipe = repository.recipes.first().single()

    assertEquals(35, recipe.totalMinutes)
  }

  @Test
  fun storedRecipe_mapsToDomainModel() = runTest {
    val localId =
      dao.insert(
        entity(
          cuisineId = 8,
          title = "Pad Thai",
          difficulty = Difficulty.HARD.name,
          prepMinutes = 15,
          cookMinutes = 10,
          servings = 4,
          imageUrl = "https://example.com/pad-thai.png",
          rating = 4.5,
        )
      )

    val recipe = repository.recipes.first().single()

    assertEquals(
      Recipe(
        id = RecipeId(localId),
        title = "Pad Thai",
        cuisine = Cuisine("Thai"),
        difficulty = Difficulty.HARD,
        totalMinutes = 25,
        servings = 4,
        imageUrl = "https://example.com/pad-thai.png",
        rating = 4.5,
        isFavourite = false,
        isMine = false,
      ),
      recipe,
    )
  }

  @Test
  fun favouriteEntity_mapsToFavouriteRecipe() = runTest {
    dao.insert(entity(isFavourite = true))

    val recipe = repository.recipes.first().single()

    assertTrue(recipe.isFavourite)
  }

  @Test
  fun nonFavouriteEntity_mapsToNonFavouriteRecipe() = runTest {
    dao.insert(entity(isFavourite = false))

    val recipe = repository.recipes.first().single()

    assertFalse(recipe.isFavourite)
  }

  @Test
  fun unknownStoredDifficulty_mapsToUnknown() = runTest {
    dao.insert(entity(difficulty = "Insane"))

    val recipe = repository.recipes.first().single()

    assertEquals(Difficulty.UNKNOWN, recipe.difficulty)
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  @Test
  fun databaseChange_isEmittedToAnActiveCollector() = runTest {
    val emissions = mutableListOf<List<Recipe>>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      repository.recipes.toList(emissions)
    }

    dao.insert(entity(title = "Risotto"))

    assertEquals(
      listOf(emptyList(), listOf("Risotto")),
      emissions.map { rows -> rows.map { it.title } },
    )
  }

  @Test
  fun refresh_withThreePages_readsEveryRecipeFromTheRepository() = runTest {
    val served = fakeRecipeDtos(70)
    val refreshing = repositoryServing(served)

    val result = refreshing.refresh()

    val stored = refreshing.recipes.first()
    assertEquals(DataResult.Success(Unit), result)
    assertEquals(served.map { it.name }.toSet(), stored.map { it.title }.toSet())
    assertEquals(70, stored.size)
    assertEquals(70, stored.map { it.id }.toSet().size)
  }

  @Test
  fun refresh_requestsEachPageOnce_withPositiveLimit() = runTest {
    val fakeApi = FakeCookbookApi(fakeRecipeDtos(70))

    DefaultRecipeRepository(dao, fakeApi, Dispatchers.Unconfined).refresh()

    assertEquals(listOf(0, 30, 60), fakeApi.requests.map { it.skip })
    assertTrue(fakeApi.requests.all { it.limit == 30 })
  }

  @Test
  fun refresh_whenTotalIsAMultipleOfPageSize_makesNoTrailingRequest() = runTest {
    val fakeApi = FakeCookbookApi(fakeRecipeDtos(60))

    DefaultRecipeRepository(dao, fakeApi, Dispatchers.Unconfined).refresh()

    assertEquals(2, fakeApi.requests.size)
  }

  @Test
  fun refresh_whenTotalIsZero_succeedsAfterOneRequest() = runTest {
    val fakeApi = FakeCookbookApi(emptyList())

    val result = DefaultRecipeRepository(dao, fakeApi, Dispatchers.Unconfined).refresh()

    assertEquals(DataResult.Success(Unit), result)
    assertEquals(1, fakeApi.requests.size)
  }

  @Test
  fun refresh_whenApiFails_returnsTheTypedError() = runTest {
    val fakeApi = failingSecondRefresh()
    val refreshing = DefaultRecipeRepository(dao, fakeApi, Dispatchers.Unconfined)
    check(refreshing.refresh() == DataResult.Success(Unit))

    val result = refreshing.refresh()

    assertEquals(DataResult.Failure(DataError.SERVER_ERROR), result)
  }

  @Test
  fun refresh_whenApiFails_keepsStoredRecipes() = runTest {
    val fakeApi = failingSecondRefresh()
    val refreshing = DefaultRecipeRepository(dao, fakeApi, Dispatchers.Unconfined)
    check(refreshing.refresh() == DataResult.Success(Unit))
    val before = refreshing.recipes.first()
    check(before.isNotEmpty())

    refreshing.refresh()

    assertEquals(before, refreshing.recipes.first())
  }

  @Test
  fun refresh_whenOffline_returnsOffline() = runTest {
    val fakeApi = FakeCookbookApi(fakeRecipeDtos(10))
    fakeApi.failOnCall(1, IOException("no network"))

    val result = DefaultRecipeRepository(dao, fakeApi, Dispatchers.Unconfined).refresh()

    assertEquals(DataResult.Failure(DataError.OFFLINE), result)
  }

  @Test
  fun refresh_whenALaterPageFails_savesNothing() = runTest {
    val fakeApi = FakeCookbookApi(fakeRecipeDtos(70))
    fakeApi.failOnCall(3, IOException("dropped"))
    val refreshing = DefaultRecipeRepository(dao, fakeApi, Dispatchers.Unconfined)

    val result = refreshing.refresh()

    assertEquals(DataResult.Failure(DataError.OFFLINE), result)
    assertTrue(refreshing.recipes.first().isEmpty())
  }

  @Test
  fun refresh_whenPageIsEmptyBeforeTotal_returnsBadData_andSavesNothing() = runTest {
    val fakeApi = FakeCookbookApi(fakeRecipeDtos(10), total = 50)
    val refreshing = DefaultRecipeRepository(dao, fakeApi, Dispatchers.Unconfined)

    val result = refreshing.refresh()

    assertEquals(DataResult.Failure(DataError.BAD_DATA), result)
    assertTrue(refreshing.recipes.first().isEmpty())
  }

  @Test
  fun refresh_twice_doesNotDuplicateRecipes_andKeepsLocalIds() = runTest {
    val refreshing = repositoryServing(fakeRecipeDtos(40))
    refreshing.refresh()
    val idsByTitle = refreshing.recipes.first().associate { it.title to it.id }

    refreshing.refresh()

    val after = refreshing.recipes.first()
    assertEquals(40, after.size)
    assertEquals(idsByTitle, after.associate { it.title to it.id })
  }

  @Test
  fun setFavourite_marksStoredRecipeAsFavourite() = runTest {
    val localId = dao.insert(entity(isFavourite = false))

    repository.setFavourite(RecipeId(localId), true)

    assertTrue(repository.recipes.first().single().isFavourite)
  }

  @Test
  fun setFavourite_clearsTheFlag() = runTest {
    val localId = dao.insert(entity(isFavourite = true))

    repository.setFavourite(RecipeId(localId), false)

    assertFalse(repository.recipes.first().single().isFavourite)
  }

  @Test
  fun setFavourite_unknownId_changesNothing() = runTest {
    dao.insert(entity(isFavourite = false))

    repository.setFavourite(RecipeId(999), true)

    assertFalse(repository.recipes.first().single().isFavourite)
  }

  @Test
  fun setFavourite_whenWriteFails_throwsRecipeStorageException() = runTest {
    val localId = dao.insert(entity(isFavourite = false))
    dao.writeFailure = SQLiteException("disk full")

    val thrown =
      try {
        repository.setFavourite(RecipeId(localId), true)
        null
      } catch (exception: RecipeStorageException) {
        exception
      }

    assertNotNull(thrown)
  }

  @Test
  fun refresh_whenDatabaseWriteFails_throwsRecipeStorageException() = runTest {
    dao.writeFailure = SQLiteException("disk full")
    val refreshing = repositoryServing(fakeRecipeDtos(10))

    val thrown =
      try {
        refreshing.refresh()
        null
      } catch (exception: RecipeStorageException) {
        exception
      }

    assertNotNull(thrown)
  }

  @Test
  fun recipes_whenReadFails_throwsRecipeStorageException() = runTest {
    dao.readFailure = IOException("corrupt")

    val thrown =
      try {
        repository.recipes.first()
        null
      } catch (exception: RecipeStorageException) {
        exception
      }

    assertNotNull(thrown)
  }

  @Test
  fun recipeDetail_carriesRecipeAndOrderedLines() = runTest {
    val localId = dao.insert(entity(title = "Pasta"))
    dao.ingredientTexts[localId] = listOf("spaghetti", "salt")
    dao.stepTexts[localId] = listOf("Boil the water", "Cook the pasta")

    val detail = repository.recipeDetail(RecipeId(localId)).first()

    assertEquals(
      RecipeDetail(
        recipe = repository.recipes.first().single(),
        ingredients = listOf("spaghetti", "salt"),
        steps = listOf("Boil the water", "Cook the pasta"),
      ),
      detail,
    )
  }

  @Test
  fun recipeDetail_unknownId_emitsNull() = runTest {
    dao.insert(entity())

    assertNull(repository.recipeDetail(RecipeId(999)).first())
  }

  @Test
  fun recipeDetail_readFailure_throwsStorageException() = runTest {
    val localId = dao.insert(entity())
    dao.readFailure = SQLiteException("corrupt")

    val thrown =
      try {
        repository.recipeDetail(RecipeId(localId)).first()
        null
      } catch (exception: RecipeStorageException) {
        exception
      }

    assertNotNull(thrown)
  }

  @Test
  fun recipeDetail_lineReadFailure_throwsStorageException() = runTest {
    val localId = dao.insert(entity())
    dao.lineReadFailure = SQLiteException("corrupt")

    val thrown =
      try {
        repository.recipeDetail(RecipeId(localId)).first()
        null
      } catch (exception: RecipeStorageException) {
        exception
      }

    assertNotNull(thrown)
  }

  @Test
  fun addRecipe_storesMineRecipeInOther() = runTest {
    repository.addRecipe(newRecipe())

    val recipe = repository.recipes.first().single()
    assertEquals(
      Recipe(
        id = recipe.id,
        title = "Soup",
        cuisine = Cuisine("Other"),
        difficulty = Difficulty.UNKNOWN,
        totalMinutes = 30,
        servings = 1,
        imageUrl = "",
        rating = 0.0,
        isFavourite = false,
        isMine = true,
      ),
      recipe,
    )
  }

  @Test
  fun addRecipe_storesIngredientsAndStepsInOrder() = runTest {
    repository.addRecipe(
      NewRecipe(
        title = "Soup",
        totalMinutes = 30,
        ingredients = listOf("water", "salt"),
        steps = listOf("Boil", "Season"),
      )
    )

    val id = repository.recipes.first().single().id
    val detail = repository.recipeDetail(id).first()
    assertEquals(
      listOf("water", "salt") to listOf("Boil", "Season"),
      detail?.ingredients to detail?.steps,
    )
  }

  @Test
  fun addRecipe_whenWriteFails_throwsRecipeStorageException() = runTest {
    dao.writeFailure = SQLiteException("disk full")

    val thrown =
      try {
        repository.addRecipe(newRecipe())
        null
      } catch (exception: RecipeStorageException) {
        exception
      }

    assertNotNull(thrown)
  }

  private fun repositoryServing(recipes: List<RecipeDto>) =
    DefaultRecipeRepository(dao, FakeCookbookApi(recipes), Dispatchers.Unconfined)

  /** Serves 10 recipes in one page, and fails the second request with a 500. */
  private fun failingSecondRefresh() =
    FakeCookbookApi(fakeRecipeDtos(10)).also {
      it.failOnCall(2, HttpException(Response.error<Any>(500, "".toResponseBody())))
    }

  private fun newRecipe() =
    NewRecipe(title = "Soup", totalMinutes = 30, ingredients = listOf("water"), steps = emptyList())

  private fun entity(
    remoteId: Long? = null,
    cuisineId: Long = 7,
    title: String = "Risotto",
    difficulty: String = Difficulty.EASY.name,
    prepMinutes: Int = 10,
    cookMinutes: Int = 20,
    servings: Int = 2,
    imageUrl: String = "https://example.com/r.png",
    rating: Double = 4.0,
    isFavourite: Boolean = false,
  ) =
    RecipeEntity(
      remoteId = remoteId,
      cuisineId = cuisineId,
      title = title,
      difficulty = difficulty,
      prepMinutes = prepMinutes,
      cookMinutes = cookMinutes,
      servings = servings,
      imageUrl = imageUrl,
      rating = rating,
      isFavourite = isFavourite,
    )
}
