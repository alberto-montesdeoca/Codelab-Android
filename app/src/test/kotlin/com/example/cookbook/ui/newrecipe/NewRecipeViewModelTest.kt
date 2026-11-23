package com.example.cookbook.ui.newrecipe

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.SavedStateHandle
import com.example.cookbook.domain.model.NewRecipe
import com.example.cookbook.domain.model.RecipeStorageException
import com.example.cookbook.domain.model.RecipeValidationResult
import com.example.cookbook.domain.repository.FakeRecipeRepository
import com.example.cookbook.domain.usecase.ValidateRecipeUseCase
import com.example.cookbook.ui.MainDispatcherRule
import com.example.cookbook.ui.newrecipe.NewRecipeViewModel.Companion.KEY_MINUTES
import com.example.cookbook.ui.newrecipe.NewRecipeViewModel.Companion.KEY_MINUTES_EDITED
import com.example.cookbook.ui.newrecipe.NewRecipeViewModel.Companion.KEY_TITLE
import com.example.cookbook.ui.newrecipe.NewRecipeViewModel.Companion.KEY_TITLE_EDITED
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class NewRecipeViewModelTest {
  @get:Rule val mainDispatcherRule = MainDispatcherRule()

  private val repository = FakeRecipeRepository()

  @Test
  fun initialState_hasNoErrorsAndSaveDisabled() = runTest {
    val viewModel = collectedViewModel()

    assertEquals(
      NewRecipeUiState.Editing(NewRecipeForm(fields = viewModel.fields)),
      viewModel.uiState.value,
    )
  }

  @Test
  fun blankTitleAfterTyping_showsBlankTitle() = runTest {
    val viewModel = collectedViewModel()

    viewModel.fields.title.type("a")
    viewModel.fields.title.type("")

    assertEquals(RecipeValidationResult.BLANK_TITLE, viewModel.uiState.value.form.titleError)
  }

  @Test
  fun untouchedFields_showNoErrors() = runTest {
    val viewModel = collectedViewModel()

    viewModel.fields.title.type("Soup")

    val form = viewModel.uiState.value.form
    assertEquals(listOf(null, null), listOf(form.minutesError, form.ingredientsError))
  }

  @Test
  fun minutesWithLetters_isOutOfRange() = runTest {
    val viewModel = collectedViewModel()

    viewModel.fields.minutes.type("12a")

    assertEquals(
      RecipeValidationResult.MINUTES_OUT_OF_RANGE,
      viewModel.uiState.value.form.minutesError,
    )
  }

  @Test
  fun validForm_enablesSave() = runTest {
    val viewModel = collectedViewModel()

    viewModel.fillValidForm()

    assertTrue(viewModel.uiState.value.form.canSave)
  }

  @Test
  fun anyRuleFailing_disablesSave() = runTest {
    val viewModel = collectedViewModel()
    viewModel.fillValidForm()

    viewModel.fields.minutes.type("0")

    assertFalse(viewModel.uiState.value.form.canSave)
  }

  @Test
  fun save_storesTrimmedRecipeAndBecomesSaved() = runTest {
    val viewModel = collectedViewModel()
    viewModel.fields.title.type("Soup ")
    viewModel.fields.minutes.type("30")
    viewModel.fields.ingredients.type("water\n\n salt")
    viewModel.fields.steps.type("Boil")

    viewModel.onSave()

    assertEquals(
      listOf(NewRecipe("Soup", 30, listOf("water", "salt"), listOf("Boil"))),
      repository.addedRecipes,
    )
    assertTrue(viewModel.uiState.value is NewRecipeUiState.Saved)
  }

  @Test
  fun save_whileInvalid_storesNothing() = runTest {
    val viewModel = collectedViewModel()
    viewModel.fields.title.type("Soup")
    val before = viewModel.uiState.value

    viewModel.onSave()

    assertTrue(repository.addedRecipes.isEmpty())
  }

  @Test
  fun save_whileInvalid_keepsEditing() = runTest {
    val viewModel = collectedViewModel()
    viewModel.fields.title.type("Soup")
    val before = viewModel.uiState.value

    viewModel.onSave()

    assertEquals(before, viewModel.uiState.value)
  }

  @Test
  fun saveTwice_storesOnce() = runTest {
    val gate = CompletableDeferred<Unit>()
    repository.addRecipeGate = gate
    val viewModel = collectedViewModel()
    viewModel.fillValidForm()

    viewModel.onSave()
    viewModel.onSave()
    gate.complete(Unit)

    assertEquals(1, repository.addedRecipes.size)
  }

  @Test
  fun saveRunning_isSaving() = runTest {
    repository.addRecipeGate = CompletableDeferred()
    val viewModel = collectedViewModel()
    viewModel.fillValidForm()

    viewModel.onSave()

    assertTrue(viewModel.uiState.value is NewRecipeUiState.Saving)
  }

  @Test
  fun saveAfterSaved_storesNothingMore() = runTest {
    val viewModel = collectedViewModel()
    viewModel.fillValidForm()
    viewModel.onSave()
    check(viewModel.uiState.value is NewRecipeUiState.Saved)

    viewModel.onSave()

    assertEquals(1, repository.addedRecipes.size)
  }

  @Test
  fun saveAfterFailure_retriesAndBecomesSaved() = runTest {
    repository.addRecipeFailure = RecipeStorageException(IOException("disk full"))
    val viewModel = collectedViewModel()
    viewModel.fillValidForm()
    viewModel.onSave()
    check(viewModel.uiState.value is NewRecipeUiState.SaveFailed)
    repository.addRecipeFailure = null

    viewModel.onSave()

    assertTrue(viewModel.uiState.value is NewRecipeUiState.Saved)
  }

  @Test
  fun saveFailure_keepsDraftsAndShowsSaveFailed() = runTest {
    repository.addRecipeFailure = RecipeStorageException(IOException("disk full"))
    val viewModel = collectedViewModel()
    viewModel.fillValidForm()

    viewModel.onSave()

    val state = viewModel.uiState.value
    assertTrue(state is NewRecipeUiState.SaveFailed)
    assertEquals(listOf("Soup", "30", "water"), state.form.fields.texts().take(3))
  }

  @Test
  fun editAfterFailure_returnsToEditing() = runTest {
    repository.addRecipeFailure = RecipeStorageException(IOException("disk full"))
    val viewModel = collectedViewModel()
    viewModel.fillValidForm()
    viewModel.onSave()
    check(viewModel.uiState.value is NewRecipeUiState.SaveFailed)

    viewModel.fields.steps.type("Boil")

    assertTrue(viewModel.uiState.value is NewRecipeUiState.Editing)
  }

  @Test
  fun typing_savesTextAndEditedFlag() = runTest {
    val savedStateHandle = SavedStateHandle()
    val viewModel = collectedViewModel(savedStateHandle)

    viewModel.fields.title.type("Soup")

    assertEquals(
      "Soup" to true,
      savedStateHandle.get<String>(KEY_TITLE) to savedStateHandle.get<Boolean>(KEY_TITLE_EDITED),
    )
  }

  @Test
  fun drafts_restoreFromSavedStateHandle() = runTest {
    val savedStateHandle =
      SavedStateHandle(
        mapOf(
          KEY_TITLE to "Soup",
          KEY_MINUTES to "0",
          KEY_TITLE_EDITED to true,
          KEY_MINUTES_EDITED to true,
        )
      )

    val viewModel = collectedViewModel(savedStateHandle)

    val state = viewModel.uiState.value
    assertTrue(state is NewRecipeUiState.Editing)
    assertEquals(listOf("Soup", "0", "", ""), state.form.fields.texts())
    assertEquals(RecipeValidationResult.MINUTES_OUT_OF_RANGE, state.form.minutesError)
    assertNull(state.form.ingredientsError)
  }

  private val NewRecipeViewModel.fields: NewRecipeFields
    get() = uiState.value.form.fields

  private fun NewRecipeViewModel.fillValidForm() {
    fields.title.type("Soup")
    fields.minutes.type("30")
    fields.ingredients.type("water")
  }

  /**
   * Replaces the text, as typing does, and sends the snapshot apply notification that Compose
   * sends once per frame in the app, so `snapshotFlow` sees the change.
   */
  private fun TextFieldState.type(text: String) {
    setTextAndPlaceCursorAtEnd(text)
    Snapshot.sendApplyNotifications()
  }

  private fun NewRecipeFields.texts() =
    listOf(title, minutes, ingredients, steps).map { it.text.toString() }

  /** Starts the `WhileSubscribed` sharing, which only runs while something collects. */
  @OptIn(ExperimentalCoroutinesApi::class)
  private fun TestScope.collectedViewModel(
    savedStateHandle: SavedStateHandle = SavedStateHandle()
  ): NewRecipeViewModel {
    val viewModel = NewRecipeViewModel(savedStateHandle, repository, ValidateRecipeUseCase())
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
    return viewModel
  }
}
