package com.example.cookbook.domain.model

enum class Difficulty {
  EASY,
  MEDIUM,
  HARD,

  /**
   * The server sent a difficulty this version of the app does not know, or the user did not choose
   * one.
   */
  UNKNOWN,
}
