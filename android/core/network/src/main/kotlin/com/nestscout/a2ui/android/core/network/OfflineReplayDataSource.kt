package com.nestscout.a2ui.android.core.network

import android.content.res.AssetManager
import com.nestscout.a2ui.android.core.security.PayloadSanitizer
import com.nestscout.a2ui.contract.protocol.A2uiWireEvent
import com.nestscout.a2ui.contract.protocol.UiStreamRequest
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.SerializationException
import java.io.InputStream

enum class ReplayScenario(val assetFileName: String) {
    SEARCH_V2_PROGRESSIVE("replay/search_v2_progressive.jsonl"),
    SEARCH_V1_DOWNGRADE("replay/search_v1_downgrade.jsonl"),
    COMPARISON_V2("replay/comparison_v2.jsonl"),
    FILTER_REFINE_V2("replay/filter_refine_v2.jsonl"),
    VISIT_REQUEST_V2("replay/visit_request_v2.jsonl"),
    MALFORMED_ATTACK_V2("replay/malformed_attack_v2.jsonl"),
}

fun interface ReplayAssetLoader {
    fun open(relativeAssetPath: String): InputStream

    companion object {
        fun fromAndroidAssets(assetManager: AssetManager): ReplayAssetLoader =
            ReplayAssetLoader { path -> assetManager.open(path) }

        fun fromClasspath(
            classLoader: ClassLoader = OfflineReplayDataSource::class.java.classLoader!!,
        ): ReplayAssetLoader = ReplayAssetLoader { path ->
            classLoader.getResourceAsStream(path)
                ?: throw IllegalArgumentException("Replay fixture not found on classpath: $path")
        }
    }
}

/**
 * Deterministic offline JSONL replay source used by the A2UI Inspector, UI tests,
 * and Macrobenchmark / Baseline Profile generation without requiring a live backend.
 */
class OfflineReplayDataSource(
    private val assetLoader: ReplayAssetLoader,
    private val payloadSanitizer: PayloadSanitizer = PayloadSanitizer(),
    private val interFrameDelayMillis: Long = 0L,
    private val forcedScenario: ReplayScenario? = null,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : A2uiStreamDataSource {

    override fun stream(request: UiStreamRequest): Flow<A2uiStreamEmission> = flow {
        require(request.sessionId.isNotBlank()) { "sessionId must not be blank" }
        val scenario = forcedScenario ?: selectScenario(request)
        val rawLines = assetLoader.open(scenario.assetFileName)
            .bufferedReader(Charsets.UTF_8)
            .use { reader ->
                reader.readLines()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() && !it.startsWith("#") }
            }

        if (rawLines.isEmpty()) {
            throw A2uiNetworkException("Offline replay fixture '${scenario.assetFileName}' is empty")
        }

        rawLines.forEachIndexed { idx, line ->
            if (idx > 0 && interFrameDelayMillis > 0L) {
                delay(interFrameDelayMillis)
            }
            val decoded = try {
                NetworkJson.decodeFromString(A2uiWireEvent.serializer(), line)
            } catch (e: SerializationException) {
                throw A2uiNetworkException(
                    "Invalid JSONL frame at line ${idx + 1} in '${scenario.assetFileName}': ${e.message}",
                    cause = e,
                )
            }
            emit(
                sanitizeToEmission(
                    sequenceNumber = idx + 1,
                    rawEvent = decoded,
                    capabilities = request.capabilities,
                    sanitizer = payloadSanitizer,
                    rawPayload = line,
                ),
            )
        }
    }.flowOn(dispatcher)

    fun selectScenario(request: UiStreamRequest): ReplayScenario {
        if (!request.capabilities.supportsV2()) {
            return ReplayScenario.SEARCH_V1_DOWNGRADE
        }

        val actionName = request.actionEvent?.actionName?.lowercase().orEmpty()
        val queryLower = request.query.lowercase()

        return when {
            actionName.contains("visit") ||
                queryLower.contains("visita") ||
                queryLower.contains("prenota") -> ReplayScenario.VISIT_REQUEST_V2

            actionName.contains("compare") ||
                queryLower.contains("confront") -> ReplayScenario.COMPARISON_V2

            actionName.contains("filter") ||
                actionName.contains("refine") ||
                queryLower.contains("filtra") ||
                queryLower.contains("affina") -> ReplayScenario.FILTER_REFINE_V2

            else -> ReplayScenario.SEARCH_V2_PROGRESSIVE
        }
    }
}
