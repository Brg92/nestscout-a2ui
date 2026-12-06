package com.nestscout.a2ui.android.core.network

import com.nestscout.a2ui.android.core.security.FallbackDecision
import com.nestscout.a2ui.android.core.security.SafeFallbackPolicy
import com.nestscout.a2ui.contract.catalog.PropertyCardV1Props
import com.nestscout.a2ui.contract.domain.EnergyClass
import com.nestscout.a2ui.contract.protocol.A2uiCatalogIds
import com.nestscout.a2ui.contract.protocol.A2uiComponentNode
import com.nestscout.a2ui.contract.protocol.ClientCapabilities
import com.nestscout.a2ui.contract.protocol.CorrectionStrategy
import com.nestscout.a2ui.contract.protocol.UiErrorCode
import com.nestscout.a2ui.contract.protocol.UiErrorReport
import com.nestscout.a2ui.contract.protocol.UiErrorResolution
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

fun interface UiErrorTransport {
    suspend fun submit(report: UiErrorReport): UiErrorResolution
}

class KtorUiErrorTransport(
    private val config: NetworkEndpointConfig = NetworkEndpointConfig(),
    private val httpClient: HttpClient = KtorSseDataSource.createDefaultHttpClient(config),
) : UiErrorTransport {
    override suspend fun submit(report: UiErrorReport): UiErrorResolution {
        val response = httpClient.post(config.errorEndpointUrl) {
            contentType(ContentType.Application.Json)
            setBody(report)
        }
        if (!response.status.isSuccess()) {
            throw A2uiNetworkException(
                message = "Error report endpoint returned HTTP ${response.status.value}",
                statusCode = response.status.value,
            )
        }
        return response.body()
    }
}

/**
 * Deterministic local error transport used when running in Offline Replay mode.
 */
class OfflineUiErrorTransport : UiErrorTransport {
    override suspend fun submit(report: UiErrorReport): UiErrorResolution {
        if (report.attempt > SafeFallbackPolicy.MAX_RETRIES_PER_TURN) {
            return UiErrorResolution(
                accepted = false,
                strategy = CorrectionStrategy.ABORT_RETRY_BUDGET_EXCEEDED,
                fallbackMessage = "Offline retry budget exceeded.",
            )
        }

        if (report.attempt == 1 && report.catalogId == A2uiCatalogIds.NESTSCOUT_V2_CATALOG_ID) {
            val downgradedCard = PropertyCardV1Props(
                propertyId = report.componentId.removePrefix("card-").ifBlank { "apt-01" },
                title = "Bilocale luminoso con terrazzo piantumato",
                neighborhood = "Isola",
                priceEur = 1550,
                sqm = 65,
                rooms = 2,
                energyClass = EnergyClass.A2,
                imageUrl = "https://images.unsplash.com/photo-1502672260266-1c1ef2d93688",
            )
            val node = A2uiComponentNode(
                id = report.componentId,
                component = mapOf(
                    A2uiCatalogIds.V1.PROPERTY_CARD to NetworkJson.encodeToJsonElement(
                        PropertyCardV1Props.serializer(),
                        downgradedCard,
                    ).jsonObject,
                ),
            )
            return UiErrorResolution(
                accepted = true,
                strategy = CorrectionStrategy.DOWNGRADE_TO_V1,
                patchPayload = buildJsonObject {
                    put("catalogId", JsonPrimitive(A2uiCatalogIds.NESTSCOUT_V1_CATALOG_ID))
                    put("componentNode", NetworkJson.encodeToJsonElement(A2uiComponentNode.serializer(), node))
                },
                fallbackMessage = "Componente degradato automaticamente a catalogo v1 (offline replay).",
            )
        }

        val basicNode = A2uiComponentNode(
            id = report.componentId,
            component = mapOf(
                "Card" to buildJsonObject {
                    put("title", JsonPrimitive("Scheda verificata NestScout"))
                    put("body", JsonPrimitive("Elemento ripristinato con catalogo base Material 3."))
                },
            ),
        )
        return UiErrorResolution(
            accepted = true,
            strategy = CorrectionStrategy.FALLBACK_TO_BASIC_CATALOG,
            patchPayload = buildJsonObject {
                put("catalogId", JsonPrimitive(A2uiCatalogIds.BASIC_M3_CATALOG_ID))
                put("componentNode", NetworkJson.encodeToJsonElement(A2uiComponentNode.serializer(), basicNode))
            },
            fallbackMessage = "Ripristinato tramite Basic Catalog Material 3.",
        )
    }
}

data class ErrorExchangeRecord(
    val sessionId: String,
    val surfaceId: String,
    val componentId: String,
    val attempt: Int,
    val errorCode: UiErrorCode,
    val strategy: CorrectionStrategy,
    val shortCircuitedByClient: Boolean,
)

data class ErrorReportOutcome(
    val attempt: Int,
    val resolution: UiErrorResolution,
    val fallbackDecision: FallbackDecision,
    val shortCircuitedByClient: Boolean,
)

/**
 * Reports client-side validation or rendering failures to `/api/v1/ui/error` while enforcing
 * a strict per-turn circuit breaker (`maxRetriesPerTurn = 2`) before falling back locally.
 */
