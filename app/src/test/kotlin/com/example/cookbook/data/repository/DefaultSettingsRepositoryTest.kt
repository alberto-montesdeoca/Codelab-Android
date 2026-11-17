package com.example.cookbook.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.example.cookbook.data.local.createSettingsDataStore
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DefaultSettingsRepositoryTest {
  // A real file is deliberate: restart and corruption cannot be proven without one.
  @get:Rule val temporaryFolder = TemporaryFolder()

  private fun settingsFile() = File(temporaryFolder.root, "settings.preferences_pb")

  private fun repositoryOn(scope: CoroutineScope) =
    DefaultSettingsRepository(createSettingsDataStore(scope, ::settingsFile))

  @Test
  fun favouritesOnly_whenNothingStored_isFalse() = runTest {
    val repository = repositoryOn(backgroundScope)

    assertFalse(repository.favouritesOnly.first())
  }

  @Test
  fun setFavouritesOnly_emitsTheNewValue() = runTest {
    val repository = repositoryOn(backgroundScope)
    val observedTrue =
      async(start = CoroutineStart.UNDISPATCHED) { repository.favouritesOnly.first { it } }

    repository.setFavouritesOnly(true)

    assertTrue(observedTrue.await())
  }

  @Test
  fun favouritesOnly_afterRestart_isStillStored() = runTest {
    val firstScope = CoroutineScope(Job())
    try {
      repositoryOn(firstScope).setFavouritesOnly(true)
    } finally {
      // Wait for the first store to release the file, as a process restart would.
      firstScope.coroutineContext[Job]?.cancelAndJoin()
    }

    val second = repositoryOn(backgroundScope)

    assertTrue(second.favouritesOnly.first())
  }

  @Test
  fun favouritesOnly_whenReadFailsWithIoException_isFalse() = runTest {
    val repository = DefaultSettingsRepository(FailingDataStore(IOException("Disk read failed")))

    assertFalse(repository.favouritesOnly.first())
  }

  @Test
  fun favouritesOnly_afterReadFailure_emitsFalseThenCompletes() = runTest {
    val repository = DefaultSettingsRepository(FailingDataStore(IOException("Disk read failed")))

    assertEquals(listOf(false), repository.favouritesOnly.toList())
  }

  @Test
  fun favouritesOnly_whenReadFailsWithOtherError_propagates() = runTest {
    val failure = IllegalStateException("Bug in the store")
    val repository = DefaultSettingsRepository(FailingDataStore(failure))

    try {
      repository.favouritesOnly.first()
      fail("Expected the read error to propagate")
    } catch (error: IllegalStateException) {
      assertSame(failure, error)
    }
  }

  @Test
  fun setFavouritesOnly_whenWriteFails_throwsIoException() = runTest {
    val failure = IOException("Disk write failed")
    val repository = DefaultSettingsRepository(FailingDataStore(failure))

    try {
      repository.setFavouritesOnly(true)
      fail("Expected the write error to propagate")
    } catch (error: IOException) {
      assertSame(failure, error)
    }
  }

  @Test
  fun favouritesOnly_whenFileIsCorrupt_isFalse() = runTest {
    settingsFile().writeBytes(NOT_A_PREFERENCES_PROTOBUF)
    val repository = repositoryOn(backgroundScope)

    assertFalse(repository.favouritesOnly.first())
  }
}

/** Bytes that DataStore's preferences serializer cannot parse, so the file counts as corrupt. */
private val NOT_A_PREFERENCES_PROTOBUF = ByteArray(16) { 0xFF.toByte() }

/** A [DataStore] whose reads and writes both fail with [failure]. */
private class FailingDataStore(private val failure: Throwable) : DataStore<Preferences> {
  override val data: Flow<Preferences> = flow { throw failure }

  override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
    throw failure
}
