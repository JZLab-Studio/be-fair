package dev.jakubzika.befair.data.repository

import dev.jakubzika.befair.data.network.configureBaseUrl
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngineBase
import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.callContext
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.Headers
import io.ktor.http.HttpProtocolVersion
import io.ktor.http.HttpStatusCode
import io.ktor.util.date.GMTDate
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.InternalAPI
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(InternalAPI::class)
private class RecordingEngine : HttpClientEngineBase("recording") {
    override val config = HttpClientEngineConfig()
    val urls = mutableListOf<String>()

    override suspend fun execute(data: HttpRequestData): HttpResponseData {
        urls += data.url.toString()
        return HttpResponseData(
            HttpStatusCode.OK, GMTDate(), Headers.Empty, HttpProtocolVersion.HTTP_1_1,
            ByteReadChannel(ByteArray(1)), callContext(),
        )
    }
}

class BaseUrlTest {
    @Test
    fun `repositories send requests to the configured base url`() = runTest {
        val engine = RecordingEngine()
        val client = HttpClient(engine) {
            expectSuccess = true
            configureBaseUrl("https://api.example.test")
        }
        ProfilePictureRepositoryImpl(client).refresh()
        assertEquals(listOf("https://api.example.test/api/settings/profile-picture"), engine.urls)
    }
}
