package com.example.cookbook.ui.main

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.example.cookbook.domain.model.Recipe
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** UI tests for [com.example.cookbook.ui.main.MainScreen]. */
class MainScreenTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

  @Before
  fun setup() {
    composeTestRule.setContent { MainScreen(FAKE_DATA) }
  }

  @Test
  fun firstItem_exists() {
    FAKE_DATA.forEach { composeTestRule.onNodeWithText("Hello ${it.title} !").assertExists() }
  }
}

private val FAKE_DATA =
  listOf(Recipe(1, "Sample1"), Recipe(2, "Sample2"), Recipe(3, "Sample3"))
