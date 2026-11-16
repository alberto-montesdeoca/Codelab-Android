package com.example.cookbook.data.local

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query

@Dao
interface CuisineDao {
  /** Throws when a cuisine with the same name (ignoring case) already exists. */
  @Insert suspend fun insert(cuisine: CuisineEntity): Long

  /** Throws and changes nothing while any recipe still references the cuisine. */
  @Query("DELETE FROM cuisines WHERE id = :cuisineId") suspend fun delete(cuisineId: Long)
}
