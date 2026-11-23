package com.example.cookbook.domain.repository

import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * In-memory [SettingsRepository]. [favouritesOnly] starts at [initialFavouritesOnly]. When
 * [writeFailure] is set, [setFavouritesOnly] throws it and changes nothing. It is off by default.
 */
class FakeSettingsRepository(initialFavouritesOnly: Boolean = false) : SettingsRepository {
  private val stored = MutableStateFlow(initialFavouritesOnly)

  var writeFailure: IOException? = null

  /** Every value passed to [setFavouritesOnly], including the ones whose write then fails. */
  val attemptedWrites = mutableListOf<Boolean>()

  override val favouritesOnly: Flow<Boolean> = stored

  override suspend fun setFavouritesOnly(value: Boolean) {
    attemptedWrites += value
    writeFailure?.let { throw it }
    stored.value = value
  }
}
