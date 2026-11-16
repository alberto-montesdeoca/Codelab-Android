package com.example.cookbook.data.local

import androidx.room3.Database
import androidx.room3.RoomDatabase

@Database(
  entities =
    [
      CuisineEntity::class,
      RecipeEntity::class,
      RecipeIngredientEntity::class,
      RecipeStepEntity::class,
    ],
  version = 2,
  exportSchema = true,
)
abstract class CookbookDatabase : RoomDatabase() {
  abstract fun cuisineDao(): CuisineDao

  abstract fun recipeDao(): RecipeDao
}
