package com.example.cookbook.data.network

/**
 * In-memory [CookbookApi] that serves [recipes] by `limit` and `skip`.
 *
 * `total` in every page is the list size unless [total] overrides it. A [total] larger than the list
 * makes the later pages empty. Every request is recorded in [requests]. [failOnCall] makes the nth
 * request (counting from 1) throw, so tests pass the real `IOException` or `HttpException` and
 * `safeApiCall`'s mapping runs.
 */
internal class FakeCookbookApi(
  private val recipes: List<RecipeDto> = emptyList(),
  private val total: Int? = null,
) : CookbookApi {
  data class Request(val limit: Int, val skip: Int)

  private val failures = mutableMapOf<Int, Exception>()
  private val recorded = mutableListOf<Request>()

  val requests: List<Request>
    get() = recorded.toList()

  fun failOnCall(call: Int, exception: Exception) {
    failures[call] = exception
  }

  override suspend fun getRecipes(limit: Int, skip: Int): RecipePageDto {
    recorded += Request(limit, skip)
    failures[recorded.size]?.let { throw it }
    return RecipePageDto(
      recipes = recipes.drop(skip).take(limit),
      total = total ?: recipes.size,
      skip = skip,
      limit = limit,
    )
  }
}

/** [count] recipes with zero-padded names (`Recipe 01`) and server ids from 1. */
internal fun fakeRecipeDtos(count: Int): List<RecipeDto> =
  (1..count).map { n ->
    RecipeDto(
      id = n.toLong(),
      name = "Recipe %02d".format(n),
      ingredients = listOf("Ingredient $n"),
      instructions = listOf("Step $n"),
      prepTimeMinutes = 10,
      cookTimeMinutes = 20,
      servings = 2,
      difficulty = "Easy",
      cuisine = "Italian",
      image = "https://example.com/$n.webp",
      rating = 4.0,
    )
  }
