package com.example.cookbook.data.local

import androidx.room3.Database
import androidx.room3.RoomDatabase

@Database(entities = [RecipeEntity::class], version = 1, exportSchema = true)
abstract class CookbookDatabase : RoomDatabase() {
  abstract fun recipeDao(): RecipeDao
}
