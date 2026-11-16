package com.example.cookbook.data.local

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

/**
 * A recipe row.
 *
 * [id] is the local identity. [remoteId] is the server id and is `null` for recipes created on the
 * device. Deleting a cuisine that still has recipes is rejected ([ForeignKey.RESTRICT]), so a
 * favourite or user-created recipe is never lost silently.
 *
 * [difficulty] is stored as text so the stored format does not depend on the domain enum.
 */
@Entity(
  tableName = "recipes",
  foreignKeys =
    [
      ForeignKey(
        entity = CuisineEntity::class,
        parentColumns = ["id"],
        childColumns = ["cuisine_id"],
        onDelete = ForeignKey.RESTRICT,
      )
    ],
  indices =
    [
      Index(value = ["cuisine_id"]),
      Index(value = ["remote_id"], unique = true),
    ],
)
data class RecipeEntity(
  @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "id") val id: Long = 0,
  @ColumnInfo(name = "remote_id") val remoteId: Long? = null,
  @ColumnInfo(name = "cuisine_id") val cuisineId: Long,
  @ColumnInfo(name = "title") val title: String,
  @ColumnInfo(name = "difficulty") val difficulty: String,
  @ColumnInfo(name = "prep_minutes") val prepMinutes: Int,
  @ColumnInfo(name = "cook_minutes") val cookMinutes: Int,
  @ColumnInfo(name = "servings") val servings: Int,
  @ColumnInfo(name = "image_url") val imageUrl: String,
  @ColumnInfo(name = "rating") val rating: Double,
  @ColumnInfo(name = "is_favourite", defaultValue = "0") val isFavourite: Boolean = false,
  @ColumnInfo(name = "created_by_user", defaultValue = "0") val createdByUser: Boolean = false,
)
