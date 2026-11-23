package com.example.cookbook.ui.newrecipe

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cookbook.domain.model.NewRecipe
import com.example.cookbook.domain.model.RecipeStorageException
import com.example.cookbook.domain.model.RecipeValidationResult
import com.example.cookbook.domain.repository.RecipeRepository
import com.example.cookbook.domain.usecase.ValidateRecipeUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Holds the new-recipe form. The screen edits the [NewRecipeFields] in place; this ViewModel
 * observes them, mirrors each text and an "edited" flag into [SavedStateHandle], so a half-filled
 * form survives process death, and derives the errors and Save from them. The save status is not
 * saved, so a restored form is [NewRecipeUiState.Editing].
 */
@HiltViewModel
class NewRecipeViewModel
@Inject
constructor(
  private val savedStateHandle: SavedStateHandle,
  private val repository: RecipeRepository,
  private val validate: ValidateRecipeUseCase,
) : ViewModel() {
  private val fields =
    NewRecipeFields(
      title = restoredField(KEY_TITLE),
      minutes = restoredField(KEY_MINUTES),
      ingredients = restoredField(KEY_INGREDIENTS),
      steps = restoredField(KEY_STEPS),
    )
  private val titleEdited = savedStateHandle.getMutableStateFlow(KEY_TITLE_EDITED, false)
  private val minutesEdited = savedStateHandle.getMutableStateFlow(KEY_MINUTES_EDITED, false)
  private val ingredientsEdited =
    savedStateHandle.getMutableStateFlow(KEY_INGREDIENTS_EDITED, false)
  private val saveStatus = MutableStateFlow(SaveStatus.IDLE)

  private val drafts = snapshotFlow { currentDrafts() }
  private val edited = combine(titleEdited, minutesEdited, ingredientsEdited, ::Edited)

  val uiState: StateFlow<NewRecipeUiState> =
    combine(drafts, edited, saveStatus, ::deriveState)
      .stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        // The current drafts, so a restored form shows its errors from the first frame.
        deriveState(currentDrafts(), currentEdited(), saveStatus.value),
      )

  init {
    watchEdits(fields.title, KEY_TITLE) { titleEdited.value = true }
    watchEdits(fields.minutes, KEY_MINUTES) { minutesEdited.value = true }
    watchEdits(fields.ingredients, KEY_INGREDIENTS) { ingredientsEdited.value = true }
    watchEdits(fields.steps, KEY_STEPS)
  }

  /**
   * Stores the recipe. Does nothing while a rule fails, while a save runs, or after one succeeded.
   * The guard reads the fields and the status, not [uiState], which trails them, so a quick second
   * tap cannot store the recipe twice.
   */
  fun onSave() {
    if (saveStatus.value == SaveStatus.SAVING || saveStatus.value == SaveStatus.SAVED) return
    val recipe = currentDrafts().toValidRecipe() ?: return
    saveStatus.value = SaveStatus.SAVING
    viewModelScope.launch {
      saveStatus.value =
        try {
          repository.addRecipe(recipe)
          SaveStatus.SAVED
        } catch (exception: RecipeStorageException) {
          SaveStatus.FAILED
        }
    }
  }

  private fun restoredField(key: String) = TextFieldState(savedStateHandle.get<String>(key) ?: "")

  /**
   * On every change to [field] after the first value: saves the text under [key], runs [onEdit],
   * and moves a failed save back to editing.
   */
  private fun watchEdits(field: TextFieldState, key: String, onEdit: () -> Unit = {}) {
    viewModelScope.launch {
      snapshotFlow { field.text.toString() }
        .drop(1)
        .collect { text ->
          savedStateHandle[key] = text
          onEdit()
          if (saveStatus.value == SaveStatus.FAILED) saveStatus.value = SaveStatus.IDLE
        }
    }
  }

  private fun currentDrafts() =
    Drafts(
      title = fields.title.text.toString(),
      minutes = fields.minutes.text.toString(),
      ingredients = fields.ingredients.text.toString(),
      steps = fields.steps.text.toString(),
    )

  private fun currentEdited() =
    Edited(titleEdited.value, minutesEdited.value, ingredientsEdited.value)

  private fun deriveState(drafts: Drafts, edited: Edited, status: SaveStatus): NewRecipeUiState {
    val form =
      NewRecipeForm(
        fields = fields,
        titleError = validate.title(drafts.title).shownIf(edited.title),
        minutesError = validate.minutes(drafts.minutes.toMinutes()).shownIf(edited.minutes),
        ingredientsError =
          validate.ingredients(drafts.ingredients.toLines()).shownIf(edited.ingredients),
        canSave = drafts.toValidRecipe() != null,
      )
    return when (status) {
      SaveStatus.IDLE -> NewRecipeUiState.Editing(form)
      SaveStatus.SAVING -> NewRecipeUiState.Saving(form)
      SaveStatus.FAILED -> NewRecipeUiState.SaveFailed(form)
      SaveStatus.SAVED -> NewRecipeUiState.Saved(form)
    }
  }

  /** The recipe to store, or `null` while any rule fails. The rule checks what gets stored. */
  private fun Drafts.toValidRecipe(): NewRecipe? {
    val totalMinutes = minutes.toMinutes() ?: return null
    val ingredientLines = ingredients.toLines()
    if (validate(title, totalMinutes, ingredientLines) != RecipeValidationResult.VALID) return null
    return NewRecipe(
      title = title.trim(),
      totalMinutes = totalMinutes,
      ingredients = ingredientLines,
      steps = steps.toLines(),
    )
  }

  private data class Drafts(
    val title: String,
    val minutes: String,
    val ingredients: String,
    val steps: String,
  )

  private data class Edited(val title: Boolean, val minutes: Boolean, val ingredients: Boolean)

  private enum class SaveStatus {
    IDLE,
    SAVING,
    FAILED,
    SAVED,
  }

  internal companion object {
    const val KEY_TITLE = "title"
    const val KEY_MINUTES = "minutes"
    const val KEY_INGREDIENTS = "ingredients"
    const val KEY_STEPS = "steps"
    const val KEY_TITLE_EDITED = "title_edited"
    const val KEY_MINUTES_EDITED = "minutes_edited"
    const val KEY_INGREDIENTS_EDITED = "ingredients_edited"
  }
}

/** A field's outcome, hidden until the user [edited] it, and `null` when it is valid. */
private fun RecipeValidationResult.shownIf(edited: Boolean): RecipeValidationResult? =
  takeIf { edited && it != RecipeValidationResult.VALID }

/** `null` when the text is not a whole number. */
private fun String.toMinutes(): Int? = trim().toIntOrNull()

/** One item per line, trimmed, with blank lines dropped. `lines()` handles `\r\n`. */
private fun String.toLines(): List<String> = lines().map { it.trim() }.filter { it.isNotEmpty() }
