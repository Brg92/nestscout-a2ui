package com.nestscout.a2ui.android.feature.search

import androidx.a2ui.model.processor.A2uiMessageProcessor
import androidx.a2ui.model.protocol.A2uiClientErrorMessage
import androidx.a2ui.model.protocol.A2uiClientEventMessage
import androidx.a2ui.model.protocol.A2uiClientToServerMessage
import com.nestscout.a2ui.android.core.catalog.components.common.NestScoutActionNames
import com.nestscout.a2ui.android.core.catalog.registry.A2uiWireBridge
import com.nestscout.a2ui.android.core.catalog.registry.CatalogMode
import com.nestscout.a2ui.android.core.catalog.registry.NestScoutCatalogRegistry
import com.nestscout.a2ui.android.core.network.A2uiStreamDataSource
import com.nestscout.a2ui.android.core.network.A2uiStreamEmission
import com.nestscout.a2ui.android.core.network.ReplayScenario
import com.nestscout.a2ui.android.core.network.UiErrorReporter
import com.nestscout.a2ui.android.core.security.FallbackDecision
import com.nestscout.a2ui.android.core.security.RejectedComponent
import com.nestscout.a2ui.contract.domain.Amenity
import com.nestscout.a2ui.contract.domain.EnergyClass
import com.nestscout.a2ui.contract.domain.SearchCriteria
import com.nestscout.a2ui.contract.domain.SortOrder
import com.nestscout.a2ui.contract.domain.VisitMode
import com.nestscout.a2ui.contract.domain.VisitTimeSlot
import com.nestscout.a2ui.contract.protocol.A2uiCatalogIds
import com.nestscout.a2ui.contract.protocol.A2uiWireEvent
import com.nestscout.a2ui.contract.protocol.UiActionEvent
import com.nestscout.a2ui.contract.protocol.UiErrorCode
import com.nestscout.a2ui.contract.protocol.UiStreamRequest
import com.nestscout.a2ui.contract.protocol.VisitRequestSubmission
import com.nestscout.a2ui.contract.schema.ContractSchemaValidator
import com.nestscout.a2ui.contract.schema.ValidationResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import java.util.concurrent.atomic.AtomicLong

