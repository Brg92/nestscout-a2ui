package com.nestscout.a2ui.android.feature.search

import android.os.Build
import androidx.a2ui.model.processor.A2uiSurfaceModel
import com.nestscout.a2ui.android.core.catalog.registry.CatalogMode
import com.nestscout.a2ui.android.core.network.ErrorExchangeRecord
import com.nestscout.a2ui.android.core.network.NetworkEndpointConfig
import com.nestscout.a2ui.android.core.network.ReplayScenario
import com.nestscout.a2ui.android.core.security.SafeFallbackCardSpec
import com.nestscout.a2ui.contract.domain.SearchCriteria

/** Emoji for developer-mode affordances (`🧪` on API 28+, fallback `🔧` on API 26–27). */
internal val devModeEmoji: String
    get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) "🧪" else "🔧"

enum class StreamSourceMode(val label: String) {
    OFFLINE_REPLAY("Offline Replay"),
    LIVE_SSE("Live SSE"),
}

enum class InspectorLogLevel {
    INFO,
    WARNING,
    SELF_CORRECTION,
    ERROR,
}

data class InspectorLogEntry(
    val id: Long,
    val level: InspectorLogLevel,
    val source: String,
    val message: String,
)

data class InspectorFrameRecord(
    val sequenceNumber: Int,
    val eventType: String,
    val rawJson: String,
    val sanitizedSummary: String,
    val strippedNodes: List<String> = emptyList(),
)

enum class SearchQuickPreset(
    val label: String,
    val query: String,
    val scenario: ReplayScenario,
) {
    SEARCH_MILAN("Appartamenti", "Bilocale luminoso Milano", ReplayScenario.SEARCH_V2_PROGRESSIVE),
    COMPARE("Confronta", "Confronta bilocali Isola e Porta Romana", ReplayScenario.COMPARISON_V2),
    FILTERS("Filtra", "Filtra bilocali con terrazzo e metro", ReplayScenario.FILTER_REFINE_V2),
    VISIT("Visita", "Prenota visita per apt-01", ReplayScenario.VISIT_REQUEST_V2),
    ATTACK("Test sicurezza", "Test quarantena nodi malformati", ReplayScenario.MALFORMED_ATTACK_V2),
}

data class InspectorState(
    val catalogMode: CatalogMode = CatalogMode.V1_AND_V2,
    val streamMode: StreamSourceMode = StreamSourceMode.OFFLINE_REPLAY,
    val selectedReplayScenario: ReplayScenario? = null,
    val replayDelayMillis: Long = 0L,
    val liveBaseUrl: String = NetworkEndpointConfig.DEFAULT_EMULATOR_BASE_URL,
    val recompositionCount: Int = 0,
    val componentRecompositions: Map<String, Int> = emptyMap(),
    val framesReceived: Int = 0,
    val rejectedComponentsCount: Int = 0,
    val errorExchanges: List<ErrorExchangeRecord> = emptyList(),
    val rawFrames: List<InspectorFrameRecord> = emptyList(),
    val liveDataModelJson: String = "{}",
    val serializedCapabilitiesJson: String = "{}",
    val logs: List<InspectorLogEntry> = emptyList(),
)

/**
 * Guided steps of the 5-minute live demo, exposed as quick actions in the Inspector
 * ("Modalità demo"). Each step maps to existing presets or catalog toggles.
 */
enum class InspectorDemoStep(
    val emoji: String,
    val label: String,
) {
    SKELETON_HYDRATE("⏳", "Skeleton → Hydrate"),
    DATA_BINDING("🔗", "Data binding"),
    COMPARE_FILTER("⚖️", "Confronta & Filtra"),
    CATALOG_DOWNGRADE("⬇️", "Downgrade catalogo"),
    SECURITY_QUARANTINE("🛡️", "Quarantena sicurezza"),
}

/** Visit request accepted by the client gate, shown in the "Visite" tab. */
data class BookedVisit(
    val propertyId: String,
    val preferredDate: String,
    val timeSlot: String,
    val visitMode: String,
)

data class SearchUiState(
    val sessionId: String = DEFAULT_SESSION_ID,
    val queryInput: String = SearchQuickPreset.SEARCH_MILAN.query,
    val criteria: SearchCriteria = SearchCriteria(query = SearchQuickPreset.SEARCH_MILAN.query),
    val activeSurface: A2uiSurfaceModel? = null,
    val activeSurfaceCatalogId: String? = null,
    val isStreaming: Boolean = false,
    val errorMessage: String? = null,
    val noticeMessage: String? = null,
    val fallbackCards: List<SafeFallbackCardSpec> = emptyList(),
    val isInspectorOpen: Boolean = false,
    val inspector: InspectorState = InspectorState(),
    val isDeveloperModeEnabled: Boolean = false,
    val darkThemeOverride: Boolean? = null,
    val bookedVisits: List<BookedVisit> = emptyList(),
) {
    companion object {
        const val DEFAULT_SESSION_ID = "session-nestscout-01"
    }
}
