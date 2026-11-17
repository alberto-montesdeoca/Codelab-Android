package com.example.cookbook.data.local

/** A recipe as the server sent it, with its cuisine name and ingredient and step text in order. */
data class ServerRecipe(
  val remoteId: Long,
  val cuisineName: String,
  val title: String,
  val difficulty: String,
  val prepMinutes: Int,
  val cookMinutes: Int,
  val servings: Int,
  val imageUrl: String,
  val rating: Double,
  val ingredients: List<String>,
  val steps: List<String>,
)
