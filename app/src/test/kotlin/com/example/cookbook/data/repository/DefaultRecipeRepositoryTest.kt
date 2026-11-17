package com.example.cookbook.data.repository

import com.example.cookbook.data.local.FakeRecipeDao
import com.example.cookbook.data.local.RecipeEntity
import com.example.cookbook.data.network.FakeCookbookApi
import com.example.cookbook.data.network.RecipeDto
import com.example.cookbook.data.network.fakeRecipeDtos
import com.example.cookbook.domain.model.Cuisine
import com.example.cookbook.domain.model.DataError
import com.example.cookbook.domain.model.DataResult
import com.example.cookbook.domain.model.Difficulty
import com.example.cookbook.domain.model.Recipe
import com.example.cookbook.domain.model.RecipeId
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class DefaultRecipeRepositoryTest {
  private val dao = FakeRecipeDao(cuisineNames = mapOf(7L to "Italian", 8L to "Thai"))
  private val api = FakeCookbookApi()
  private val repository = DefaultRecipeRepository(dao, api)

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
      ),
      recipe,
    )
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

    assertEquals(listOf(emptyList(), listOf("Risotto")), emissions.map { rows -> rows.map { it.title } })
  }

  @Test
  fun refresh_withThreePages_readsEveryRecipeFromTheRepository() = runTest {
    val served = fakeRecipeDtos(70)
    val repository = repositoryServing(served)

    val result = repository.refresh()

    val stored = repository.recipes.first()
    assertEquals(DataResult.Success(Unit), result)
    assertEquals(served.map { it.name }.toSet(), stored.map { it.title }.toSet())
    assertEquals(70, stored.size)
    assertEquals(70, stored.map { it.id }.toSet().size)
  }

  @Test
  fun refresh_requestsEachPageOnce_withPositiveLimit() = runTest {
    val api = FakeCookbookApi(fakeRecipeDtos(70))

    DefaultRecipeRepository(dao, api).refresh()

    assertEquals(listOf(0, 30, 60), api.requests.map { it.skip })
    assertTrue(api.requests.all { it.limit == 30 })
  }

  @Test
  fun refresh_whenTotalIsAMultipleOfPageSize_makesNoTrailingRequest() = runTest {
    val api = FakeCookbookApi(fakeRecipeDtos(60))

    DefaultRecipeRepository(dao, api).refresh()

    assertEquals(2, api.requests.size)
  }

  @Test
  fun refresh_whenTotalIsZero_succeedsAfterOneRequest() = runTest {
    val api = FakeCookbookApi(emptyList())

    val result = DefaultRecipeRepository(dao, api).refresh()

    assertEquals(DataResult.Success(Unit), result)
    assertEquals(1, api.requests.size)
  }

  @Test
  fun refresh_whenApiFails_returnsTheTypedError() = runTest {
    val api = failingSecondRefresh()
    val repository = DefaultRecipeRepository(dao, api)
    repository.refresh()

    val result = repository.refresh()

    assertEquals(DataResult.Failure(DataError.SERVER_ERROR), result)
  }

  @Test
  fun refresh_whenApiFails_keepsStoredRecipes() = runTest {
    val api = failingSecondRefresh()
    val repository = DefaultRecipeRepository(dao, api)
    repository.refresh()
    val before = repository.recipes.first()

    repository.refresh()

    assertEquals(before, repository.recipes.first())
    assertEquals(10, before.size)
  }

  @Test
  fun refresh_whenOffline_returnsOffline() = runTest {
    val api = FakeCookbookApi(fakeRecipeDtos(10))
    api.failOnCall(1, IOException("no network"))

    val result = DefaultRecipeRepository(dao, api).refresh()

    assertEquals(DataResult.Failure(DataError.OFFLINE), result)
  }

  @Test
  fun refresh_whenALaterPageFails_savesNothing() = runTest {
    val api = FakeCookbookApi(fakeRecipeDtos(70))
    api.failOnCall(3, IOException("dropped"))
    val repository = DefaultRecipeRepository(dao, api)

    repository.refresh()

    assertTrue(repository.recipes.first().isEmpty())
  }

  @Test
  fun refresh_whenPageIsEmptyBeforeTotal_returnsBadData_andSavesNothing() = runTest {
    val api = FakeCookbookApi(fakeRecipeDtos(10), total = 50)
    val repository = DefaultRecipeRepository(dao, api)

    val result = repository.refresh()

    assertEquals(DataResult.Failure(DataError.BAD_DATA), result)
    assertTrue(repository.recipes.first().isEmpty())
  }

  @Test
  fun refresh_twice_doesNotDuplicateRecipes_andKeepsLocalIds() = runTest {
    val repository = repositoryServing(fakeRecipeDtos(40))
    repository.refresh()
    val idsByTitle = repository.recipes.first().associate { it.title to it.id }

    repository.refresh()

    val after = repository.recipes.first()
    assertEquals(40, after.size)
    assertEquals(idsByTitle, after.associate { it.title to it.id })
  }

  private fun repositoryServing(recipes: List<RecipeDto>) =
    DefaultRecipeRepository(dao, FakeCookbookApi(recipes))

  /** Serves 10 recipes in one page, and fails the second request with a 500. */
  private fun failingSecondRefresh() =
    FakeCookbookApi(fakeRecipeDtos(10)).also {
      it.failOnCall(2, HttpException(Response.error<Any>(500, "".toResponseBody())))
    }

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
    )
}
