package com.example.cookbook.domain.repository

import com.example.cookbook.domain.model.Recipe
import kotlinx.coroutines.flow.Flow

interface RecipeRepository {
  val recipes: Flow<List<Recipe>>
}