class UiErrorReporter(
    private val transport: UiErrorTransport,
    private val fallbackPolicy: SafeFallbackPolicy = SafeFallbackPolicy(),
    private val maxRetriesPerTurn: Int = SafeFallbackPolicy.MAX_RETRIES_PER_TURN,
) {
    private val attemptCounters = ConcurrentHashMap<String, AtomicInteger>()
    private val history = CopyOnWriteArrayList<ErrorExchangeRecord>()

    init {
        require(maxRetriesPerTurn >= 1) { "maxRetriesPerTurn must be >= 1" }
    }

    val exchangeHistory: List<ErrorExchangeRecord>
        get() = history.toList()

    fun resetTurn(sessionId: String, surfaceId: String) {
        val prefix = "${turnPrefix(sessionId, surfaceId)}|"
        attemptCounters.keys.removeIf { it.startsWith(prefix) }
    }

    suspend fun reportAndResolve(
        sessionId: String,
        surfaceId: String,
        componentId: String,
        catalogId: String,
        errorCode: UiErrorCode,
        message: String,
        capabilities: ClientCapabilities = ClientCapabilities(),
    ): ErrorReportOutcome {
        val safeSessionId = sessionId.trim().ifBlank { PLACEHOLDER_SESSION_ID }
        val safeSurfaceId = surfaceId.trim().ifBlank { PLACEHOLDER_SURFACE_ID }
        val safeComponentId = componentId.trim().ifBlank { PLACEHOLDER_COMPONENT_ID }

        if (surfaceId.isBlank() || componentId.isBlank() || sessionId.isBlank()) {
            val localOnly = UiErrorResolution(
                accepted = false,
                strategy = CorrectionStrategy.ABORT_RETRY_BUDGET_EXCEEDED,
                patchPayload = null,
                fallbackMessage = "Frame malformato isolato localmente ($message).",
            )
            val decision = FallbackDecision.RenderSafeFallbackCard(
                fallbackPolicy.immediateFallback(
                    componentId = safeComponentId,
                    errorCode = errorCode,
                    reason = localOnly.fallbackMessage,
                    retryExhausted = false,
                ),
            )
            recordHistory(
                sessionId = safeSessionId,
                surfaceId = safeSurfaceId,
                componentId = safeComponentId,
                attempt = 0,
                errorCode = errorCode,
                strategy = localOnly.strategy,
                shortCircuited = true,
            )
            return ErrorReportOutcome(
                attempt = 0,
                resolution = localOnly,
                fallbackDecision = decision,
                shortCircuitedByClient = true,
            )
        }

        val counterKey = "${turnPrefix(safeSessionId, safeSurfaceId)}|$safeComponentId"
        val attempt = attemptCounters
            .computeIfAbsent(counterKey) { AtomicInteger(0) }
            .incrementAndGet()

        if (attempt > maxRetriesPerTurn) {
            val aborted = UiErrorResolution(
                accepted = false,
                strategy = CorrectionStrategy.ABORT_RETRY_BUDGET_EXCEEDED,
                patchPayload = null,
                fallbackMessage = "Circuit breaker attivo: superato il limite di $maxRetriesPerTurn tentativi per turno.",
            )
            val decision = fallbackPolicy.evaluateResolution(
                componentId = componentId,
                originalErrorCode = errorCode,
                resolution = aborted,
                capabilities = capabilities,
            )
            recordHistory(
                sessionId = sessionId,
                surfaceId = surfaceId,
                componentId = componentId,
                attempt = attempt,
                errorCode = errorCode,
                strategy = aborted.strategy,
                shortCircuited = true,
            )
            return ErrorReportOutcome(
                attempt = attempt,
                resolution = aborted,
                fallbackDecision = decision,
                shortCircuitedByClient = true,
            )
        }

        val report = UiErrorReport(
            sessionId = sessionId,
            surfaceId = surfaceId,
            componentId = componentId,
            catalogId = catalogId,
            errorCode = errorCode,
            message = message,
            attempt = attempt,
        )

        val resolution = try {
            transport.submit(report)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            UiErrorResolution(
                accepted = false,
                strategy = CorrectionStrategy.ABORT_RETRY_BUDGET_EXCEEDED,
                patchPayload = null,
                fallbackMessage = "Servizio di auto-correzione non raggiungibile (${e.message ?: "errore rete"}).",
            )
        }

        val decision = fallbackPolicy.evaluateResolution(
            componentId = componentId,
            originalErrorCode = errorCode,
            resolution = resolution,
            capabilities = capabilities,
        )

        recordHistory(
            sessionId = sessionId,
            surfaceId = surfaceId,
            componentId = componentId,
            attempt = attempt,
            errorCode = errorCode,
            strategy = resolution.strategy,
            shortCircuited = false,
        )

        return ErrorReportOutcome(
            attempt = attempt,
            resolution = resolution,
            fallbackDecision = decision,
            shortCircuitedByClient = false,
        )
    }

    private fun recordHistory(
        sessionId: String,
        surfaceId: String,
        componentId: String,
        attempt: Int,
        errorCode: UiErrorCode,
        strategy: CorrectionStrategy,
        shortCircuited: Boolean,
    ) {
        history += ErrorExchangeRecord(
            sessionId = sessionId,
            surfaceId = surfaceId,
            componentId = componentId,
            attempt = attempt,
            errorCode = errorCode,
            strategy = strategy,
            shortCircuitedByClient = shortCircuited,
        )
        while (history.size > MAX_HISTORY_ENTRIES) {
            history.removeAt(0)
        }
    }

    private fun turnPrefix(sessionId: String, surfaceId: String): String = "$sessionId::$surfaceId"

    companion object {
        private const val MAX_HISTORY_ENTRIES = 50
        private const val PLACEHOLDER_SESSION_ID = "(blank-session)"
        private const val PLACEHOLDER_SURFACE_ID = "(blank-surface)"
        private const val PLACEHOLDER_COMPONENT_ID = "(blank-component)"
    }
}
