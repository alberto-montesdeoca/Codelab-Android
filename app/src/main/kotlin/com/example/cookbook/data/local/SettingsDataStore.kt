package com.example.cookbook.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.example.cookbook.data.dispatcher.IoDispatcher
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

/**
 * Stored as `datastore/settings.preferences_pb`. Renaming this or [FAVOURITES_ONLY_KEY] loses the
 * choice users already made.
 */
private const val SETTINGS_FILE_NAME = "settings"

internal val FAVOURITES_ONLY_KEY = booleanPreferencesKey("favourites_only")

/**
 * Opens the settings store on the file from [produceFile]. A corrupt file is replaced with an empty
 * one, so it reads as "nothing stored".
 *
 * Only one store may exist per file at a time. In the app, only [SettingsDataStoreModule] calls
 * this.
 */
internal fun createSettingsDataStore(
  scope: CoroutineScope,
  produceFile: () -> File,
): DataStore<Preferences> =
  PreferenceDataStoreFactory.create(
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
    scope = scope,
    produceFile = produceFile,
  )

@Module
@InstallIn(SingletonComponent::class)
internal object SettingsDataStoreModule {
  @Provides
  @Singleton
  fun provideSettingsDataStore(
    @ApplicationContext context: Context,
    @IoDispatcher ioDispatcher: CoroutineDispatcher,
  ): DataStore<Preferences> =
    createSettingsDataStore(CoroutineScope(ioDispatcher + SupervisorJob())) {
      context.preferencesDataStoreFile(SETTINGS_FILE_NAME)
    }
}
