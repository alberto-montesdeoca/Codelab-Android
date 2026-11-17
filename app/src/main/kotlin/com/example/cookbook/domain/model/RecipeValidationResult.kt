package com.example.cookbook.domain.model

/** Outcome of checking a new recipe. Only the first broken rule is reported. */
enum class RecipeValidationResult {
  /** Every rule passed. */
  VALID,

  /** The title is empty or whitespace only. */
  BLANK_TITLE,

  /** The title is longer than the allowed maximum. */
  TITLE_TOO_LONG,

  /** The total minutes fall outside the allowed range. */
  MINUTES_OUT_OF_RANGE,

  /** No ingredient holds any text. */
  NO_INGREDIENTS,
}
