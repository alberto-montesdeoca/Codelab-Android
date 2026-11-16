package com.example.cookbook.data.local

import androidx.room3.Entity
import androidx.room3.PrimaryKey
import com.example.cookbook.domain.model.Recipe

@Entity(tableName = "recipes")
data class RecipeEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
)

fun RecipeEntity.toDomain(): Recipe = Recipe(id = id, title = title)
