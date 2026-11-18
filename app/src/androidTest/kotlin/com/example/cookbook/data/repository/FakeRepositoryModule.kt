package com.example.cookbook.data.repository

import com.example.cookbook.domain.repository.FakeRecipeRepository
import com.example.cookbook.domain.repository.FakeSettingsRepository
import com.example.cookbook.domain.repository.RecipeRepository
import com.example.cookbook.domain.repository.SettingsRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import javax.inject.Singleton

/**
 * Replaces [RepositoryModule] in every `@HiltAndroidTest`. The concrete fakes are singletons so a
 * test can inject one and share it with the ViewModel.
 */
@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [RepositoryModule::class])
object FakeRepositoryModule {
  @Provides @Singleton fun fakeRecipes(): FakeRecipeRepository = FakeRecipeRepository()

  @Provides fun recipes(fake: FakeRecipeRepository): RecipeRepository = fake

  @Provides @Singleton fun fakeSettings(): FakeSettingsRepository = FakeSettingsRepository()

  @Provides fun settings(fake: FakeSettingsRepository): SettingsRepository = fake
}
