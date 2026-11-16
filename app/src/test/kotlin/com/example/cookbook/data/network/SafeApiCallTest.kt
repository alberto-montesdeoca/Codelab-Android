package com.example.cookbook.data.network

import com.example.cookbook.BuildConfig
import com.example.cookbook.domain.model.DataError
import com.example.cookbook.domain.model.DataResult
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class SafeApiCallTest {
  private val json = NetworkModule.provideJson()

  @Test
  fun getRecipes_withNoConnection_returnsOffline() = runTest {
    val api = api(ScriptedInterceptor.failing(UnknownHostException("no network")))

    val result = safeApiCall { api.getRecipes(limit = 30, skip = 0) }

    assertEquals(DataResult.Failure(DataError.OFFLINE), result)
  }

  @Test
  fun getRecipes_withServerError_returnsServerError() = runTest {
    val api = api(ScriptedInterceptor.responding(code = 500, body = "{}"))

    val result = safeApiCall { api.getRecipes(limit = 30, skip = 0) }

    assertEquals(DataResult.Failure(DataError.SERVER_ERROR), result)
  }

  @Test
  fun getRecipes_withNotFound_returnsServerError() = runTest {
    val api = api(ScriptedInterceptor.responding(code = 404, body = "{}"))

    val result = safeApiCall { api.getRecipes(limit = 30, skip = 0) }

    assertEquals(DataResult.Failure(DataError.SERVER_ERROR), result)
  }

  @Test
  fun getRecipes_withTimeout_returnsOffline() = runTest {
    val api = api(ScriptedInterceptor.failing(SocketTimeoutException("timed out")))

    val result = safeApiCall { api.getRecipes(limit = 30, skip = 0) }

    assertEquals(DataResult.Failure(DataError.OFFLINE), result)
  }

  @Test
  fun getRecipes_withMalformedJson_returnsBadData() = runTest {
    val api = api(ScriptedInterceptor.responding(code = 200, body = """{"recipes":["""))

    val result = safeApiCall { api.getRecipes(limit = 30, skip = 0) }

    assertEquals(DataResult.Failure(DataError.BAD_DATA), result)
  }

  @Test
  fun getRecipes_withValidResponse_returnsSuccess() = runTest {
    val api = api(ScriptedInterceptor.responding(code = 200, body = SAMPLE_JSON))

    val result = safeApiCall { api.getRecipes(limit = 30, skip = 0) }

    assertEquals(DataResult.Success(EXPECTED_PAGE), result)
  }

  @Test
  fun safeApiCall_whenCancelled_propagatesCancellation() = runTest {
    val thrown = CancellationException("cancelled")

    val caught =
      try {
        safeApiCall<Unit> { throw thrown }
        null
      } catch (e: CancellationException) {
        e
      }

    assertSame(thrown, caught)
  }

  @Test
  fun safeApiCall_whenUnexpectedExceptionThrown_propagatesIt() = runTest {
    val thrown = IllegalStateException("unexpected")

    val caught =
      try {
        safeApiCall<Unit> { throw thrown }
        null
      } catch (e: IllegalStateException) {
        e
      }

    assertSame(thrown, caught)
  }

  private fun api(stub: ScriptedInterceptor): CookbookApi {
    val client = OkHttpClient.Builder().addInterceptor(stub).build()
    return NetworkModule.provideCookbookApi(
      NetworkModule.provideRetrofit(client, json, BuildConfig.API_BASE_URL)
    )
  }
}

/** Either throws an [IOException] or answers with a canned response, for every call. */
private class ScriptedInterceptor private constructor(
  private val failure: IOException?,
  private val code: Int,
  private val body: String,
) : Interceptor {
  override fun intercept(chain: Interceptor.Chain): Response {
    failure?.let { throw it }
    return Response.Builder()
      .request(chain.request())
      .protocol(Protocol.HTTP_1_1)
      .code(code)
      .message("stub")
      .body(body.toResponseBody("application/json".toMediaType()))
      .build()
  }

  companion object {
    fun failing(failure: IOException) = ScriptedInterceptor(failure, code = 0, body = "")

    fun responding(code: Int, body: String) = ScriptedInterceptor(failure = null, code, body)
  }
}
