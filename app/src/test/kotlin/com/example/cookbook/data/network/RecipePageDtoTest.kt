package com.example.cookbook.data.network

import org.junit.Assert.assertEquals
import org.junit.Test

class RecipePageDtoTest {
  private val json = NetworkModule.provideJson()

  @Test
  fun sampleResponse_decodesToExpectedValues() {
    val page = json.decodeFromString<RecipePageDto>(SAMPLE_JSON)

    assertEquals(EXPECTED_PAGE, page)
  }

  @Test
  fun sampleResponse_withUnknownFields_decodesToSameValues() {
    val withUnknownFields =
      SAMPLE_JSON
        .replaceFirst("\"total\": 100,", "\"total\": 100, \"nextCursor\": \"abc\",")
        .replaceFirst("\"id\": 1,", "\"id\": 1, \"isFavorite\": true, \"nutrition\": {\"fat\": 2},")

    val page = json.decodeFromString<RecipePageDto>(withUnknownFields)

    assertEquals(EXPECTED_PAGE, page)
  }
}
