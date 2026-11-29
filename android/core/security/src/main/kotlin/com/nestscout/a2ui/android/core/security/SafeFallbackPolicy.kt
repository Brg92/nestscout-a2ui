package com.nestscout.a2ui.android.core.security

import com.nestscout.a2ui.contract.protocol.A2uiComponentNode
import com.nestscout.a2ui.contract.protocol.ClientCapabilities
import com.nestscout.a2ui.contract.protocol.CorrectionStrategy
import com.nestscout.a2ui.contract.protocol.UiErrorCode
import com.nestscout.a2ui.contract.protocol.UiErrorResolution
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

data class SafeFallbackCardSpec(
    val componentId: String,
    val title: String,
    val message: String,
    val errorCode: UiErrorCode,
    val strategy: CorrectionStrategy,
    val retryExhausted: Boolean,
)

sealed interface FallbackDecision {
    data class ApplyPatchedComponent(
        val catalogId: String,
        val node: A2uiComponentNode,
        val strategy: CorrectionStrategy,
        val noticeMessage: String?,
    ) : FallbackDecision

    data class RenderSafeFallbackCard(
        val spec: SafeFallbackCardSpec,
    ) : FallbackDecision
}

/**
 * Evaluates backend self-correction resolutions and enforces a deterministic client fallback card
 * whenever retry budgets are exceeded or a replacement patch fails local sanitization.
 */
class SafeFallbackPolicy(
    private val payloadSanitizer: PayloadSanitizer = PayloadSanitizer(),
) {
    private val patchJson = Json {
        ignoreUnknownKeys = false
        isLenient = false
        encodeDefaults = true
    }

    fun evaluateResolution(
        componentId: String,
        originalErrorCode: UiErrorCode,
        resolution: UiErrorResolution,
        capabilities: ClientCapabilities = ClientCapabilities(),
    ): FallbackDecision {
        if (!resolution.accepted ||
            resolution.strategy == CorrectionStrategy.ABORT_RETRY_BUDGET_EXCEEDED ||
            resolution.patchPayload == null
        ) {
            return FallbackDecision.RenderSafeFallbackCard(
                buildFallbackCardSpec(
                    componentId = componentId,
                    errorCode = originalErrorCode,
                    strategy = resolution.strategy,
                    customMessage = resolution.fallbackMessage,
                    retryExhausted = resolution.strategy == CorrectionStrategy.ABORT_RETRY_BUDGET_EXCEEDED,
                ),
            )
        }

        val catalogId = (resolution.patchPayload?.get("catalogId") as? JsonPrimitive)?.contentOrNull
        val rawNodeElement = resolution.patchPayload?.get("componentNode")
        if (catalogId.isNullOrBlank() || rawNodeElement == null) {
            return FallbackDecision.RenderSafeFallbackCard(
                buildFallbackCardSpec(
                    componentId = componentId,
                    errorCode = UiErrorCode.SCHEMA_VALIDATION_FAILED,
                    strategy = resolution.strategy,
                    customMessage = "Patch di auto-correzione incompleta; mostrata scheda sicura.",
                    retryExhausted = false,
                ),
            )
        }

        val decodedNode = try {
            patchJson.decodeFromJsonElement(A2uiComponentNode.serializer(), rawNodeElement)
        } catch (_: SerializationException) {
            return FallbackDecision.RenderSafeFallbackCard(
                buildFallbackCardSpec(
                    componentId = componentId,
                    errorCode = UiErrorCode.SCHEMA_VALIDATION_FAILED,
                    strategy = resolution.strategy,
                    customMessage = "Patch di auto-correzione non deserializzabile; mostrata scheda sicura.",
                    retryExhausted = false,
                ),
            )
        } catch (_: IllegalArgumentException) {
            return FallbackDecision.RenderSafeFallbackCard(
                buildFallbackCardSpec(
                    componentId = componentId,
                    errorCode = UiErrorCode.SCHEMA_VALIDATION_FAILED,
                    strategy = resolution.strategy,
                    customMessage = "Patch di auto-correzione non valida; mostrata scheda sicura.",
                    retryExhausted = false,
                ),
            )
        }

        return when (val check = payloadSanitizer.inspectNode(decodedNode, capabilities)) {
            is NodeSanitizationResult.Valid -> {
                if (catalogId !in capabilities.supportedCatalogIds) {
                    FallbackDecision.RenderSafeFallbackCard(
                        buildFallbackCardSpec(
                            componentId = componentId,
                            errorCode = UiErrorCode.UNKNOWN_COMPONENT,
                            strategy = resolution.strategy,
                            customMessage = "Catalogo patch '$catalogId' non supportato dal client.",
                            retryExhausted = false,
                        ),
                    )
                } else {
                    FallbackDecision.ApplyPatchedComponent(
                        catalogId = catalogId,
                        node = check.node,
                        strategy = resolution.strategy,
                        noticeMessage = resolution.fallbackMessage,
                    )
                }
            }

            is NodeSanitizationResult.Rejected -> FallbackDecision.RenderSafeFallbackCard(
                buildFallbackCardSpec(
                    componentId = componentId,
                    errorCode = check.rejected.errorCode,
                    strategy = resolution.strategy,
                    customMessage = "Patch rifiutata dal client (${check.rejected.reason}).",
                    retryExhausted = false,
                ),
            )
        }
    }

    fun immediateFallback(
        componentId: String,
        errorCode: UiErrorCode,
        reason: String? = null,
        retryExhausted: Boolean = true,
    ): SafeFallbackCardSpec = buildFallbackCardSpec(
        componentId = componentId,
        errorCode = errorCode,
        strategy = CorrectionStrategy.ABORT_RETRY_BUDGET_EXCEEDED,
        customMessage = reason,
        retryExhausted = retryExhausted,
    )

    private fun buildFallbackCardSpec(
        componentId: String,
        errorCode: UiErrorCode,
        strategy: CorrectionStrategy,
        customMessage: String?,
        retryExhausted: Boolean,
    ): SafeFallbackCardSpec {
        val defaultTitle = when (errorCode) {
            UiErrorCode.UNSAFE_URL_BLOCKED -> "Risorsa esterna bloccata"
            UiErrorCode.UNKNOWN_COMPONENT -> "Componente non supportato"
            UiErrorCode.SCHEMA_VALIDATION_FAILED -> "Dati componente non conformi"
            UiErrorCode.INVALID_DATA_BINDING -> "Collegamento dati non valido"
            UiErrorCode.RENDER_EXCEPTION -> "Componente temporaneamente non disponibile"
        }
        val resolvedMessage = customMessage?.trim()?.takeIf { it.isNotEmpty() }
            ?: "L'elemento '$componentId' è stato sostituito con una vista protetta verificata."

        return SafeFallbackCardSpec(
            componentId = componentId,
            title = defaultTitle,
            message = resolvedMessage,
            errorCode = errorCode,
            strategy = strategy,
            retryExhausted = retryExhausted,
        )
    }

    companion object {
        const val MAX_RETRIES_PER_TURN = 2
    }
}
