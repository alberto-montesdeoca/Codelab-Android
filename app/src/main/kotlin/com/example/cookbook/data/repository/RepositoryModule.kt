package com.example.cookbook.data.repository

import com.example.cookbook.domain.repository.RecipeRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class RepositoryModule {
  @Binds
  @Singleton
  abstract fun bindRecipeRepository(impl: DefaultRecipeRepository): RecipeRepository
}
