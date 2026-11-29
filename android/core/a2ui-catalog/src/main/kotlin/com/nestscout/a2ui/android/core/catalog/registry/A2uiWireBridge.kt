package com.nestscout.a2ui.android.core.catalog.registry

import androidx.a2ui.model.protocol.A2uiClientEventMessage
import androidx.a2ui.model.protocol.A2uiComponentPayload
import androidx.a2ui.model.protocol.A2uiCreateSurfaceMessage
import androidx.a2ui.model.protocol.A2uiDeleteSurfaceMessage
import androidx.a2ui.model.protocol.A2uiServerToClientMessage
import androidx.a2ui.model.protocol.A2uiUpdateComponentsMessage
import androidx.a2ui.model.protocol.A2uiUpdateDataModelMessage
import com.nestscout.a2ui.android.core.security.SafeFallbackCardSpec
import com.nestscout.a2ui.contract.protocol.A2uiComponentNode
import com.nestscout.a2ui.contract.protocol.A2uiWireEvent
import com.nestscout.a2ui.contract.protocol.UiActionEvent
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

/**
 * Bridges `:shared:a2ui-contract` wire models and `androidx.a2ui` protocol messages.
 */
object A2uiWireBridge {

    fun toEngineMessage(event: A2uiWireEvent): A2uiServerToClientMessage = when (event) {
        is A2uiWireEvent.CreateSurface -> A2uiCreateSurfaceMessage(
            surfaceId = event.surfaceId,
            catalogId = event.catalogId,
        )

        is A2uiWireEvent.UpdateComponents -> A2uiUpdateComponentsMessage(
            surfaceId = event.surfaceId,
            components = event.components.map(::toComponentPayload),
        )

        is A2uiWireEvent.UpdateDataModel -> A2uiUpdateDataModelMessage(
            surfaceId = event.surfaceId,
            path = event.path,
            value = jsonElementToPlainValue(event.contents),
        )

        is A2uiWireEvent.DeleteSurface -> A2uiDeleteSurfaceMessage(
            surfaceId = event.surfaceId,
        )
    }

    fun toComponentPayload(node: A2uiComponentNode): A2uiComponentPayload {
        require(node.component.size == 1) {
            "A2uiComponentNode '${node.id}' must contain exactly one component entry"
        }
        val (type, propsJson) = node.component.entries.first()
        val rawProps = jsonObjectToPlainMap(propsJson)
        return A2uiComponentPayload(
            id = node.id,
            type = type,
            properties = rawProps,
        )
    }

    fun buildFallbackPatchMessage(
        surfaceId: String,
        spec: SafeFallbackCardSpec,
    ): A2uiUpdateComponentsMessage = A2uiUpdateComponentsMessage(
        surfaceId = surfaceId,
        components = listOf(
            A2uiComponentPayload(
                id = spec.componentId,
                type = SafeFallbackA2uiComponent.COMPONENT_NAME,
                properties = mapOf(
                    "componentId" to spec.componentId,
                    "title" to spec.title,
                    "message" to spec.message,
                    "errorCode" to spec.errorCode.name,
                    "strategy" to spec.strategy.name,
                    "retryExhausted" to spec.retryExhausted,
                ),
            ),
        ),
    )

    fun toContractActionEvent(message: A2uiClientEventMessage): UiActionEvent {
        val actionName = (message.context["actionName"] as? String)
            ?.takeIf { it.isNotBlank() }
            ?: message.type
        val jsonContext = plainMapToJsonObject(message.context)
        return UiActionEvent(
            surfaceId = message.surfaceId,
            componentId = message.componentId,
            actionName = actionName,
            payload = jsonContext,
        )
    }

    fun jsonObjectToPlainMap(obj: JsonObject): Map<String, Any?> =
        obj.mapValues { (_, value) -> jsonElementToPlainValue(value) }

    fun jsonElementToPlainValue(element: JsonElement): Any? = when (element) {
        is JsonNull -> null
        is JsonPrimitive -> {
            if (element.isString) {
                element.content
            } else {
                element.booleanOrNull
                    ?: element.longOrNull?.let { lng ->
                        if (lng in Int.MIN_VALUE..Int.MAX_VALUE) lng.toInt() else lng
                    }
                    ?: element.doubleOrNull
                    ?: element.content
            }
        }
        is JsonArray -> element.map(::jsonElementToPlainValue)
        is JsonObject -> jsonObjectToPlainMap(element)
    }

    fun plainMapToJsonObject(map: Map<String, Any?>): JsonObject =
        JsonObject(map.mapValues { (_, v) -> plainValueToJsonElement(v) })

    private fun plainValueToJsonElement(value: Any?): JsonElement = when (value) {
        null -> JsonNull
        is JsonElement -> value
        is Boolean -> JsonPrimitive(value)
        is Number -> JsonPrimitive(value)
        is String -> JsonPrimitive(value)
        is Iterable<*> -> JsonArray(value.map(::plainValueToJsonElement))
        is Map<*, *> -> JsonObject(
            value.entries.associate { (k, v) -> k.toString() to plainValueToJsonElement(v) },
        )
        else -> JsonPrimitive(value.toString())
    }
}
