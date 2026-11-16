package com.example.cookbook.data.network

import com.example.cookbook.domain.model.DataError
import com.example.cookbook.domain.model.DataResult
import java.io.IOException
import kotlinx.serialization.SerializationException
import retrofit2.HttpException

/**
 * Runs a Retrofit call and turns its known failures into a [DataResult].
 *
 * - [IOException] maps to [DataError.OFFLINE]. Timeouts and TLS failures are I/O errors too, so
 *   they map to OFFLINE as well.
 * - [HttpException] maps to [DataError.SERVER_ERROR]. Every non-2xx status does, 4xx included.
 * - [SerializationException] maps to [DataError.BAD_DATA].
 *
 * Nothing broader is caught, so a `CancellationException` or a programming error propagates.
 *
 * The helper does no dispatching of its own. It is main-safe for Retrofit suspend calls, which
 * Retrofit moves off the main thread. Any other work in [block] runs on the caller's dispatcher.
 */
internal suspend fun <T> safeApiCall(block: suspend () -> T): DataResult<T> =
  try {
    DataResult.Success(block())
  } catch (e: IOException) {
    DataResult.Failure(DataError.OFFLINE)
  } catch (e: HttpException) {
    DataResult.Failure(DataError.SERVER_ERROR)
  } catch (e: SerializationException) {
    DataResult.Failure(DataError.BAD_DATA)
  }
