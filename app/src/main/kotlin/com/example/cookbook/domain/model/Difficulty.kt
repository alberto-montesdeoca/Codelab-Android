package com.example.cookbook.domain.model

enum class Difficulty {
  EASY,
  MEDIUM,
  HARD,

  /** The server sent a difficulty this version of the app does not know. */
  UNKNOWN,
}
