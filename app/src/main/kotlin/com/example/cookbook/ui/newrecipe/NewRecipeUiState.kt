package com.example.cookbook.ui.newrecipe

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Stable
import com.example.cookbook.domain.model.RecipeValidationResult

/**
 * The new-recipe form in each stage of a save. Every stage carries the [form], so the screen stays
 * drawn while it closes.
 */
sealed interface NewRecipeUiState {
  val form: NewRecipeForm

  /** The user is filling the form in. */
  data class Editing(override val form: NewRecipeForm) : NewRecipeUiState

  /** The recipe is being written. */
  data class Saving(override val form: NewRecipeForm) : NewRecipeUiState

  /** The last save failed. The drafts are kept so the user can try again. */
  data class SaveFailed(override val form: NewRecipeForm) : NewRecipeUiState

  /** The recipe is stored, and the form is about to close. */
  data class Saved(override val form: NewRecipeForm) : NewRecipeUiState
}

/**
 * The form's [fields], with each error `null` while the field is untouched or valid, so the screen
 * shows the field's hint instead. [canSave] is `true` when every rule passes.
 */
data class NewRecipeForm(
  val fields: NewRecipeFields,
  val titleError: RecipeValidationResult? = null,
  val minutesError: RecipeValidationResult? = null,
  val ingredientsError: RecipeValidationResult? = null,
  val canSave: Boolean = false,
)

/**
 * The text of each field. The text fields edit these holders directly and synchronously, as the
 * Compose docs recommend, so fast typing never loses a character to a late state round trip. The
 * same instances live for the whole form; the ViewModel observes them to derive the rest of the
 * state.
 */
@Stable
class NewRecipeFields(
  val title: TextFieldState = TextFieldState(),
  val minutes: TextFieldState = TextFieldState(),
  val ingredients: TextFieldState = TextFieldState(),
  val steps: TextFieldState = TextFieldState(),
)
