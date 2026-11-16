package com.example.cookbook.domain.model

/**
 * The **local** database id of a recipe. It is not the server id, which the data layer stores
 * separately.
 */
@JvmInline value class RecipeId(val value: Long)
