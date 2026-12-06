package com.nestscout.a2ui.android.feature.search

import androidx.a2ui.model.processor.A2uiMessageProcessor
import androidx.a2ui.model.processor.A2uiSurfaceModel
import androidx.a2ui.model.protocol.A2uiClientToServerMessage
import com.nestscout.a2ui.android.core.catalog.components.common.CatalogRecompositionTracker
import com.nestscout.a2ui.android.core.catalog.registry.A2uiWireBridge
import com.nestscout.a2ui.android.core.catalog.registry.CatalogMode
import com.nestscout.a2ui.android.core.catalog.registry.NestScoutCatalogRegistry
import com.nestscout.a2ui.android.core.security.SafeFallbackCardSpec
import com.nestscout.a2ui.contract.protocol.A2uiWireEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Isolates the `androidx.a2ui` [A2uiMessageProcessor] lifecycle, surface observation,
 * and outbound event dispatch from domain-specific search/filter/visit logic.
 */
class A2uiSessionHost(
    private val scope: CoroutineScope,
    private val catalogRegistry: NestScoutCatalogRegistry,
    private val onActiveSurfaceChanged: (A2uiSurfaceModel?) -> Unit,
    private val onOutboundMessage: suspend (A2uiClientToServerMessage) -> Unit,
) {
    // A2UI: Per-component recomposition tracker for the educational Inspector.
    val recompositionTracker: CatalogRecompositionTracker = CatalogRecompositionTracker()

    private lateinit var processor: A2uiMessageProcessor
    private var processorJobs: List<Job> = emptyList()

    // A2UI: Attach a fresh A2uiMessageProcessor whenever negotiated catalog capabilities change.
    fun attachCatalogMode(mode: CatalogMode) {
        processorJobs.forEach { it.cancel() }
        recompositionTracker.reset()

        val nextProcessor = catalogRegistry.createMessageProcessor(mode)
        processor = nextProcessor

        processorJobs = listOf(
            // A2UI: 1. Pump internal processor message queue.
            scope.launch { nextProcessor.collectMessages() },
            // A2UI: 2. Observe active surfaces rendered by NestScoutA2uiSurfaceHost.
            scope.launch {
                nextProcessor.activeSurfaces.collect { surfaces ->
                    onActiveSurfaceChanged(surfaces.lastOrNull())
                }
            },
            // A2UI: 3. Observe outbound user actions and engine render errors.
            scope.launch {
                nextProcessor.outboundEvents.collect { outbound ->
                    onOutboundMessage(outbound)
                }
            },
        )
    }

    // A2UI: Forward a sanitized wire event into the engine processor.
    fun processWireEvent(event: A2uiWireEvent) {
        processor.processMessage(A2uiWireBridge.toEngineMessage(event))
    }

    // A2UI: Replace a failed/quarantined component with a safe client-authored fallback card.
    fun applySafeFallbackCard(surfaceId: String, spec: SafeFallbackCardSpec) {
        processor.processMessage(
            A2uiWireBridge.buildFallbackPatchMessage(
                surfaceId = surfaceId,
                spec = spec,
            ),
        )
    }
}
