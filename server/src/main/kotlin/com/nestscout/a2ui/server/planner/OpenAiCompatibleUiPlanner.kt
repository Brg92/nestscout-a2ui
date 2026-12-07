package com.nestscout.a2ui.server.planner

import com.nestscout.a2ui.server.config.ServerConfig
import com.nestscout.a2ui.server.repository.PropertyRepository
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class OpenAiChatCompletionRequest(
    val model: String,
    val messages: List<OpenAiMessage>,
    val temperature: Double = 0.1,
    @SerialName("response_format")
    val responseFormat: OpenAiResponseFormat = OpenAiResponseFormat(),
)

@Serializable
internal data class OpenAiMessage(
    val role: String,
    val content: String,
)

@Serializable
internal data class OpenAiResponseFormat(
    val type: String = "json_object",
)

@Serializable
internal data class OpenAiChatCompletionResponse(
    val choices: List<OpenAiChoice> = emptyList(),
)

@Serializable
internal data class OpenAiChoice(
    val message: OpenAiMessage? = null,
)

/**
 * Remote structured output planner targeting OpenAI-compatible `/chat/completions` endpoints
 * (e.g., Ollama, LM Studio, OpenAI, Groq, OpenRouter).
 */
class OpenAiCompatibleUiPlanner(
    repository: PropertyRepository,
    private val httpClient: HttpClient,
    private val apiKey: String? = null,
    private val baseUrl: String = ServerConfig.DEFAULT_OPENAI_BASE_URL,
    private val modelId: String = ServerConfig.DEFAULT_OPENAI_MODEL_ID,
    fallbackPlanner: UiPlanner? = null,
) : AbstractRemoteUiPlanner(repository, fallbackPlanner) {

    override suspend fun requestStructuredPlan(
        systemDirective: String,
        turnPrompt: String,
    ): String {
        val trimmedBase = baseUrl.trimEnd('/')
        val endpoint = if (trimmedBase.endsWith("/chat/completions")) {
            trimmedBase
        } else {
            "$trimmedBase/chat/completions"
        }

        val fullSystemPrompt = buildString {
            appendLine(systemDirective)
            append("Respond ONLY with a single JSON object matching this schema: ")
            append(HttpStructuredUiPlanner.RESPONSE_JSON_SCHEMA.toString())
        }

        val requestPayload = OpenAiChatCompletionRequest(
            model = modelId,
            messages = listOf(
                OpenAiMessage(role = "system", content = fullSystemPrompt),
                OpenAiMessage(role = "user", content = turnPrompt),
            ),
            temperature = 0.1,
            responseFormat = OpenAiResponseFormat(type = "json_object"),
        )

        val response = httpClient.post(endpoint) {
            apiKey?.takeIf { it.isNotBlank() }?.let { key ->
                header(HttpHeaders.Authorization, "Bearer $key")
            }
            contentType(ContentType.Application.Json)
            setBody(requestPayload)
        }

        if (!response.status.isSuccess()) {
            throw PlannerUpstreamException("Upstream OpenAI-compatible planner returned HTTP ${response.status.value}")
        }

        val parsedEnvelope = envelopeJson.decodeFromString(
            OpenAiChatCompletionResponse.serializer(),
            response.bodyAsText(),
        )
        val rawContent = parsedEnvelope.choices
            .firstOrNull()
            ?.message
            ?.content
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: throw PlannerUpstreamException("Upstream OpenAI-compatible response did not contain message content")

        return stripMarkdownJsonFence(rawContent)
    }

    private fun stripMarkdownJsonFence(raw: String): String {
        if (!raw.startsWith("```")) return raw
        val firstNewline = raw.indexOf('\n')
        val lastFence = raw.lastIndexOf("```")
        return if (firstNewline != -1 && lastFence > firstNewline) {
            raw.substring(firstNewline + 1, lastFence).trim()
        } else {
            raw
        }
    }
}
