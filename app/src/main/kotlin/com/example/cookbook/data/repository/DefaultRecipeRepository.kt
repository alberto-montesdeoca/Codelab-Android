package com.example.cookbook.data.repository

import com.example.cookbook.data.local.RecipeDao
import com.example.cookbook.data.local.toDomain
import com.example.cookbook.domain.model.Recipe
import com.example.cookbook.domain.repository.RecipeRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class DefaultRecipeRepository @Inject constructor(private val recipeDao: RecipeDao) :
  RecipeRepository {
  override val recipes: Flow<List<Recipe>> =
    recipeDao.observeAll().map { entities -> entities.map { it.toDomain() } }
}
