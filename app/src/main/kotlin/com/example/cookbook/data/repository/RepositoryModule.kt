package com.example.cookbook.data.repository

import com.example.cookbook.domain.repository.RecipeRepository
import com.example.cookbook.domain.repository.SettingsRepository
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

  @Binds
  @Singleton
  abstract fun bindSettingsRepository(impl: DefaultSettingsRepository): SettingsRepository
}
