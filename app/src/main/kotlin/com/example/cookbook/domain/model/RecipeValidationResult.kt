package com.example.cookbook.domain.model

/**
 * Outcome of checking a new recipe. The combined check reports only the first broken rule. A
 * per-field check reports that field's outcome: [VALID] or that field's failure.
 */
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
