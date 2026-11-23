package com.example.cookbook.ui.newrecipe

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.cookbook.R
import com.example.cookbook.domain.model.RecipeValidationResult
import com.example.cookbook.domain.usecase.ValidateRecipeUseCase.Companion.MAX_MINUTES
import com.example.cookbook.domain.usecase.ValidateRecipeUseCase.Companion.MAX_TITLE_LENGTH
import com.example.cookbook.domain.usecase.ValidateRecipeUseCase.Companion.MIN_MINUTES
import com.example.cookbook.ui.theme.CookbookTheme

private val TitleKeyboard =
  KeyboardOptions(
    capitalization = KeyboardCapitalization.Sentences,
    keyboardType = KeyboardType.Text,
    imeAction = ImeAction.Next,
  )

private val MinutesKeyboard =
  KeyboardOptions(
    autoCorrectEnabled = false,
    keyboardType = KeyboardType.Number,
    imeAction = ImeAction.Next,
  )

/** Enter adds a line, since each line is one item. */
private val LinesKeyboard =
  KeyboardOptions(
    capitalization = KeyboardCapitalization.Sentences,
    keyboardType = KeyboardType.Text,
    imeAction = ImeAction.Default,
  )

/**
 * The full-screen form for a new recipe. It draws [state], whose fields the text fields edit in
 * place, and reports Save and Close. Save is enabled only while every rule passes and no save is
 * running. The fields stay editable while saving.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewRecipeScreen(
  state: NewRecipeUiState,
  onSave: () -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val form = state.form
  val fields = form.fields
  val saveEnabled =
    form.canSave &&
      when (state) {
        is NewRecipeUiState.Editing,
        is NewRecipeUiState.SaveFailed -> true
        is NewRecipeUiState.Saving,
        is NewRecipeUiState.Saved -> false
      }
  Scaffold(
    modifier = modifier,
    topBar = {
      TopAppBar(
        title = { Text(text = stringResource(R.string.new_recipe)) },
        navigationIcon = {
          IconButton(onClick = onClose) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = stringResource(R.string.close),
            )
          }
        },
        actions = {
          TextButton(onClick = onSave, enabled = saveEnabled) {
            Text(text = stringResource(R.string.save))
          }
        },
      )
    },
  ) { innerPadding ->
    Column(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .consumeWindowInsets(innerPadding)
          .imePadding()
          .verticalScroll(rememberScrollState())
          .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      // Above the fields, so it stays in view when the form is long or the keyboard is open.
      if (state is NewRecipeUiState.SaveFailed) {
        Text(
          text = stringResource(R.string.save_failed),
          modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
          color = MaterialTheme.colorScheme.error,
          style = MaterialTheme.typography.bodyLarge,
        )
      }
      FormField(
        state = fields.title,
        label = stringResource(R.string.title_label),
        hint = stringResource(R.string.title_hint),
        error = form.titleError,
        keyboardOptions = TitleKeyboard,
        singleLine = true,
      )
      FormField(
        state = fields.minutes,
        label = stringResource(R.string.minutes_label),
        hint = stringResource(R.string.minutes_hint, MIN_MINUTES, MAX_MINUTES),
        error = form.minutesError,
        keyboardOptions = MinutesKeyboard,
        singleLine = true,
      )
      FormField(
        state = fields.ingredients,
        label = stringResource(R.string.ingredients_label),
        hint = stringResource(R.string.ingredients_hint),
        error = form.ingredientsError,
        keyboardOptions = LinesKeyboard,
        singleLine = false,
      )
      FormField(
        state = fields.steps,
        label = stringResource(R.string.steps_label),
        hint = stringResource(R.string.steps_hint),
        error = null,
        keyboardOptions = LinesKeyboard,
        singleLine = false,
      )
    }
  }
}

/**
 * One labelled field that edits [state] in place. Its supporting text is [hint] until [error] is
 * set, and then the error's message, which TalkBack also reads as the field's error. A multi-line
 * field starts three lines tall.
 */
