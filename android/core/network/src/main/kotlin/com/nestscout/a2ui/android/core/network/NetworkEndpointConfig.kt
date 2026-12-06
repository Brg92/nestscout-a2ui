package com.nestscout.a2ui.android.core.network

import kotlinx.serialization.json.Json

internal val NetworkJson: Json = Json {
    ignoreUnknownKeys = false
    encodeDefaults = true
    explicitNulls = false
}

/**
 * Client-side endpoint configuration. Contains zero secrets or API keys;
 * all upstream model credentials remain strictly isolated on `:server`.
 */
data class NetworkEndpointConfig(
    val baseUrl: String = DEFAULT_EMULATOR_BASE_URL,
    val requestTimeoutMillis: Long = DEFAULT_REQUEST_TIMEOUT_MS,
    val sseSocketTimeoutMillis: Long = DEFAULT_SSE_SOCKET_TIMEOUT_MS,
) {
    init {
        require(baseUrl.isNotBlank()) { "baseUrl must not be blank" }
        require(requestTimeoutMillis > 0) { "requestTimeoutMillis must be positive" }
        require(sseSocketTimeoutMillis > 0) { "sseSocketTimeoutMillis must be positive" }
    }

    val normalizedBaseUrl: String = baseUrl.trimEnd('/')
    val streamEndpointUrl: String = "$normalizedBaseUrl/api/v1/ui/stream"
    val errorEndpointUrl: String = "$normalizedBaseUrl/api/v1/ui/error"

    companion object {
        const val DEFAULT_EMULATOR_BASE_URL = "http://10.0.2.2:8080"
        const val DEFAULT_REQUEST_TIMEOUT_MS = 30_000L
        const val DEFAULT_SSE_SOCKET_TIMEOUT_MS = 60_000L
    }
}

class A2uiNetworkException(
    message: String,
    val statusCode: Int? = null,
    cause: Throwable? = null,
) : RuntimeException(message, cause)
