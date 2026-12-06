package com.nestscout.a2ui.android.core.security

import com.nestscout.a2ui.contract.protocol.A2uiCatalogIds
import com.nestscout.a2ui.contract.protocol.A2uiComponentNode
import com.nestscout.a2ui.contract.protocol.A2uiWireEvent
import com.nestscout.a2ui.contract.protocol.ClientCapabilities
import com.nestscout.a2ui.contract.protocol.UiErrorCode
import com.nestscout.a2ui.contract.protocol.VisitRequestSubmission
import com.nestscout.a2ui.contract.schema.ContractSchemaValidator
import com.nestscout.a2ui.contract.schema.ValidationResult
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

data class RejectedComponent(
    val componentId: String,
    val componentType: String,
    val errorCode: UiErrorCode,
    val reason: String,
)

sealed interface NodeSanitizationResult {
    data class Valid(val node: A2uiComponentNode) : NodeSanitizationResult
    data class Rejected(val rejected: RejectedComponent) : NodeSanitizationResult
}

sealed interface WireEventSanitizationResult {
    data class Accepted(val event: A2uiWireEvent) : WireEventSanitizationResult
    data class PartiallyAccepted(
        val sanitizedEvent: A2uiWireEvent.UpdateComponents,
        val rejectedComponents: List<RejectedComponent>,
    ) : WireEventSanitizationResult

    data class RejectedSurface(
        val surfaceId: String,
        val errorCode: UiErrorCode,
        val reason: String,
    ) : WireEventSanitizationResult
}

/**
 * Validates incoming A2UI wire events, component schemas, data binding paths, and image URLs
 * before they reach the Compose A2UI renderer, and guards outgoing visit mutations.
 */
