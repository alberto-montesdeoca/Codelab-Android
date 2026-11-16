package com.example.cookbook.data.network

import retrofit2.http.GET
import retrofit2.http.Query

/** Retrofit service for the Cookbook backend (DummyJSON). */
internal interface CookbookApi {
  /**
   * One page of recipes.
   *
   * Passing `limit = 0` makes DummyJSON return every recipe, so callers must never do that.
   *
   * @param limit maximum number of recipes in the page.
   * @param skip number of recipes to skip before the page starts.
   */
  @GET("recipes")
  suspend fun getRecipes(@Query("limit") limit: Int, @Query("skip") skip: Int): RecipePageDto
}
