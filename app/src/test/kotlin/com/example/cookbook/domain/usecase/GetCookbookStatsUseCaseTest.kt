package com.example.cookbook.domain.usecase

import com.example.cookbook.domain.model.CookbookStats
import com.example.cookbook.domain.model.Recipe
import com.example.cookbook.domain.model.sampleRecipe
import com.example.cookbook.domain.repository.FakeRecipeRepository
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test

class GetCookbookStatsUseCaseTest {
  private val threeRecipes =
    listOf(
      sampleRecipe(id = 1, totalMinutes = 10, isFavourite = true),
      sampleRecipe(id = 2, totalMinutes = 20, isFavourite = false),
      sampleRecipe(id = 3, totalMinutes = 30, isFavourite = true),
    )

  @Test
  fun emptyCookbook_hasZeroTotalFavouritesAndAverage() = runTest {
    val stats = statsOf(emptyList())

    assertEquals(CookbookStats(totalRecipes = 0, favouriteCount = 0, averageMinutes = 0.0), stats)
  }

  @Test
  fun threeRecipes_totalIsThree() = runTest {
    assertEquals(3, statsOf(threeRecipes).totalRecipes)
  }

  @Test
  fun threeRecipes_countsOnlyTheFavourites() = runTest {
    assertEquals(2, statsOf(threeRecipes).favouriteCount)
  }

  @Test
  fun threeRecipes_averageMinutesIsTheMean() = runTest {
    assertEquals(20.0, statsOf(threeRecipes).averageMinutes, 0.0)
  }

  @Test
  fun unevenMinutes_averageKeepsTheFraction() = runTest {
    val stats =
      statsOf(listOf(sampleRecipe(id = 1, totalMinutes = 10), sampleRecipe(id = 2, totalMinutes = 15)))

    assertEquals(12.5, stats.averageMinutes, 0.0)
  }

  @Test
  fun veryLongRecipes_averageDoesNotOverflow() = runTest {
    val stats =
      statsOf(
        listOf(
          sampleRecipe(id = 1, totalMinutes = Int.MAX_VALUE),
          sampleRecipe(id = 2, totalMinutes = Int.MAX_VALUE),
        )
      )

    assertEquals(Int.MAX_VALUE.toDouble(), stats.averageMinutes, 0.0)
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  @Test
  fun recipesChange_emitsUpdatedStats() = runTest {
    val repository = FakeRecipeRepository()
    val emissions = mutableListOf<CookbookStats>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      GetCookbookStatsUseCase(repository)().toList(emissions)
    }

    repository.setRecipes(listOf(sampleRecipe(id = 1, totalMinutes = 40, isFavourite = true)))

    assertEquals(
      listOf(
        CookbookStats(totalRecipes = 0, favouriteCount = 0, averageMinutes = 0.0),
        CookbookStats(totalRecipes = 1, favouriteCount = 1, averageMinutes = 40.0),
      ),
      emissions,
    )
  }

  @Test
  fun recipesFailure_propagatesToCollector() {
    val failure = IOException("disk")
    val repository = FakeRecipeRepository().apply { recipesFailure = failure }

    val thrown =
      assertThrows(IOException::class.java) {
        runBlocking { GetCookbookStatsUseCase(repository)().first() }
      }

    assertSame(failure, thrown)
  }

  private suspend fun statsOf(recipes: List<Recipe>): CookbookStats =
    GetCookbookStatsUseCase(FakeRecipeRepository(recipes))().first()
}