class PayloadSanitizer(
    private val imageUrlAllowlist: ImageUrlAllowlist = ImageUrlAllowlist(),
    private val externalUrlAllowlist: ExternalUrlAllowlist = ExternalUrlAllowlist(),
) {

    fun sanitizeWireEvent(
        event: A2uiWireEvent,
        capabilities: ClientCapabilities = ClientCapabilities(),
    ): WireEventSanitizationResult {
        if (event.surfaceId.isBlank()) {
            return WireEventSanitizationResult.RejectedSurface(
                surfaceId = event.surfaceId,
                errorCode = UiErrorCode.SCHEMA_VALIDATION_FAILED,
                reason = "surfaceId must not be blank",
            )
        }

        return when (event) {
            is A2uiWireEvent.CreateSurface -> sanitizeCreateSurface(event, capabilities)
            is A2uiWireEvent.UpdateComponents -> sanitizeUpdateComponents(event, capabilities)
            is A2uiWireEvent.UpdateDataModel -> sanitizeUpdateDataModel(event)
            is A2uiWireEvent.DeleteSurface -> WireEventSanitizationResult.Accepted(event)
        }
    }

    fun inspectNode(
        node: A2uiComponentNode,
        capabilities: ClientCapabilities = ClientCapabilities(),
    ): NodeSanitizationResult {
        if (node.id.isBlank()) {
            return NodeSanitizationResult.Rejected(
                RejectedComponent(
                    componentId = node.id,
                    componentType = "unknown",
                    errorCode = UiErrorCode.SCHEMA_VALIDATION_FAILED,
                    reason = "Component node id must not be blank",
                ),
            )
        }

        if (node.component.size != 1) {
            return NodeSanitizationResult.Rejected(
                RejectedComponent(
                    componentId = node.id,
                    componentType = node.component.keys.joinToString(",").ifEmpty { "empty" },
                    errorCode = UiErrorCode.SCHEMA_VALIDATION_FAILED,
                    reason = "Component node must declare exactly one component type entry",
                ),
            )
        }

        val (componentType, props) = node.component.entries.first()

        if (!isComponentPermitted(componentType, capabilities)) {
            return NodeSanitizationResult.Rejected(
                RejectedComponent(
                    componentId = node.id,
                    componentType = componentType,
                    errorCode = UiErrorCode.UNKNOWN_COMPONENT,
                    reason = "Component '$componentType' is not registered in active client catalog capabilities",
                ),
            )
        }

        if (componentType in BASIC_CATALOG_COMPONENTS) {
            return inspectBasicComponent(node, componentType, props)
        }

        val schemaValidation = ContractSchemaValidator.validateComponent(componentType, props)
        if (schemaValidation is ValidationResult.Invalid) {
            val joinedErrors = schemaValidation.errors.joinToString("; ")
            val classifiedError = if (schemaValidation.errors.any { it.contains("Binding.path") }) {
                UiErrorCode.INVALID_DATA_BINDING
            } else {
                UiErrorCode.SCHEMA_VALIDATION_FAILED
            }
            return NodeSanitizationResult.Rejected(
                RejectedComponent(
                    componentId = node.id,
                    componentType = componentType,
                    errorCode = classifiedError,
                    reason = joinedErrors,
                ),
            )
        }

        val bindingError = inspectNestedBindingPaths(props)
        if (bindingError != null) {
            return NodeSanitizationResult.Rejected(
                RejectedComponent(
                    componentId = node.id,
                    componentType = componentType,
                    errorCode = UiErrorCode.INVALID_DATA_BINDING,
                    reason = bindingError,
                ),
            )
        }

        if (componentType == A2uiCatalogIds.V1.PROPERTY_CARD ||
            componentType == A2uiCatalogIds.V2.PROPERTY_CARD
        ) {
            val isSkeleton = (props["isSkeleton"] as? JsonPrimitive)?.contentOrNull?.toBooleanStrictOrNull() ?: false
            val rawImageUrl = (props["imageUrl"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            if (!isSkeleton || rawImageUrl.isNotBlank()) {
                when (val urlCheck = imageUrlAllowlist.validate(rawImageUrl)) {
                    is ClientUrlValidationResult.Allowed -> {
                        val normalizedProps = if (urlCheck.normalizedUrl != rawImageUrl) {
                            JsonObject(props + ("imageUrl" to JsonPrimitive(urlCheck.normalizedUrl)))
                        } else {
                            props
                        }
                        return NodeSanitizationResult.Valid(
                            node.copy(component = mapOf(componentType to normalizedProps)),
                        )
                    }

                    is ClientUrlValidationResult.Blocked -> {
                        return NodeSanitizationResult.Rejected(
                            RejectedComponent(
                                componentId = node.id,
                                componentType = componentType,
                                errorCode = UiErrorCode.UNSAFE_URL_BLOCKED,
                                reason = urlCheck.reason,
                            ),
                        )
                    }
                }
            }
        }

        return NodeSanitizationResult.Valid(node)
    }

    fun isValidBindingPath(path: String): Boolean {
        if (path.isBlank() || path.length > MAX_BINDING_PATH_LENGTH) return false
        if (!path.startsWith("/")) return false
        if (path == "/") return true
        val segments = path.drop(1).split('/')
        if (segments.size > MAX_BINDING_DEPTH) return false
        return segments.all { seg ->
            seg.isNotEmpty() && seg != "." && seg != ".." && BINDING_SEGMENT_REGEX.matches(seg)
        }
    }

    fun validateVisitSubmission(submission: VisitRequestSubmission): ValidationResult {
        val base = ContractSchemaValidator.validateVisitSubmission(submission)
        if (base is ValidationResult.Invalid) return base

        val extraErrors = buildList {
            if (submission.notes.length > MAX_VISIT_NOTES_LENGTH) {
                add("notes must not exceed $MAX_VISIT_NOTES_LENGTH characters")
            }
            if (CONTROL_CHAR_REGEX.containsMatchIn(submission.visitorName)) {
                add("visitorName must not contain control characters")
            }
        }
        return if (extraErrors.isEmpty()) ValidationResult.Valid else ValidationResult.Invalid(extraErrors)
    }

    private fun sanitizeCreateSurface(
        event: A2uiWireEvent.CreateSurface,
        capabilities: ClientCapabilities,
    ): WireEventSanitizationResult {
        if (event.rootComponentId.isBlank()) {
            return WireEventSanitizationResult.RejectedSurface(
                surfaceId = event.surfaceId,
                errorCode = UiErrorCode.SCHEMA_VALIDATION_FAILED,
                reason = "rootComponentId must not be blank",
            )
        }

        val knownCatalog = event.catalogId in KNOWN_CATALOG_IDS
        val supportedByClient = event.catalogId in capabilities.supportedCatalogIds
        if (!knownCatalog || !supportedByClient) {
            return WireEventSanitizationResult.RejectedSurface(
                surfaceId = event.surfaceId,
                errorCode = UiErrorCode.UNKNOWN_COMPONENT,
                reason = "Catalog '${event.catalogId}' is not supported by active client capabilities",
            )
        }

        return WireEventSanitizationResult.Accepted(event)
    }

    private fun sanitizeUpdateComponents(
        event: A2uiWireEvent.UpdateComponents,
        capabilities: ClientCapabilities,
    ): WireEventSanitizationResult {
        if (event.components.isEmpty()) {
            return WireEventSanitizationResult.RejectedSurface(
                surfaceId = event.surfaceId,
                errorCode = UiErrorCode.SCHEMA_VALIDATION_FAILED,
                reason = "UpdateComponents must contain at least one component node",
            )
        }

        val acceptedNodes = ArrayList<A2uiComponentNode>(event.components.size)
        val rejected = mutableListOf<RejectedComponent>()

        event.components.forEach { node ->
            when (val result = inspectNode(node, capabilities)) {
                is NodeSanitizationResult.Valid -> acceptedNodes += result.node
                is NodeSanitizationResult.Rejected -> rejected += result.rejected
            }
        }

        return if (rejected.isEmpty()) {
            WireEventSanitizationResult.Accepted(event.copy(components = acceptedNodes))
        } else {
            WireEventSanitizationResult.PartiallyAccepted(
                sanitizedEvent = event.copy(components = acceptedNodes),
                rejectedComponents = rejected,
            )
        }
    }

    private fun sanitizeUpdateDataModel(
        event: A2uiWireEvent.UpdateDataModel,
    ): WireEventSanitizationResult {
        if (!isValidBindingPath(event.path)) {
            return WireEventSanitizationResult.RejectedSurface(
                surfaceId = event.surfaceId,
                errorCode = UiErrorCode.INVALID_DATA_BINDING,
                reason = "Invalid UpdateDataModel path: '${event.path}'",
            )
        }
        val contentsError = inspectDataModelContents(event.contents)
        if (contentsError != null) {
            return WireEventSanitizationResult.RejectedSurface(
                surfaceId = event.surfaceId,
                errorCode = UiErrorCode.SCHEMA_VALIDATION_FAILED,
                reason = contentsError,
            )
        }
        return WireEventSanitizationResult.Accepted(event)
    }

    private fun inspectDataModelContents(element: JsonElement): String? {
        var nodeCount = 0

        fun visit(current: JsonElement, depth: Int): String? {
            if (depth > MAX_DATA_MODEL_DEPTH) {
                return "UpdateDataModel.contents exceeds max depth ($MAX_DATA_MODEL_DEPTH)"
            }
            nodeCount += 1
            if (nodeCount > MAX_DATA_MODEL_NODES) {
                return "UpdateDataModel.contents exceeds max node count ($MAX_DATA_MODEL_NODES)"
            }
            return when (current) {
                is JsonObject -> {
                    for ((key, value) in current) {
                        if (key.length > MAX_BINDING_PATH_LENGTH) {
                            return "UpdateDataModel.contents key exceeds max length ($MAX_BINDING_PATH_LENGTH)"
                        }
                        visit(value, depth + 1)?.let { return it }
                    }
                    null
                }

                is JsonArray -> {
                    for (item in current) {
                        visit(item, depth + 1)?.let { return it }
                    }
                    null
                }

                is JsonPrimitive -> {
                    if (current.isString) {
                        val content = current.content
                        if (content.length > MAX_DATA_MODEL_STRING_LENGTH) {
                            return "UpdateDataModel.contents string exceeds max length ($MAX_DATA_MODEL_STRING_LENGTH)"
                        }
                        if (CONTROL_CHAR_REGEX.containsMatchIn(content)) {
                            return "UpdateDataModel.contents contains disallowed control characters"
                        }
                    }
                    null
                }

                JsonNull -> null
            }
        }

        return visit(element, depth = 1)
    }

    private fun inspectBasicComponent(
        node: A2uiComponentNode,
        componentType: String,
        props: JsonObject,
    ): NodeSanitizationResult {
        val bindingError = inspectNestedBindingPaths(props)
        if (bindingError != null) {
            return NodeSanitizationResult.Rejected(
                RejectedComponent(
                    componentId = node.id,
                    componentType = componentType,
                    errorCode = UiErrorCode.INVALID_DATA_BINDING,
                    reason = bindingError,
                ),
            )
        }

        val actionError = inspectBasicComponentActions(props)
        if (actionError != null) {
            val errorCode = if (actionError.contains("allowlist") || actionError.contains("https") || actionError.contains("URL")) {
                UiErrorCode.UNSAFE_URL_BLOCKED
            } else {
                UiErrorCode.SCHEMA_VALIDATION_FAILED
            }
            return NodeSanitizationResult.Rejected(
                RejectedComponent(
                    componentId = node.id,
                    componentType = componentType,
                    errorCode = errorCode,
                    reason = actionError,
                ),
            )
        }

        if (componentType == "Image") {
            val rawUrl = (props["url"] as? JsonPrimitive)?.contentOrNull
                ?: (props["imageUrl"] as? JsonPrimitive)?.contentOrNull
                ?: ""
            return when (val urlCheck = imageUrlAllowlist.validate(rawUrl)) {
                is ClientUrlValidationResult.Allowed -> NodeSanitizationResult.Valid(node)
                is ClientUrlValidationResult.Blocked -> NodeSanitizationResult.Rejected(
                    RejectedComponent(
                        componentId = node.id,
                        componentType = componentType,
                        errorCode = UiErrorCode.UNSAFE_URL_BLOCKED,
                        reason = urlCheck.reason,
                    ),
                )
            }
        }
        return NodeSanitizationResult.Valid(node)
    }

    private fun inspectBasicComponentActions(props: JsonObject): String? {
        val actionObj = props["action"] as? JsonObject ?: return null
        val eventObj = actionObj["event"] as? JsonObject
        val actionName = (actionObj["name"] as? JsonPrimitive)?.contentOrNull
            ?: (eventObj?.get("name") as? JsonPrimitive)?.contentOrNull
        val functionCall = actionObj["functionCall"] as? JsonObject
            ?: actionObj["openUrl"] as? JsonPrimitive

        if (actionName != null && (actionName.isBlank() || actionName.length > MAX_ACTION_NAME_LENGTH)) {
            return "Basic component action name must be 1..$MAX_ACTION_NAME_LENGTH characters"
        }

        val openUrlCandidate = when {
            functionCall is JsonPrimitive -> functionCall.contentOrNull
            functionCall is JsonObject -> {
                val callName = (functionCall["call"] as? JsonPrimitive)?.contentOrNull
                if (callName == "openUrl") {
                    val args = functionCall["args"] as? JsonObject
                    (args?.get("url") as? JsonPrimitive)?.contentOrNull
                } else {
                    null
                }
            }
            else -> null
        }

        if (openUrlCandidate != null) {
            val urlCheck = externalUrlAllowlist.validate(openUrlCandidate)
            if (urlCheck is ClientUrlValidationResult.Blocked) {
                return urlCheck.reason
            }
        }

        return null
    }

    private fun inspectNestedBindingPaths(element: JsonElement, prefix: String = ""): String? {
        return when (element) {
            is JsonObject -> {
                for ((key, value) in element) {
                    val fieldPath = if (prefix.isEmpty()) key else "$prefix.$key"
                    if ((key.endsWith("Binding") || key == "binding") && value is JsonObject) {
                        val rawPath = (value["path"] as? JsonPrimitive)?.contentOrNull
                            ?: return "$fieldPath.path is missing"
                        if (!isValidBindingPath(rawPath)) {
                            return "$fieldPath.path '$rawPath' violates client binding path policy"
                        }
                    } else if (key == "path" && value is JsonPrimitive && value.isString && element.size == 1) {
                        val rawPath = value.content
                        if (!isValidBindingPath(rawPath)) {
                            return "$fieldPath '$rawPath' violates client binding path policy"
                        }
                    }
                    inspectNestedBindingPaths(value, fieldPath)?.let { return it }
                }
                null
            }

            is JsonArray -> {
                element.forEachIndexed { idx, item ->
                    inspectNestedBindingPaths(item, "$prefix[$idx]")?.let { return it }
                }
                null
            }

            else -> null
        }
    }

    private fun isComponentPermitted(
        componentType: String,
        capabilities: ClientCapabilities,
    ): Boolean = when {
        componentType in BASIC_CATALOG_COMPONENTS ->
            A2uiCatalogIds.BASIC_M3_CATALOG_ID in capabilities.supportedCatalogIds

        componentType in A2uiCatalogIds.V1.allComponents ->
            capabilities.supportsV1()

        componentType in A2uiCatalogIds.V2.allComponents ->
            capabilities.supportsV2()

        else -> false
    }

    companion object {
        const val MAX_BINDING_PATH_LENGTH = 128
        const val MAX_BINDING_DEPTH = 8
        const val MAX_VISIT_NOTES_LENGTH = 500
        const val MAX_DATA_MODEL_DEPTH = 8
        const val MAX_DATA_MODEL_NODES = 250
        const val MAX_DATA_MODEL_STRING_LENGTH = 4096
        const val MAX_ACTION_NAME_LENGTH = 64

        val KNOWN_CATALOG_IDS: Set<String> = setOf(
            A2uiCatalogIds.BASIC_M3_CATALOG_ID,
            A2uiCatalogIds.NESTSCOUT_V1_CATALOG_ID,
            A2uiCatalogIds.NESTSCOUT_V2_CATALOG_ID,
        )

        val BASIC_CATALOG_COMPONENTS: Set<String> = setOf(
            "Column",
            "Row",
            "Text",
            "Card",
            "Button",
            "Divider",
            "Spacer",
            "Image",
            "TextField",
            "CheckBox",
            "Switch",
            "Slider",
            "Icon",
            "Modal",
        )

        private val BINDING_SEGMENT_REGEX = Regex("^[A-Za-z0-9_\\-]+$")
        private val CONTROL_CHAR_REGEX = Regex("[\\p{Cntrl}&&[^\\r\\n\\t]]")
    }
}
