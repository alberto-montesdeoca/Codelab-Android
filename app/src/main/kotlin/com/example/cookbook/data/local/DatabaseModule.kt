package com.example.cookbook.data.local

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

  @Provides
  @Singleton
  fun provideDatabase(@ApplicationContext context: Context): CookbookDatabase =
    Room.databaseBuilder<CookbookDatabase>(context, "cookbook.db")
      .setDriver(BundledSQLiteDriver())
      .addMigrations(Migration1To2)
      .setQueryCoroutineContext(Dispatchers.IO)
      .build()

  @Provides fun provideRecipeDao(database: CookbookDatabase): RecipeDao = database.recipeDao()
}
