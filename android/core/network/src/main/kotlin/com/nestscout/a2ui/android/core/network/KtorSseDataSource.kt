package com.nestscout.a2ui.android.core.network

import com.nestscout.a2ui.android.core.security.PayloadSanitizer
import com.nestscout.a2ui.contract.protocol.A2uiWireEvent
import com.nestscout.a2ui.contract.protocol.UiStreamRequest
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.accept
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import io.ktor.utils.io.readUTF8Line
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.SerializationException

/**
 * Progressive SSE (`text/event-stream`) client reading `POST /api/v1/ui/stream` incrementally
 * without buffering the entire response in memory.
 */
class KtorSseDataSource(
    private val config: NetworkEndpointConfig = NetworkEndpointConfig(),
    private val httpClient: HttpClient = createDefaultSseHttpClient(config),
    private val payloadSanitizer: PayloadSanitizer = PayloadSanitizer(),
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : A2uiStreamDataSource {

    override fun stream(request: UiStreamRequest): Flow<A2uiStreamEmission> = flow {
        require(request.sessionId.isNotBlank()) { "sessionId must not be blank" }

        val encodedBody = NetworkJson.encodeToString(UiStreamRequest.serializer(), request)

        httpClient.preparePost(config.streamEndpointUrl) {
            contentType(ContentType.Application.Json)
            accept(ContentType.Text.EventStream)
            setBody(encodedBody)
        }.execute { response ->
            if (!response.status.isSuccess()) {
                val errorSnippet = runCatching { response.bodyAsText().take(MAX_ERROR_SNIPPET_CHARS) }
                    .getOrDefault("")
                throw A2uiNetworkException(
                    message = "SSE stream request failed with HTTP ${response.status.value}: $errorSnippet",
                    statusCode = response.status.value,
                )
            }

            val channel = response.bodyAsChannel()
            val dataLines = mutableListOf<String>()
            var pendingEventBytes = 0
            var sequence = 0

            suspend fun flushPendingEvent() {
                if (dataLines.isEmpty()) return
                val payload = dataLines.joinToString("\n").trim()
                dataLines.clear()
                pendingEventBytes = 0
                if (payload.isEmpty()) return

                val decoded = try {
                    NetworkJson.decodeFromString(A2uiWireEvent.serializer(), payload)
                } catch (e: SerializationException) {
                    throw A2uiNetworkException("Malformed A2UI SSE data payload: ${e.message}", cause = e)
                }

                sequence += 1
                emit(
                    sanitizeToEmission(
                        sequenceNumber = sequence,
                        rawEvent = decoded,
                        capabilities = request.capabilities,
                        sanitizer = payloadSanitizer,
                        rawPayload = payload,
                    ),
                )
            }

            while (!channel.isClosedForRead) {
                currentCoroutineContext().ensureActive()
                val line = channel.readUTF8Line(max = MAX_SSE_LINE_CHARS) ?: break
                if (line.length >= MAX_SSE_LINE_CHARS) {
                    throw A2uiNetworkException("SSE line exceeded max allowed length ($MAX_SSE_LINE_CHARS chars)")
                }

                when {
                    line.isEmpty() -> flushPendingEvent()
                    line.startsWith(":") -> Unit
                    line.startsWith("data:") -> {
                        val value = line.removePrefix("data:").let {
                            if (it.startsWith(" ")) it.drop(1) else it
                        }
                        pendingEventBytes += value.length
                        if (pendingEventBytes > MAX_SSE_EVENT_BYTES) {
                            throw A2uiNetworkException("SSE event exceeded max allowed size ($MAX_SSE_EVENT_BYTES bytes)")
                        }
                        dataLines += value
                    }
                    line.startsWith("id:") || line.startsWith("event:") || line.startsWith("retry:") -> Unit
                }
            }

            flushPendingEvent()
        }
    }.flowOn(dispatcher)

    companion object {
        private const val MAX_ERROR_SNIPPET_CHARS = 240
        const val MAX_SSE_LINE_CHARS = 64 * 1024
        const val MAX_SSE_EVENT_BYTES = 256 * 1024

        fun createDefaultSseHttpClient(config: NetworkEndpointConfig = NetworkEndpointConfig()): HttpClient =
            HttpClient(CIO) {
                install(ContentNegotiation) {
                    json(NetworkJson)
                }
                install(HttpTimeout) {
                    requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                    socketTimeoutMillis = config.sseSocketTimeoutMillis
                }
            }

        fun createDefaultHttpClient(config: NetworkEndpointConfig = NetworkEndpointConfig()): HttpClient =
            HttpClient(CIO) {
                install(ContentNegotiation) {
                    json(NetworkJson)
                }
                install(HttpTimeout) {
                    requestTimeoutMillis = config.requestTimeoutMillis
                    socketTimeoutMillis = config.requestTimeoutMillis
                }
            }
    }
}
