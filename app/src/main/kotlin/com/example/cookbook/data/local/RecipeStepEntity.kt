package com.example.cookbook.data.local

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

/** One preparation step of a recipe. [position] keeps the order and is unique per recipe. */
@Entity(
  tableName = "recipe_steps",
  foreignKeys =
    [
      ForeignKey(
        entity = RecipeEntity::class,
        parentColumns = ["id"],
        childColumns = ["recipe_id"],
        onDelete = ForeignKey.CASCADE,
      )
    ],
  indices = [Index(value = ["recipe_id", "position"], unique = true)],
)
data class RecipeStepEntity(
  @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "id") val id: Long = 0,
  @ColumnInfo(name = "recipe_id") val recipeId: Long,
  @ColumnInfo(name = "position") val position: Int,
  @ColumnInfo(name = "text") val text: String,
)
