package com.nestscout.a2ui.android.feature.search

import androidx.a2ui.model.protocol.A2uiClientErrorMessage
import androidx.a2ui.model.protocol.A2uiClientEventMessage
import androidx.a2ui.model.protocol.A2uiClientToServerMessage
import com.nestscout.a2ui.android.core.catalog.components.common.CatalogRecompositionTracker
import com.nestscout.a2ui.android.core.catalog.components.common.NestScoutActionNames
import com.nestscout.a2ui.android.core.catalog.registry.A2uiWireBridge
import com.nestscout.a2ui.android.core.catalog.registry.CatalogMode
import com.nestscout.a2ui.android.core.catalog.registry.NestScoutCatalogRegistry
import com.nestscout.a2ui.android.core.network.A2uiNetworkException
import com.nestscout.a2ui.android.core.network.A2uiStreamDataSource
import com.nestscout.a2ui.android.core.network.A2uiStreamEmission
import com.nestscout.a2ui.android.core.network.NetworkEndpointConfig
import com.nestscout.a2ui.android.core.network.ReplayScenario
import com.nestscout.a2ui.android.core.network.UiErrorReporter
import com.nestscout.a2ui.android.core.security.FallbackDecision
import com.nestscout.a2ui.android.core.security.PayloadSanitizer
import com.nestscout.a2ui.android.core.security.RejectedComponent
import com.nestscout.a2ui.contract.domain.Amenity
import com.nestscout.a2ui.contract.domain.EnergyClass
import com.nestscout.a2ui.contract.domain.SearchCriteria
import com.nestscout.a2ui.contract.domain.SortOrder
import com.nestscout.a2ui.contract.domain.VisitMode
import com.nestscout.a2ui.contract.domain.VisitTimeSlot
import com.nestscout.a2ui.contract.protocol.A2uiCatalogIds
import com.nestscout.a2ui.contract.protocol.A2uiWireEvent
import com.nestscout.a2ui.contract.protocol.ClientCapabilities
import com.nestscout.a2ui.contract.protocol.UiActionEvent
import com.nestscout.a2ui.contract.protocol.UiErrorCode
import com.nestscout.a2ui.contract.protocol.UiStreamRequest
import com.nestscout.a2ui.contract.protocol.VisitRequestSubmission
import com.nestscout.a2ui.contract.schema.ValidationResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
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
    private val payloadSanitizer: PayloadSanitizer = PayloadSanitizer(),
    private val offlineDataSourceWithDelayFactory: ((ReplayScenario?, Long) -> A2uiStreamDataSource)? = null,
    private val liveDataSourceFactory: ((String) -> A2uiStreamDataSource)? = null,
    private val liveErrorReporterFactory: ((String) -> UiErrorReporter)? = null,
    initialLiveBaseUrl: String = NetworkEndpointConfig.DEFAULT_EMULATOR_BASE_URL,
) {
    private val logSequence = AtomicLong(0L)
    private val prettyJson = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    private val _uiState = MutableStateFlow(
        SearchUiState(
            sessionId = sessionId,
            inspector = InspectorState(
                catalogMode = initialCatalogMode,
                streamMode = initialStreamMode,
                liveBaseUrl = initialLiveBaseUrl,
                serializedCapabilitiesJson = serializeCapabilities(initialCatalogMode),
            ),
        ),
    )
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    /**
     * Dedicated flow for surface host render count so badge/inspector observers
     * do not trigger parent recomposition loops on `NestScoutA2uiSurfaceHost`.
     */
    private val _recompositionCount = MutableStateFlow(0)
    val recompositionCount: StateFlow<Int> = _recompositionCount.asStateFlow()

    private val sessionHost = A2uiSessionHost(
        scope = scope,
        catalogRegistry = catalogRegistry,
        onActiveSurfaceChanged = { surface ->
            _uiState.update { state -> state.copy(activeSurface = surface) }
        },
        onOutboundMessage = ::handleOutboundEvent,
    )

    val recompositionTracker: CatalogRecompositionTracker
        get() = sessionHost.recompositionTracker

    private var streamJob: Job? = null
    private var activeLiveDataSource: A2uiStreamDataSource = liveDataSource
    private var activeLiveErrorReporter: UiErrorReporter = liveErrorReporter
    private var currentSurfaceId: String = DEFAULT_SURFACE_ID
    private var currentSurfaceCatalogId: String = A2uiCatalogIds.NESTSCOUT_V2_CATALOG_ID
    private var lastActionEvent: UiActionEvent? = null

    init {
        sessionHost.attachCatalogMode(initialCatalogMode)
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
                inspector = state.inspector.copy(
                    catalogMode = mode,
                    serializedCapabilitiesJson = serializeCapabilities(mode),
                    componentRecompositions = emptyMap(),
                ),
            )
        }
        _recompositionCount.value = 0
        sessionHost.attachCatalogMode(mode)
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

    fun setReplayDelayMillis(delayMillis: Long) {
        val bounded = delayMillis.coerceIn(0L, 2000L)
        if (_uiState.value.inspector.replayDelayMillis == bounded) return
        _uiState.update { state ->
            state.copy(inspector = state.inspector.copy(replayDelayMillis = bounded))
        }
        appendLog(
            level = InspectorLogLevel.INFO,
            source = "OfflineReplay",
            message = "Velocità replay impostata a ${bounded}ms/frame",
        )
    }

    fun setLiveBaseUrl(baseUrl: String) {
        val trimmed = baseUrl.trim()
        if (trimmed.isEmpty()) return
        liveDataSourceFactory?.let { factory ->
            activeLiveDataSource = factory(trimmed)
        }
        liveErrorReporterFactory?.let { factory ->
            activeLiveErrorReporter = factory(trimmed)
        }
        _uiState.update { state ->
            state.copy(inspector = state.inspector.copy(liveBaseUrl = trimmed))
        }
        appendLog(
            level = InspectorLogLevel.INFO,
            source = "LiveEndpoint",
            message = "Base URL aggiornato a $trimmed",
        )
        if (_uiState.value.inspector.streamMode == StreamSourceMode.LIVE_SSE) {
            startStream(actionEvent = lastActionEvent)
        }
    }

    fun setInspectorOpen(open: Boolean) {
        _uiState.update { state ->
            state.copy(
                isInspectorOpen = open,
                inspector = state.inspector.copy(
                    componentRecompositions = recompositionTracker.snapshot(),
                ),
            )
        }
    }

    fun setDeveloperModeEnabled(enabled: Boolean) {
        if (_uiState.value.isDeveloperModeEnabled == enabled) return
        _uiState.update { state ->
            state.copy(
                isDeveloperModeEnabled = enabled,
                isInspectorOpen = if (enabled) state.isInspectorOpen else false,
            )
        }
        appendLog(
            level = InspectorLogLevel.INFO,
            source = "DeveloperMode",
            message = if (enabled) "Modalità sviluppatore attivata" else "Modalità sviluppatore disattivata",
        )
    }

    fun setDarkThemeOverride(darkTheme: Boolean?) {
        _uiState.update { state -> state.copy(darkThemeOverride = darkTheme) }
    }

    fun runDemoStep(step: InspectorDemoStep) {
        when (step) {
            InspectorDemoStep.SKELETON_HYDRATE -> {
                setReplayDelayMillis(DEMO_REPLAY_DELAY_MS)
                setInspectorOpen(false)
                applyQuickPreset(SearchQuickPreset.SEARCH_MILAN)
            }

            InspectorDemoStep.DATA_BINDING -> {
                setInspectorOpen(false)
                applyQuickPreset(SearchQuickPreset.VISIT)
            }

            InspectorDemoStep.COMPARE_FILTER -> {
                setInspectorOpen(false)
                applyQuickPreset(SearchQuickPreset.COMPARE)
            }

            InspectorDemoStep.CATALOG_DOWNGRADE -> {
                val next = when (_uiState.value.inspector.catalogMode) {
                    CatalogMode.V1_AND_V2 -> CatalogMode.V1_ONLY
                    CatalogMode.V1_ONLY -> CatalogMode.BASIC_ONLY
                    CatalogMode.BASIC_ONLY -> CatalogMode.V1_AND_V2
                }
                setCatalogMode(next)
            }

            InspectorDemoStep.SECURITY_QUARANTINE -> {
                setInspectorOpen(false)
                applyQuickPreset(SearchQuickPreset.ATTACK)
            }
        }
    }

    fun clearInspectorLogs() {
        _uiState.update { state ->
            state.copy(
                inspector = state.inspector.copy(
                    logs = emptyList(),
                    rawFrames = emptyList(),
                ),
            )
        }
    }

    fun recordSurfaceRecomposition() {
        _recompositionCount.update { it + 1 }
        val snapshot = recompositionTracker.snapshot()
        if (snapshot.isNotEmpty()) {
            _uiState.update { state ->
                state.copy(
                    inspector = state.inspector.copy(componentRecompositions = snapshot),
                )
            }
        }
    }

    private fun startStream(actionEvent: UiActionEvent?) {
        streamJob?.cancel()
        val snapshot = _uiState.value
        val inspector = snapshot.inspector
        val capabilities = inspector.catalogMode.toClientCapabilities()
        val request = UiStreamRequest(
            sessionId = snapshot.sessionId,
            query = snapshot.queryInput,
            criteria = snapshot.criteria,
            capabilities = capabilities,
            actionEvent = actionEvent,
        )
        val dataSource = when (inspector.streamMode) {
            StreamSourceMode.LIVE_SSE -> activeLiveDataSource
            StreamSourceMode.OFFLINE_REPLAY -> {
                offlineDataSourceWithDelayFactory?.invoke(
                    inspector.selectedReplayScenario,
                    inspector.replayDelayMillis,
                ) ?: offlineDataSourceFactory(inspector.selectedReplayScenario)
            }
        }
        val reporter = activeErrorReporter()
        reporter.resetTurn(snapshot.sessionId, currentSurfaceId)

        _uiState.update { state ->
            state.copy(
                isStreaming = true,
                errorMessage = null,
                fallbackCards = emptyList(),
                inspector = state.inspector.copy(
                    serializedCapabilitiesJson = serializeCapabilities(inspector.catalogMode),
                    rawFrames = emptyList(),
                ),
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
                    if (throwable is CancellationException) throw throwable
                    val technicalMsg = throwable.message ?: "Errore durante lo streaming A2UI"
                    appendLog(
                        level = InspectorLogLevel.ERROR,
                        source = inspector.streamMode.label,
                        message = technicalMsg,
                    )
                    _uiState.update { state ->
                        state.copy(
                            isStreaming = false,
                            errorMessage = toUserFriendlyErrorMessage(throwable, inspector.streamMode),
                        )
                    }
                }
                .collect { emission ->
                    try {
                        handleEmission(emission)
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: Exception) {
                        val technicalMsg = e.message ?: e::class.simpleName.orEmpty()
                        appendLog(
                            level = InspectorLogLevel.ERROR,
                            source = "EmissionBoundary",
                            message = "Errore gestito su frame #${emission.sequenceNumber}: $technicalMsg",
                        )
                        _uiState.update { state ->
                            state.copy(
                                errorMessage = "Alcuni elementi della risposta non sono stati caricati correttamente.",
                            )
                        }
                    }
                }

            _uiState.update { state ->
                state.copy(
                    isStreaming = false,
                    inspector = state.inspector.copy(
                        componentRecompositions = recompositionTracker.snapshot(),
                    ),
                )
            }
        }
    }

    private suspend fun handleEmission(emission: A2uiStreamEmission) {
        when (emission) {
            is A2uiStreamEmission.WireFrame -> {
                val eventType = when (val event = emission.event) {
                    is A2uiWireEvent.CreateSurface -> {
                        currentSurfaceId = event.surfaceId
                        currentSurfaceCatalogId = event.catalogId
                        activeErrorReporter().resetTurn(_uiState.value.sessionId, event.surfaceId)
                        _uiState.update { it.copy(activeSurfaceCatalogId = event.catalogId) }
                        "createSurface"
                    }

                    is A2uiWireEvent.UpdateComponents -> "updateComponents(${event.components.size})"

                    is A2uiWireEvent.UpdateDataModel -> {
                        val prettyData = runCatching {
                            prettyJson.encodeToString(JsonElement.serializer(), event.contents)
                        }.getOrElse { event.contents.toString() }
                        _uiState.update { state ->
                            state.copy(
                                inspector = state.inspector.copy(liveDataModelJson = prettyData),
                            )
                        }
                        "updateDataModel"
                    }

                    is A2uiWireEvent.DeleteSurface -> "deleteSurface"
                }

                sessionHost.processWireEvent(emission.event)

                val frameRecord = InspectorFrameRecord(
                    sequenceNumber = emission.sequenceNumber,
                    eventType = eventType,
                    rawJson = emission.rawPayload ?: "(raw payload unavailable)",
                    sanitizedSummary = if (emission.rejectedComponents.isEmpty()) {
                        "Accettato"
                    } else {
                        "Accettato con ${emission.rejectedComponents.size} nodi isolati"
                    },
                    strippedNodes = emission.rejectedComponents.map {
                        "${it.componentId.ifBlank { "(blank)" }} [${it.errorCode}]"
                    },
                )

                _uiState.update { state ->
                    state.copy(
                        inspector = state.inspector.copy(
                            framesReceived = state.inspector.framesReceived + 1,
                            rejectedComponentsCount = state.inspector.rejectedComponentsCount +
                                emission.rejectedComponents.size,
                            rawFrames = (listOf(frameRecord) + state.inspector.rawFrames).take(MAX_RAW_FRAMES),
                        ),
                    )
                }

                if (emission.rejectedComponents.isNotEmpty()) {
                    // Async error reporting keeps progressive skeleton -> hydrate smooth.
                    val surfaceId = emission.event.surfaceId
                    val rejected = emission.rejectedComponents
                    scope.launch {
                        handleRejectedComponents(surfaceId, rejected)
                    }
                }
            }

            is A2uiStreamEmission.SurfaceRejected -> {
                val safeSurfaceLabel = emission.surfaceId.ifBlank { "(blank)" }
                val frameRecord = InspectorFrameRecord(
                    sequenceNumber = emission.sequenceNumber,
                    eventType = "surfaceRejected",
                    rawJson = emission.rawPayload ?: "(raw payload unavailable)",
                    sanitizedSummary = "Superficie rifiutata: ${emission.reason}",
                    strippedNodes = listOf("$safeSurfaceLabel [${emission.errorCode}]"),
                )
                _uiState.update { state ->
                    state.copy(
                        inspector = state.inspector.copy(
                            rejectedComponentsCount = state.inspector.rejectedComponentsCount + 1,
                            rawFrames = (listOf(frameRecord) + state.inspector.rawFrames).take(MAX_RAW_FRAMES),
                        ),
                    )
                }
                appendLog(
                    level = InspectorLogLevel.ERROR,
                    source = "PayloadSanitizer",
                    message = "Superficie '$safeSurfaceLabel' rifiutata (${emission.errorCode}): ${emission.reason}",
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
            val safeComponentLabel = rejected.componentId.ifBlank { "(blank)" }
            appendLog(
                level = InspectorLogLevel.WARNING,
                source = "PayloadSanitizer",
                message = "Nodo '$safeComponentLabel' isolato (${rejected.errorCode}): ${rejected.reason}",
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
            if (surfaceId.isNotBlank() && rejected.componentId.isNotBlank()) {
                applyFallbackDecision(surfaceId, outcome.fallbackDecision)
            } else if (outcome.fallbackDecision is FallbackDecision.RenderSafeFallbackCard) {
                val spec = (outcome.fallbackDecision as FallbackDecision.RenderSafeFallbackCard).spec
                _uiState.update { state ->
                    state.copy(
                        fallbackCards = state.fallbackCards + spec,
                        noticeMessage = spec.message,
                    )
                }
            }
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

                if (action.actionName == NestScoutActionNames.SUBMIT_VISIT) {
                    recordBookedVisit(action.payload)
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
                sessionHost.processWireEvent(
                    A2uiWireEvent.UpdateComponents(
                        surfaceId = surfaceId,
                        components = listOf(decision.node),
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
                sessionHost.applySafeFallbackCard(
                    surfaceId = surfaceId,
                    spec = decision.spec,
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

    private fun recordBookedVisit(payload: JsonObject) {
        val visit = BookedVisit(
            propertyId = (payload["propertyId"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
            preferredDate = (payload["preferredDate"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
            timeSlot = (payload["timeSlot"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
            visitMode = (payload["visitMode"] as? JsonPrimitive)?.contentOrNull ?: VisitMode.IN_PERSON.name,
        )
        _uiState.update { state ->
            val alreadyBooked = state.bookedVisits.any {
                it.propertyId == visit.propertyId &&
                    it.preferredDate == visit.preferredDate &&
                    it.timeSlot == visit.timeSlot
            }
            if (alreadyBooked) state else state.copy(bookedVisits = state.bookedVisits + visit)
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
        val slot = enumValueOrNull<VisitTimeSlot>(rawSlot) ?: return false
        val mode = enumValueOrNull<VisitMode>(rawMode) ?: return false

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
        return payloadSanitizer.validateVisitSubmission(submission) is ValidationResult.Valid
    }

    private fun mergeCriteriaFromPayload(
        current: SearchCriteria,
        payload: JsonObject,
    ): SearchCriteria {
        val maxPriceEur = (payload["maxPriceEur"] as? JsonPrimitive)?.intOrNull ?: current.maxPriceEur
        val minRooms = (payload["minRooms"] as? JsonPrimitive)?.intOrNull ?: current.minRooms
        val neighborhood = (payload["neighborhood"] as? JsonPrimitive)?.contentOrNull
            ?.takeIf { it.isNotBlank() }
            ?: current.neighborhood
        val minSqm = (payload["minSqm"] as? JsonPrimitive)?.intOrNull ?: current.minSqm
        val energyClasses = (payload["energyClasses"] as? JsonArray)
            ?.mapNotNull { el -> enumValueOrNull<EnergyClass>((el as? JsonPrimitive)?.contentOrNull) }
            ?.toSet()
            ?: current.energyClasses
        val amenities = (payload["amenities"] as? JsonArray)
            ?.mapNotNull { el -> enumValueOrNull<Amenity>((el as? JsonPrimitive)?.contentOrNull) }
            ?.toSet()
            ?: current.amenities
        val sortBy = (payload["sortBy"] as? JsonPrimitive)?.contentOrNull
            ?.let { raw -> enumValueOrNull<SortOrder>(raw) }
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
        StreamSourceMode.LIVE_SSE -> activeLiveErrorReporter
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

    private fun serializeCapabilities(mode: CatalogMode): String = runCatching {
        prettyJson.encodeToString(ClientCapabilities.serializer(), mode.toClientCapabilities())
    }.getOrElse { "{}" }

    private fun toUserFriendlyErrorMessage(
        throwable: Throwable,
        mode: StreamSourceMode,
    ): String = when {
        throwable is A2uiNetworkException && throwable.statusCode != null ->
            "Il server Live ha risposto con errore HTTP ${throwable.statusCode}. Controlla i dettagli nell'Inspector."

        mode == StreamSourceMode.LIVE_SSE ->
            "Server Live non raggiungibile. Verifica che :server sia avviato (o usa Offline Replay dall'Inspector)."

        else ->
            "Errore durante la lettura della fixture A2UI. Controlla i dettagli nell'Inspector."
    }

    private inline fun <reified T : Enum<T>> enumValueOrNull(rawName: String?): T? {
        if (rawName.isNullOrBlank()) return null
        return enumValues<T>().firstOrNull { it.name == rawName }
    }

    companion object {
        private const val DEFAULT_SURFACE_ID = "nestscout-search-surface"
        private const val MAX_LOG_ENTRIES = 60
        private const val MAX_RAW_FRAMES = 15
        private const val DEMO_REPLAY_DELAY_MS = 700L
    }
}
