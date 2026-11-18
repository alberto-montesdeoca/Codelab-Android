package com.example.cookbook.data.local

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.example.cookbook.data.dispatcher.IoDispatcher
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

  @Provides
  @Singleton
  fun provideDatabase(
    @ApplicationContext context: Context,
    @IoDispatcher ioDispatcher: CoroutineDispatcher,
  ): CookbookDatabase =
    Room.databaseBuilder<CookbookDatabase>(context, "cookbook.db")
      .setDriver(BundledSQLiteDriver())
      .addMigrations(Migration1To2)
      .setQueryCoroutineContext(ioDispatcher)
      .build()

  @Provides fun provideRecipeDao(database: CookbookDatabase): RecipeDao = database.recipeDao()
}
