package com.example.cookbook.domain.model

/** Outcome of a data operation: either the loaded [data] or a typed [DataError]. */
sealed interface DataResult<out T> {
  /** The operation succeeded and produced [data]. */
  data class Success<out T>(val data: T) : DataResult<T>

  /** The operation failed for the reason given by [error]. */
  data class Failure(val error: DataError) : DataResult<Nothing>
}

/** Every way a data operation can fail, as far as the rest of the app cares. */
enum class DataError {
  /** The device could not reach the server. Timeouts and TLS failures land here too. */
  OFFLINE,

  /** The server answered with a non-2xx status. 4xx responses land here too. */
  SERVER_ERROR,

  /** The server answered, but the body could not be decoded. */
  BAD_DATA,
}
