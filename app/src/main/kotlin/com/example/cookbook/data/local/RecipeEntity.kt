package com.example.cookbook.data.local

import androidx.room3.Entity
import androidx.room3.PrimaryKey
import com.example.cookbook.domain.model.Cuisine
import com.example.cookbook.domain.model.Difficulty
import com.example.cookbook.domain.model.Recipe
import com.example.cookbook.domain.model.RecipeId

@Entity(tableName = "recipes")
data class RecipeEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
)

// TODO: temporary defaults until the entity stores the full recipe (persistence step).
fun RecipeEntity.toDomain(): Recipe =
  Recipe(
    id = RecipeId(id),
    title = title,
    cuisine = Cuisine(""),
    difficulty = Difficulty.UNKNOWN,
    totalMinutes = 0,
    servings = 0,
    imageUrl = "",
    rating = 0.0,
  )
