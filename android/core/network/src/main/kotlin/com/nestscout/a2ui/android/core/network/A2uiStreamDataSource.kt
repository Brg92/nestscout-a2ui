package com.nestscout.a2ui.android.core.network

import com.nestscout.a2ui.android.core.security.PayloadSanitizer
import com.nestscout.a2ui.android.core.security.RejectedComponent
import com.nestscout.a2ui.android.core.security.WireEventSanitizationResult
import com.nestscout.a2ui.contract.protocol.A2uiWireEvent
import com.nestscout.a2ui.contract.protocol.ClientCapabilities
import com.nestscout.a2ui.contract.protocol.UiErrorCode
import com.nestscout.a2ui.contract.protocol.UiStreamRequest
import kotlinx.coroutines.flow.Flow

sealed interface A2uiStreamEmission {
    val sequenceNumber: Int
    val rawPayload: String?

    data class WireFrame(
        override val sequenceNumber: Int,
        val event: A2uiWireEvent,
        val rejectedComponents: List<RejectedComponent> = emptyList(),
        override val rawPayload: String? = null,
    ) : A2uiStreamEmission

    data class SurfaceRejected(
        override val sequenceNumber: Int,
        val surfaceId: String,
        val errorCode: UiErrorCode,
        val reason: String,
        override val rawPayload: String? = null,
    ) : A2uiStreamEmission
}

/**
 * Reactive stream source producing sanitized A2UI wire frames for progressive rendering.
 */
fun interface A2uiStreamDataSource {
    fun stream(request: UiStreamRequest): Flow<A2uiStreamEmission>
}

internal fun sanitizeToEmission(
    sequenceNumber: Int,
    rawEvent: A2uiWireEvent,
    capabilities: ClientCapabilities,
    sanitizer: PayloadSanitizer,
    rawPayload: String? = null,
): A2uiStreamEmission = when (val outcome = sanitizer.sanitizeWireEvent(rawEvent, capabilities)) {
    is WireEventSanitizationResult.Accepted -> A2uiStreamEmission.WireFrame(
        sequenceNumber = sequenceNumber,
        event = outcome.event,
        rawPayload = rawPayload,
    )

    is WireEventSanitizationResult.PartiallyAccepted -> A2uiStreamEmission.WireFrame(
        sequenceNumber = sequenceNumber,
        event = outcome.sanitizedEvent,
        rejectedComponents = outcome.rejectedComponents,
        rawPayload = rawPayload,
    )

    is WireEventSanitizationResult.RejectedSurface -> A2uiStreamEmission.SurfaceRejected(
        sequenceNumber = sequenceNumber,
        surfaceId = outcome.surfaceId,
        errorCode = outcome.errorCode,
        reason = outcome.reason,
        rawPayload = rawPayload,
    )
}
