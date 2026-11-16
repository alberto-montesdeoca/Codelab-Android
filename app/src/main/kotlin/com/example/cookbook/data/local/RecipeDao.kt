package com.example.cookbook.data.local

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface RecipeDao {
  @Query("SELECT * FROM recipes ORDER BY title")
  fun observeAll(): Flow<List<RecipeEntity>>

  @Upsert
  suspend fun upsert(recipe: RecipeEntity)
}
