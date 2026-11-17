package com.example.cookbook.domain.repository

import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
  /**
   * `true` when only favourite recipes should be listed. `false` until the user chooses, and also
   * when the stored choice cannot be read.
   *
   * If reading fails, the flow emits `false` once and then completes, so a later change is not
   * seen. Collect it again to pick the stored choice up.
   */
  val favouritesOnly: Flow<Boolean>

  /** Stores [value]. Throws [java.io.IOException] if the write fails. */
  suspend fun setFavouritesOnly(value: Boolean)
}
