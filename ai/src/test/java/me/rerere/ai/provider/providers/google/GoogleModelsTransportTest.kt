package me.rerere.ai.provider.providers.google

import kotlinx.coroutines.runBlocking
import me.rerere.ai.provider.ModelType
import me.rerere.ai.provider.ProviderSetting
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test

class GoogleModelsTransportTest {
    @Test fun `catalog follows nextPageToken and only classifies generateContent as chat`() = runBlocking {
        val requests = mutableListOf<String?>()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            assertEquals("/v1beta/models", request.url.encodedPath)
            assertEquals("fixture-key", request.header("x-goog-api-key"))
            assertEquals("100", request.url.queryParameter("pageSize"))
            val token = request.url.queryParameter("pageToken")
            requests.add(token)
            val body = if (token == null) """{
                "models":[
                    {"name":"models/gemini-3-flash","supportedGenerationMethods":["generateContent"]},
                    {"name":"models/gemini-3-without-metadata"},
                    {"name":"models/gemini-embedding","supportedGenerationMethods":["embedContent"]}
                ],"nextPageToken":"page+2/="
            }""" else """{
                "models":[
                    {"name":"models/gemini-3-flash","supportedGenerationMethods":["generateContent"]},
                    {"name":"models/gemini-3.5-flash","supportedGenerationMethods":["generateContent"]}
                ],"nextPageToken":"page+2/="
            }"""
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(body.toResponseBody()).build()
        }.build()
        try {
            val models = GoogleProvider(client).listModels(ProviderSetting.Google(
                apiKey = "fixture-key", baseUrl = "https://gemini.invalid/v1beta/",
            ))
            assertEquals(listOf(null, "page+2/="), requests)
            assertEquals(listOf("gemini-3-flash", "gemini-embedding", "gemini-3.5-flash"), models.map { it.modelId })
            assertEquals(listOf(ModelType.CHAT, ModelType.EMBEDDING, ModelType.CHAT), models.map { it.type })
        } finally {
            client.connectionPool.evictAll()
            client.dispatcher.executorService.shutdownNow()
        }
    }
}
