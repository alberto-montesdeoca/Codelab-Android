package com.example.cookbook.domain.usecase

import com.example.cookbook.domain.model.CookbookStats
import com.example.cookbook.domain.repository.RecipeRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Turns the stored recipes into the cookbook's header figures and keeps them up to date as the
 * recipes change. A failure of the repository flow reaches the collector, which decides what to
 * show.
 */
class GetCookbookStatsUseCase @Inject constructor(private val recipeRepository: RecipeRepository) {
  operator fun invoke(): Flow<CookbookStats> =
    recipeRepository.recipes.map { recipes ->
      CookbookStats(
        totalRecipes = recipes.size,
        favouriteCount = recipes.count { it.isFavourite },
        averageMinutes =
          if (recipes.isEmpty()) 0.0
          else recipes.sumOf { it.totalMinutes.toDouble() } / recipes.size,
      )
    }
}
