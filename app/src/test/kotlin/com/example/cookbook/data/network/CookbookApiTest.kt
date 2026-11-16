package com.example.cookbook.data.network

import com.example.cookbook.BuildConfig
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException

class CookbookApiTest {
  private val json = NetworkModule.provideJson()

  @Test
  fun getRecipes_withStubbedResponse_returnsPage() = runTest {
    val api = api(StubInterceptor(code = 200, body = SAMPLE_JSON))

    val page = api.getRecipes(limit = 30, skip = 0)

    assertEquals(EXPECTED_PAGE, page)
  }

  @Test
  fun getRecipes_sendsLimitAndSkipAsQueryParameters() = runTest {
    val stub = StubInterceptor(code = 200, body = SAMPLE_JSON)

    api(stub).getRecipes(limit = 10, skip = 20)

    val request = checkNotNull(stub.lastRequest)
    assertEquals("GET", request.method)
    assertEquals("/recipes", request.url.encodedPath)
    assertEquals("10", request.url.queryParameter("limit"))
    assertEquals("20", request.url.queryParameter("skip"))
  }

  @Test
  fun provideRetrofit_withHttpBaseUrl_throws() {
    assertThrows(IllegalArgumentException::class.java) {
      NetworkModule.provideRetrofit(OkHttpClient(), json, "http://dummyjson.com/")
    }
  }

  @Test
  fun provideRetrofit_withUppercaseHttpBaseUrl_throws() {
    assertThrows(IllegalArgumentException::class.java) {
      NetworkModule.provideRetrofit(OkHttpClient(), json, "HTTP://dummyjson.com/")
    }
  }

  @Test
  fun provideRetrofit_withMalformedBaseUrl_throws() {
    assertThrows(IllegalArgumentException::class.java) {
      NetworkModule.provideRetrofit(OkHttpClient(), json, "not a url")
    }
  }

  @Test
  fun provideRetrofit_withProductionBaseUrl_usesHttps() {
    val retrofit =
      NetworkModule.provideRetrofit(OkHttpClient(), json, NetworkModule.provideBaseUrl())

    assertTrue(retrofit.baseUrl().isHttps)
  }

  @Test
  fun getRecipes_withServerError_throwsHttpException() = runTest {
    val api = api(StubInterceptor(code = 500, body = "{}"))

    val error =
      try {
        api.getRecipes(limit = 30, skip = 0)
        null
      } catch (e: HttpException) {
        e
      }

    assertTrue("Expected HttpException but got $error", error != null)
    assertEquals(500, error?.code())
  }

  private fun api(stub: StubInterceptor): CookbookApi {
    val client = OkHttpClient.Builder().addInterceptor(stub).build()
    return NetworkModule.provideCookbookApi(NetworkModule.provideRetrofit(client, json, BuildConfig.API_BASE_URL))
  }
}

/** Answers every call with a canned response and remembers the request it saw. */
private class StubInterceptor(private val code: Int, private val body: String) : Interceptor {
  private val recorded = AtomicReference<Request?>(null)

  val lastRequest: Request?
    get() = recorded.get()

  override fun intercept(chain: Interceptor.Chain): Response {
    recorded.set(chain.request())
    return Response.Builder()
      .request(chain.request())
      .protocol(Protocol.HTTP_1_1)
      .code(code)
      .message("stub")
      .body(body.toResponseBody("application/json".toMediaType()))
      .build()
  }
}