class SearchController(
    private val scope: CoroutineScope,
    private val liveDataSource: A2uiStreamDataSource,
    private val offlineDataSourceFactory: (ReplayScenario?) -> A2uiStreamDataSource,
    private val liveErrorReporter: UiErrorReporter,
    private val offlineErrorReporter: UiErrorReporter,
    private val catalogRegistry: NestScoutCatalogRegistry = NestScoutCatalogRegistry(),
    initialStreamMode: StreamSourceMode = StreamSourceMode.OFFLINE_REPLAY,
    initialCatalogMode: CatalogMode = CatalogMode.V1_AND_V2,
    sessionId: String = SearchUiState.DEFAULT_SESSION_ID,
) {
    private val logSequence = AtomicLong(0L)
    private val _uiState = MutableStateFlow(
        SearchUiState(
            sessionId = sessionId,
            inspector = InspectorState(
                catalogMode = initialCatalogMode,
                streamMode = initialStreamMode,
            ),
        ),
    )
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    /**
     * Dedicated flow for surface recomposition count so badge/inspector observers
     * do not trigger parent recomposition loops on `NestScoutA2uiSurfaceHost`.
     */
    private val _recompositionCount = MutableStateFlow(0)
    val recompositionCount: StateFlow<Int> = _recompositionCount.asStateFlow()

    private lateinit var processor: A2uiMessageProcessor
    private var processorJobs: List<Job> = emptyList()
    private var streamJob: Job? = null
    private var currentSurfaceId: String = DEFAULT_SURFACE_ID
    private var currentSurfaceCatalogId: String = A2uiCatalogIds.NESTSCOUT_V2_CATALOG_ID
    private var lastActionEvent: UiActionEvent? = null

    init {
        attachProcessor(initialCatalogMode)
    }

    fun onQueryChanged(query: String) {
        _uiState.update { state ->
            state.copy(
                queryInput = query,
                criteria = state.criteria.copy(query = query),
            )
        }
    }

    fun submitSearch(query: String = _uiState.value.queryInput) {
        val trimmed = query.trim().ifEmpty { SearchQuickPreset.SEARCH_MILAN.query }
        lastActionEvent = null
        _uiState.update { state ->
            state.copy(
                queryInput = trimmed,
                criteria = state.criteria.copy(query = trimmed),
                errorMessage = null,
                noticeMessage = null,
                inspector = state.inspector.copy(selectedReplayScenario = null),
            )
        }
        startStream(actionEvent = null)
    }

    fun applyQuickPreset(preset: SearchQuickPreset) {
        lastActionEvent = null
        val forced = if (_uiState.value.inspector.streamMode == StreamSourceMode.OFFLINE_REPLAY) {
            preset.scenario
        } else {
            null
        }
        _uiState.update { state ->
            state.copy(
                queryInput = preset.query,
                criteria = state.criteria.copy(query = preset.query),
                errorMessage = null,
                noticeMessage = null,
                inspector = state.inspector.copy(selectedReplayScenario = forced),
            )
        }
        startStream(actionEvent = null)
    }

    fun setCatalogMode(mode: CatalogMode) {
        if (_uiState.value.inspector.catalogMode == mode) return
        _uiState.update { state ->
            state.copy(
                activeSurface = null,
                inspector = state.inspector.copy(catalogMode = mode),
            )
        }
        _recompositionCount.value = 0
        attachProcessor(mode)
        appendLog(
            level = InspectorLogLevel.INFO,
            source = "CapabilityNegotiator",
            message = "Catalogo attivo aggiornato a ${mode.name}",
        )
        startStream(actionEvent = lastActionEvent)
    }

    fun setStreamMode(mode: StreamSourceMode) {
        if (_uiState.value.inspector.streamMode == mode) return
        _uiState.update { state ->
            state.copy(
                inspector = state.inspector.copy(
                    streamMode = mode,
                    selectedReplayScenario = if (mode == StreamSourceMode.LIVE_SSE) {
                        null
                    } else {
                        state.inspector.selectedReplayScenario
                    },
                ),
            )
        }
        appendLog(
            level = InspectorLogLevel.INFO,
            source = "StreamSource",
            message = "Sorgente dati impostata su ${mode.label}",
        )
        startStream(actionEvent = lastActionEvent)
    }

    fun selectReplayScenario(scenario: ReplayScenario?) {
        _uiState.update { state ->
            state.copy(
                inspector = state.inspector.copy(
                    streamMode = StreamSourceMode.OFFLINE_REPLAY,
                    selectedReplayScenario = scenario,
                ),
            )
        }
        appendLog(
            level = InspectorLogLevel.INFO,
            source = "OfflineReplay",
            message = "Scenario replay selezionato: ${scenario?.name ?: "AUTO"}",
        )
        startStream(actionEvent = null)
    }

    fun setInspectorOpen(open: Boolean) {
        _uiState.update { it.copy(isInspectorOpen = open) }
    }

    fun clearInspectorLogs() {
        _uiState.update { state ->
            state.copy(
                inspector = state.inspector.copy(logs = emptyList()),
            )
        }
    }

    fun recordSurfaceRecomposition() {
        _recompositionCount.update { it + 1 }
    }

    private fun attachProcessor(mode: CatalogMode) {
        processorJobs.forEach { it.cancel() }
        val nextProcessor = catalogRegistry.createMessageProcessor(mode)
        processor = nextProcessor
        processorJobs = listOf(
            scope.launch { nextProcessor.collectMessages() },
            scope.launch {
                nextProcessor.activeSurfaces.collect { surfaces ->
                    _uiState.update { state ->
                        state.copy(activeSurface = surfaces.lastOrNull())
                    }
                }
            },
            scope.launch {
                nextProcessor.outboundEvents.collect { outbound ->
                    handleOutboundEvent(outbound)
                }
            },
        )
    }

    private fun startStream(actionEvent: UiActionEvent?) {
        streamJob?.cancel()
        val snapshot = _uiState.value
        val inspector = snapshot.inspector
        val request = UiStreamRequest(
            sessionId = snapshot.sessionId,
            query = snapshot.queryInput,
            criteria = snapshot.criteria,
            capabilities = inspector.catalogMode.toClientCapabilities(),
            actionEvent = actionEvent,
        )
        val dataSource = when (inspector.streamMode) {
            StreamSourceMode.LIVE_SSE -> liveDataSource
            StreamSourceMode.OFFLINE_REPLAY -> offlineDataSourceFactory(inspector.selectedReplayScenario)
        }
        val reporter = activeErrorReporter()
        reporter.resetTurn(snapshot.sessionId, currentSurfaceId)

        _uiState.update { state ->
            state.copy(
                isStreaming = true,
                errorMessage = null,
                fallbackCards = emptyList(),
            )
        }
        appendLog(
            level = InspectorLogLevel.INFO,
            source = inspector.streamMode.label,
            message = buildString {
                append("Avvio stream (catalog=${inspector.catalogMode.name}")
                if (actionEvent != null) {
                    append(", action=${actionEvent.actionName}")
                } else {
                    append(", query=\"${request.query}\"")
                }
                append(")")
            },
        )

        streamJob = scope.launch {
            dataSource.stream(request)
                .catch { throwable ->
                    val errorMsg = throwable.message ?: "Errore durante lo streaming A2UI"
                    appendLog(
                        level = InspectorLogLevel.ERROR,
                        source = inspector.streamMode.label,
                        message = errorMsg,
                    )
                    _uiState.update { state ->
                        state.copy(
                            isStreaming = false,
                            errorMessage = errorMsg,
                        )
                    }
                }
                .collect { emission ->
                    handleEmission(emission)
                }

            _uiState.update { state -> state.copy(isStreaming = false) }
        }
    }

    private suspend fun handleEmission(emission: A2uiStreamEmission) {
        when (emission) {
            is A2uiStreamEmission.WireFrame -> {
                when (val event = emission.event) {
                    is A2uiWireEvent.CreateSurface -> {
                        currentSurfaceId = event.surfaceId
                        currentSurfaceCatalogId = event.catalogId
                        activeErrorReporter().resetTurn(_uiState.value.sessionId, event.surfaceId)
                        _uiState.update { it.copy(activeSurfaceCatalogId = event.catalogId) }
                    }
                    else -> Unit
                }

                processor.processMessage(A2uiWireBridge.toEngineMessage(emission.event))

                _uiState.update { state ->
                    state.copy(
                        inspector = state.inspector.copy(
                            framesReceived = state.inspector.framesReceived + 1,
                            rejectedComponentsCount = state.inspector.rejectedComponentsCount +
                                emission.rejectedComponents.size,
                        ),
                    )
                }

                if (emission.rejectedComponents.isNotEmpty()) {
                    handleRejectedComponents(emission.event.surfaceId, emission.rejectedComponents)
                }
            }

            is A2uiStreamEmission.SurfaceRejected -> {
                appendLog(
                    level = InspectorLogLevel.ERROR,
                    source = "PayloadSanitizer",
                    message = "Superficie '${emission.surfaceId}' rifiutata (${emission.errorCode}): ${emission.reason}",
                )
                val outcome = activeErrorReporter().reportAndResolve(
                    sessionId = _uiState.value.sessionId,
                    surfaceId = emission.surfaceId,
                    componentId = "root",
                    catalogId = currentSurfaceCatalogId,
                    errorCode = emission.errorCode,
                    message = emission.reason,
                    capabilities = _uiState.value.inspector.catalogMode.toClientCapabilities(),
                )
                syncErrorExchanges()
                _uiState.update { state ->
                    state.copy(
                        errorMessage = outcome.resolution.fallbackMessage ?: emission.reason,
                    )
                }
            }
        }
    }

    private suspend fun handleRejectedComponents(
        surfaceId: String,
        rejectedComponents: List<RejectedComponent>,
    ) {
        val reporter = activeErrorReporter()
        val capabilities = _uiState.value.inspector.catalogMode.toClientCapabilities()
        val sessionId = _uiState.value.sessionId

        for (rejected in rejectedComponents) {
            appendLog(
                level = InspectorLogLevel.WARNING,
                source = "PayloadSanitizer",
                message = "Nodo '${rejected.componentId}' isolato (${rejected.errorCode}): ${rejected.reason}",
            )
            val outcome = reporter.reportAndResolve(
                sessionId = sessionId,
                surfaceId = surfaceId,
                componentId = rejected.componentId,
                catalogId = currentSurfaceCatalogId,
                errorCode = rejected.errorCode,
                message = rejected.reason,
                capabilities = capabilities,
            )
            syncErrorExchanges()
            applyFallbackDecision(surfaceId, outcome.fallbackDecision)
        }
    }

    private suspend fun handleOutboundEvent(message: A2uiClientToServerMessage) {
        when (message) {
            is A2uiClientEventMessage -> {
                val action = A2uiWireBridge.toContractActionEvent(message)
                appendLog(
                    level = InspectorLogLevel.INFO,
                    source = "ClientAction",
                    message = "Azione '${action.actionName}' da '${action.componentId}'",
                )

                if (action.actionName == NestScoutActionNames.SUBMIT_VISIT && !isVisitSubmissionValid(action.payload)) {
                    val errorMsg = "Conferma esplicita e dati completi obbligatori prima dell'invio visita."
                    appendLog(
                        level = InspectorLogLevel.WARNING,
                        source = "VisitGate",
                        message = errorMsg,
                    )
                    _uiState.update { it.copy(errorMessage = errorMsg) }
                    return
                }

                if (action.actionName == NestScoutActionNames.REFINE_FILTERS) {
                    val updatedCriteria = mergeCriteriaFromPayload(_uiState.value.criteria, action.payload)
                    _uiState.update { it.copy(criteria = updatedCriteria) }
                }

                lastActionEvent = action
                startStream(actionEvent = action)
            }

            is A2uiClientErrorMessage -> {
                appendLog(
                    level = InspectorLogLevel.ERROR,
                    source = "A2uiEngine",
                    message = "Errore engine (${message.code}): ${message.message}",
                )
                val componentId = (message.context["componentId"] as? String)
                    ?.takeIf { it.isNotBlank() }
                    ?: "unknown-component"
                val outcome = activeErrorReporter().reportAndResolve(
                    sessionId = _uiState.value.sessionId,
                    surfaceId = message.surfaceId,
                    componentId = componentId,
                    catalogId = currentSurfaceCatalogId,
                    errorCode = UiErrorCode.RENDER_EXCEPTION,
                    message = message.message,
                    capabilities = _uiState.value.inspector.catalogMode.toClientCapabilities(),
                )
                syncErrorExchanges()
                applyFallbackDecision(message.surfaceId, outcome.fallbackDecision)
            }
        }
    }

    private fun applyFallbackDecision(
        surfaceId: String,
        decision: FallbackDecision,
    ) {
        when (decision) {
            is FallbackDecision.ApplyPatchedComponent -> {
                processor.processMessage(
                    A2uiWireBridge.toEngineMessage(
                        A2uiWireEvent.UpdateComponents(
                            surfaceId = surfaceId,
                            components = listOf(decision.node),
                        ),
                    ),
                )
                appendLog(
                    level = InspectorLogLevel.SELF_CORRECTION,
                    source = "SelfCorrection",
                    message = "Patch applicata su '${decision.node.id}' (${decision.strategy})",
                )
                _uiState.update { state ->
                    state.copy(noticeMessage = decision.noticeMessage)
                }
            }

            is FallbackDecision.RenderSafeFallbackCard -> {
                processor.processMessage(
                    A2uiWireBridge.buildFallbackPatchMessage(
                        surfaceId = surfaceId,
                        spec = decision.spec,
                    ),
                )
                appendLog(
                    level = InspectorLogLevel.SELF_CORRECTION,
                    source = "SafeFallbackPolicy",
                    message = "Fallback card attivata su '${decision.spec.componentId}' (${decision.spec.strategy})",
                )
                _uiState.update { state ->
                    state.copy(
                        fallbackCards = state.fallbackCards + decision.spec,
                        noticeMessage = decision.spec.message,
                    )
                }
            }
        }
    }

    private fun isVisitSubmissionValid(payload: JsonObject): Boolean {
        val propertyId = (payload["propertyId"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        val preferredDate = (payload["preferredDate"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        val rawSlot = (payload["timeSlot"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        val rawMode = (payload["visitMode"] as? JsonPrimitive)?.contentOrNull ?: VisitMode.IN_PERSON.name
        val visitorName = (payload["visitorName"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        val visitorEmail = (payload["visitorEmail"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        val notes = (payload["notes"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        val explicitConfirmed = (payload["explicitConfirmed"] as? JsonPrimitive)?.booleanOrNull ?: false

        if (!explicitConfirmed) return false
        val slot = VisitTimeSlot.entries.firstOrNull { it.name == rawSlot } ?: return false
        val mode = VisitMode.entries.firstOrNull { it.name == rawMode } ?: return false

        val submission = VisitRequestSubmission(
            propertyId = propertyId,
            preferredDate = preferredDate,
            timeSlot = slot,
            visitMode = mode,
            visitorName = visitorName,
            visitorEmail = visitorEmail,
            notes = notes,
            explicitConfirmed = true,
        )
        return ContractSchemaValidator.validateVisitSubmission(submission) is ValidationResult.Valid
    }

    private fun mergeCriteriaFromPayload(
        current: SearchCriteria,
        payload: JsonObject,
    ): SearchCriteria {
        val maxPriceEur = (payload["maxPriceEur"] as? JsonPrimitive)?.intOrNull
        val minRooms = (payload["minRooms"] as? JsonPrimitive)?.intOrNull
        val neighborhood = (payload["neighborhood"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
        val minSqm = (payload["minSqm"] as? JsonPrimitive)?.intOrNull
        val energyClasses = (payload["energyClasses"] as? JsonArray)
            ?.mapNotNull { el ->
                val name = (el as? JsonPrimitive)?.contentOrNull
                EnergyClass.entries.firstOrNull { it.name == name }
            }
            ?.toSet()
            ?: current.energyClasses
        val amenities = (payload["amenities"] as? JsonArray)
            ?.mapNotNull { el ->
                val name = (el as? JsonPrimitive)?.contentOrNull
                Amenity.entries.firstOrNull { it.name == name }
            }
            ?.toSet()
            ?: current.amenities
        val sortBy = (payload["sortBy"] as? JsonPrimitive)?.contentOrNull
            ?.let { raw -> SortOrder.entries.firstOrNull { it.name == raw } }
            ?: current.sortBy

        return current.copy(
            maxPriceEur = maxPriceEur,
            minRooms = minRooms,
            neighborhood = neighborhood,
            minSqm = minSqm,
            energyClasses = energyClasses,
            amenities = amenities,
            sortBy = sortBy,
        )
    }

    private fun activeErrorReporter(): UiErrorReporter = when (_uiState.value.inspector.streamMode) {
        StreamSourceMode.LIVE_SSE -> liveErrorReporter
        StreamSourceMode.OFFLINE_REPLAY -> offlineErrorReporter
    }

    private fun syncErrorExchanges() {
        val history = activeErrorReporter().exchangeHistory
        _uiState.update { state ->
            state.copy(
                inspector = state.inspector.copy(errorExchanges = history),
            )
        }
    }

    private fun appendLog(
        level: InspectorLogLevel,
        source: String,
        message: String,
    ) {
        val entry = InspectorLogEntry(
            id = logSequence.incrementAndGet(),
            level = level,
            source = source,
            message = message,
        )
        _uiState.update { state ->
            val updated = (listOf(entry) + state.inspector.logs).take(MAX_LOG_ENTRIES)
            state.copy(inspector = state.inspector.copy(logs = updated))
        }
    }

    companion object {
        private const val DEFAULT_SURFACE_ID = "nestscout-search-surface"
        private const val MAX_LOG_ENTRIES = 60
    }
}
