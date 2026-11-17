package com.example.cookbook.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import com.example.cookbook.data.local.FAVOURITES_ONLY_KEY
import com.example.cookbook.domain.repository.SettingsRepository
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

internal class DefaultSettingsRepository
@Inject
constructor(private val dataStore: DataStore<Preferences>) : SettingsRepository {
  // Only IOException is caught, so cancellation and bugs still propagate.
  override val favouritesOnly: Flow<Boolean> =
    dataStore.data
      .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
      .map { preferences -> preferences[FAVOURITES_ONLY_KEY] ?: false }

  override suspend fun setFavouritesOnly(value: Boolean) {
    dataStore.edit { preferences -> preferences[FAVOURITES_ONLY_KEY] = value }
  }
}