@Composable
private fun FormField(
  state: TextFieldState,
  label: String,
  hint: String,
  error: RecipeValidationResult?,
  keyboardOptions: KeyboardOptions,
  singleLine: Boolean,
  modifier: Modifier = Modifier,
) {
  val errorMessage = error?.message()
  OutlinedTextField(
    state = state,
    modifier =
      modifier.fillMaxWidth().then(
        if (errorMessage != null) Modifier.semantics { error(errorMessage) } else Modifier
      ),
    label = { Text(text = label) },
    supportingText = { Text(text = errorMessage ?: hint) },
    isError = errorMessage != null,
    keyboardOptions = keyboardOptions,
    lineLimits =
      if (singleLine) {
        TextFieldLineLimits.SingleLine
      } else {
        TextFieldLineLimits.MultiLine(minHeightInLines = 3)
      },
  )
}

/** The message for a failed rule, or `null` for [RecipeValidationResult.VALID]. */
@Composable
private fun RecipeValidationResult.message(): String? =
  when (this) {
    RecipeValidationResult.VALID -> null
    RecipeValidationResult.BLANK_TITLE -> stringResource(R.string.error_blank_title)
    RecipeValidationResult.TITLE_TOO_LONG ->
      pluralStringResource(R.plurals.error_title_too_long, MAX_TITLE_LENGTH, MAX_TITLE_LENGTH)
    RecipeValidationResult.MINUTES_OUT_OF_RANGE ->
      stringResource(R.string.error_minutes_out_of_range, MIN_MINUTES, MAX_MINUTES)
    RecipeValidationResult.NO_INGREDIENTS -> stringResource(R.string.error_no_ingredients)
  }

/**
 * Sample forms for previews and tests. Each call builds new fields, because the text fields edit
 * them in place.
 */
internal object NewRecipeSamples {
  fun empty() = NewRecipeForm(fields = NewRecipeFields())

  fun valid() =
    NewRecipeForm(
      fields =
        NewRecipeFields(
          title = TextFieldState("Tomato soup"),
          minutes = TextFieldState("30"),
          ingredients = TextFieldState("4 tomatoes\n1 onion\nSalt"),
          steps = TextFieldState("Chop the vegetables\nSimmer for 20 minutes"),
        ),
      canSave = true,
    )

  fun withErrors() =
    NewRecipeForm(
      fields = NewRecipeFields(minutes = TextFieldState("0")),
      titleError = RecipeValidationResult.BLANK_TITLE,
      minutesError = RecipeValidationResult.MINUTES_OUT_OF_RANGE,
      ingredientsError = RecipeValidationResult.NO_INGREDIENTS,
    )
}

@Composable
private fun NewRecipeSample(state: NewRecipeUiState) {
  CookbookTheme {
    NewRecipeScreen(state = state, onSave = {}, onClose = {})
  }
}

@Preview(showBackground = true)
@Composable
private fun NewRecipeEmptyPreview() {
  NewRecipeSample(NewRecipeUiState.Editing(NewRecipeSamples.empty()))
}

@Preview(showBackground = true)
@Composable
private fun NewRecipeValidPreview() {
  NewRecipeSample(NewRecipeUiState.Editing(NewRecipeSamples.valid()))
}

@Preview(showBackground = true)
@Composable
private fun NewRecipeErrorsPreview() {
  NewRecipeSample(NewRecipeUiState.Editing(NewRecipeSamples.withErrors()))
}

@Preview(showBackground = true)
@Composable
private fun NewRecipeSavingPreview() {
  NewRecipeSample(NewRecipeUiState.Saving(NewRecipeSamples.valid()))
}

@Preview(showBackground = true)
@Composable
private fun NewRecipeSaveFailedPreview() {
  NewRecipeSample(NewRecipeUiState.SaveFailed(NewRecipeSamples.valid()))
}
