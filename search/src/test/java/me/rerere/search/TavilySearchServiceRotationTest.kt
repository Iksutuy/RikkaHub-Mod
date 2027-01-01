package me.rerere.search

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import me.rerere.ai.util.KeyRoulette
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class TavilySearchServiceRotationTest {
    private val previousClient = SearchService.httpClient
    private val previousKeyRoulette = SearchService.keyRoulette

    @After
    fun tearDown() {
        SearchService.httpClient = previousClient
        SearchService.keyRoulette = previousKeyRoulette
    }

    @Test
    fun `search and scrape take a fresh key from the roulette for every request`() = runBlocking {
        val requests = mutableListOf<Request>()
        SearchService.httpClient = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            requests += request
            val body = if (request.url.encodedPath == "/extract") {
                """{"results":[{"url":"https://example.com","raw_content":"page"}]}"""
            } else {
                """{"query":"kotlin","results":[{"title":"Kotlin","url":"https://example.com","content":"page","score":0.9}]}"""
            }
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(body.toResponseBody())
                .build()
        }.build()

        val rouletteCalls = mutableListOf<Pair<String, String>>()
        SearchService.keyRoulette = object : KeyRoulette {
            private var index = 0

            override fun next(keys: String, providerId: String): String {
                rouletteCalls += keys to providerId
                val keyList = keys.split("\n")
                return keyList[index++ % keyList.size]
            }
        }

        val options = SearchServiceOptions.TavilyOptions(apiKey = "key-a\nkey-b")
        val searchParams = buildJsonObject { put("query", "kotlin") }
        val scrapeParams = buildJsonObject { put("url", "https://example.com") }

        TavilySearchService.search(searchParams, SearchCommonOptions(), options).getOrThrow()
        TavilySearchService.search(searchParams, SearchCommonOptions(), options).getOrThrow()
        TavilySearchService.scrape(scrapeParams, SearchCommonOptions(), options).getOrThrow()

        assertEquals(
            listOf("Bearer key-a", "Bearer key-b", "Bearer key-a"),
            requests.map { it.header("Authorization") },
        )
        assertEquals(3, rouletteCalls.size)
        assertEquals("key-a\nkey-b" to options.id.toString(), rouletteCalls.first())
    }
}
