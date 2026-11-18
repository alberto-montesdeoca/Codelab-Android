package com.example.cookbook.domain.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** In-memory [SettingsRepository]. [favouritesOnly] starts at [initialFavouritesOnly]. */
class FakeSettingsRepository(initialFavouritesOnly: Boolean = false) : SettingsRepository {
  private val stored = MutableStateFlow(initialFavouritesOnly)

  override val favouritesOnly: Flow<Boolean> = stored

  override suspend fun setFavouritesOnly(value: Boolean) {
    stored.value = value
  }
}
