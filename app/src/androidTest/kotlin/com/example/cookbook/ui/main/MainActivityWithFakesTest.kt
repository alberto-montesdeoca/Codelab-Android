package com.example.cookbook.ui.main

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.cookbook.MainActivity
import com.example.cookbook.domain.model.sampleRecipe
import com.example.cookbook.domain.repository.FakeRecipeRepository
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import javax.inject.Inject
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Runs the real [MainActivity] and `hiltViewModel()` on the in-memory fakes. */
@HiltAndroidTest
class MainActivityWithFakesTest {

  @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)

  @get:Rule(order = 1) val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Inject lateinit var fakeRecipes: FakeRecipeRepository

  @Before
  fun setup() {
    hiltRule.inject()
  }

  @Test
  fun recipesInFake_appearOnRecipeList() {
    fakeRecipes.setRecipes(listOf(sampleRecipe(1, "Sample1"), sampleRecipe(2, "Sample2")))

    composeTestRule.waitUntil(timeoutMillis = 5_000) {
      composeTestRule.onAllNodesWithText("Sample1").fetchSemanticsNodes().isNotEmpty() &&
        composeTestRule.onAllNodesWithText("Sample2").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithText("Sample1").assertIsDisplayed()
  }

  @OptIn(ExperimentalTestApi::class)
  @Test
  fun filterSwitch_hidesNonFavourites() {
    fakeRecipes.setRecipes(
      listOf(sampleRecipe(1, "Pasta", isFavourite = true), sampleRecipe(2, "Soup"))
    )
    composeTestRule.waitUntil(timeoutMillis = 5_000) {
      composeTestRule.onAllNodesWithText("Soup").fetchSemanticsNodes().isNotEmpty()
    }

    composeTestRule.onNodeWithText("Favourites only").performClick()
    composeTestRule.waitUntilDoesNotExist(hasText("Soup"), timeoutMillis = 5_000)

    composeTestRule.onNodeWithText("Pasta").assertIsDisplayed()
    composeTestRule.onNodeWithText("2 recipes").assertIsDisplayed()
  }
}
