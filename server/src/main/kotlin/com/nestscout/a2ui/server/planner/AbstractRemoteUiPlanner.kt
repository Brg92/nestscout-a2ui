package com.nestscout.a2ui.server.planner

import com.nestscout.a2ui.contract.protocol.UiStreamRequest
import com.nestscout.a2ui.server.repository.PropertyRepository
import com.nestscout.a2ui.server.security.NegotiatedCatalog
import kotlinx.serialization.json.Json

/**
 * Base class for remote structured-output planners. Handles deterministic local action routing,
 * certified candidate digest construction, strict JSON decoding, and factual plan sanitization.
 */
abstract class AbstractRemoteUiPlanner(
    protected val repository: PropertyRepository,
    protected val fallbackPlanner: UiPlanner? = null,
) : UiPlanner {

    private val localActionDelegate = MockUiPlanner(repository)

    protected val envelopeJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    protected val strictPlanJson = Json {
        ignoreUnknownKeys = false
        isLenient = false
        encodeDefaults = true
    }

    override suspend fun plan(
        request: UiStreamRequest,
        negotiated: NegotiatedCatalog,
    ): UiTurnPlan {
        // UI mutations and deterministic actions are always validated and resolved locally.
        request.actionEvent?.let { action ->
            return localActionDelegate.resolveActionEvent(request, action, negotiated)
        }

        val candidates = repository.searchScored(request.criteria, request.query)
            .ifEmpty { repository.searchScored(request.criteria) }
            .take(MAX_CANDIDATE_CONTEXT)

        val systemDirective = buildSystemDirective(negotiated.maxComparisonItems)
        val turnPrompt = buildTurnPrompt(request, candidates.map { it.listing.id to it.matchScore })

        return try {
            val rawPlanJson = requestStructuredPlan(systemDirective, turnPrompt)
            val decoded = strictPlanJson.decodeFromString(RemoteStructuredPlan.serializer(), rawPlanJson)
            sanitizeRemotePlan(decoded, negotiated)
        } catch (ex: Exception) {
            val wrapped = ex as? PlannerUpstreamException
                ?: PlannerUpstreamException("Failed to obtain structured UI plan: ${ex.message}", ex)
            fallbackPlanner?.plan(request, negotiated) ?: throw wrapped
        }
    }

    protected abstract suspend fun requestStructuredPlan(
        systemDirective: String,
        turnPrompt: String,
    ): String

    private fun sanitizeRemotePlan(
        remote: RemoteStructuredPlan,
        negotiated: NegotiatedCatalog,
    ): UiTurnPlan {
        val verifiedSelections = remote.selections
            .distinctBy { it.propertyId }
            .filter { repository.findById(it.propertyId) != null }
            .map { it.copy(matchScore = it.matchScore.coerceIn(0, 100)) }

        val effectiveIntent = if (remote.intent == PlannedIntent.VISIT_CONFIRMED) {
            // Confirmations can never originate from unstructured queries without a verified submission.
            PlannedIntent.VISIT_FORM
        } else {
            remote.intent
        }

        val cappedSelections = when (effectiveIntent) {
            PlannedIntent.COMPARISON -> verifiedSelections.take(negotiated.maxComparisonItems)
            else -> verifiedSelections.take(MockUiPlanner.MAX_SEARCH_CARDS)
        }

        val surfaceId = when (effectiveIntent) {
            PlannedIntent.COMPARISON -> MockUiPlanner.SURFACE_COMPARISON
            PlannedIntent.VISIT_FORM -> MockUiPlanner.SURFACE_VISIT
            else -> MockUiPlanner.SURFACE_SEARCH
        }

        val verifiedVisitId = remote.targetVisitPropertyId
            ?.takeIf { repository.findById(it) != null }
            ?: cappedSelections.firstOrNull()?.propertyId

        val verifiedWinner = remote.winnerPropertyId
            ?.takeIf { winner -> cappedSelections.any { it.propertyId == winner } }

        return UiTurnPlan(
            surfaceId = surfaceId,
            intent = effectiveIntent,
            summaryBanner = remote.summaryBanner.trim().ifEmpty { "Risultati certificati disponibili" }.take(180),
            selections = cappedSelections,
            showFilterSheet = remote.showFilterSheet || (effectiveIntent == PlannedIntent.FILTER_REFINE),
            winnerPropertyId = verifiedWinner,
            targetVisitPropertyId = verifiedVisitId,
            agencyNote = remote.agencyNote?.trim()?.take(160),
        )
    }

    private fun buildSystemDirective(maxComparisonItems: Int): String =
        "Select property IDs strictly from the supplied certified catalog digest. " +
            "Never invent IDs or factual prices. Comparison views support at most $maxComparisonItems items."

    private fun buildTurnPrompt(
        request: UiStreamRequest,
        scoredIds: List<Pair<String, Int>>,
    ): String {
        val digest = scoredIds.mapNotNull { (id, score) ->
            val listing = repository.findById(id) ?: return@mapNotNull null
            "${listing.id}|${listing.neighborhood}|rooms=${listing.rooms}|sqm=${listing.sqm}|" +
                "eur=${listing.priceEur}|energy=${listing.energyClass}|score=$score"
        }.joinToString("\n")

        return buildString {
            appendLine("Query: ${request.query}")
            appendLine("Criteria: ${request.criteria}")
            appendLine("CertifiedCandidates:")
            append(digest)
        }
    }

    companion object {
        private const val MAX_CANDIDATE_CONTEXT = 12
    }
}
