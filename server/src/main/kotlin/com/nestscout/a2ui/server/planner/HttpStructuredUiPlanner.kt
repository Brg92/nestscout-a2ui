package com.nestscout.a2ui.server.planner

import com.nestscout.a2ui.server.config.PlannerProvider
import com.nestscout.a2ui.server.config.ServerConfig
import com.nestscout.a2ui.server.repository.PropertyRepository
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
internal data class GenerateContentRequest(
    val systemInstruction: ContentEnvelope,
    val contents: List<ContentEnvelope>,
    val generationConfig: StructuredGenerationConfig,
)

@Serializable
internal data class ContentEnvelope(
    val role: String? = null,
    val parts: List<TextPart>,
)

@Serializable
internal data class TextPart(
    val text: String,
)

@Serializable
internal data class StructuredGenerationConfig(
    val temperature: Double = 0.1,
    val responseMimeType: String = "application/json",
    val responseJsonSchema: JsonObject,
)

@Serializable
internal data class GenerateContentResponse(
    val candidates: List<CandidateEnvelope> = emptyList(),
)

@Serializable
internal data class CandidateEnvelope(
    val content: ContentEnvelope? = null,
)

@Serializable
internal data class RemoteStructuredPlan(
    val intent: PlannedIntent,
    val summaryBanner: String,
    val selections: List<PlannedPropertySelection> = emptyList(),
    val showFilterSheet: Boolean = false,
    val winnerPropertyId: String? = null,
    val targetVisitPropertyId: String? = null,
    val agencyNote: String? = null,
)

/**
 * Remote structured output planner targeting REST generateContent with Draft 2020-12 responseJsonSchema.
 * Never embeds credentials in source code or URLs; factual fields remain grounded by GroundingHydrator.
 */
class HttpStructuredUiPlanner(
    private val apiKey: String,
    repository: PropertyRepository,
    private val httpClient: HttpClient,
    private val baseUrl: String = ServerConfig.DEFAULT_PLANNER_BASE_URL,
    private val modelId: String = ServerConfig.DEFAULT_PLANNER_MODEL_ID,
    fallbackPlanner: UiPlanner? = null,
) : AbstractRemoteUiPlanner(repository, fallbackPlanner) {

    init {
        require(apiKey.isNotBlank()) { "API key must not be blank for HttpStructuredUiPlanner" }
    }

    override suspend fun requestStructuredPlan(
        systemDirective: String,
        turnPrompt: String,
    ): String {
        val endpoint = "${baseUrl.trimEnd('/')}/v1beta/models/$modelId:generateContent"
        val requestPayload = GenerateContentRequest(
            systemInstruction = ContentEnvelope(
                parts = listOf(TextPart(text = systemDirective)),
            ),
            contents = listOf(
                ContentEnvelope(
                    role = "user",
                    parts = listOf(TextPart(text = turnPrompt)),
                ),
            ),
            generationConfig = StructuredGenerationConfig(
                temperature = 0.1,
                responseMimeType = "application/json",
                responseJsonSchema = RESPONSE_JSON_SCHEMA,
            ),
        )

        val response = httpClient.post(endpoint) {
            header(API_KEY_HEADER, apiKey)
            contentType(ContentType.Application.Json)
            setBody(requestPayload)
        }

        if (!response.status.isSuccess()) {
            throw PlannerUpstreamException("Upstream planner returned HTTP ${response.status.value}")
        }

        val parsedEnvelope = envelopeJson.decodeFromString(
            GenerateContentResponse.serializer(),
            response.bodyAsText(),
        )
        return parsedEnvelope.candidates
            .firstOrNull()
            ?.content
            ?.parts
            ?.firstOrNull()
            ?.text
            ?.takeIf { it.isNotBlank() }
            ?: throw PlannerUpstreamException("Upstream structured response did not contain a text part")
    }

    companion object {
        const val API_KEY_HEADER = "x-goog-api-key"

        val RESPONSE_JSON_SCHEMA: JsonObject = buildJsonObject {
            put("\$schema", "https://json-schema.org/draft/2020-12/schema")
            put("type", "object")
            put("additionalProperties", false)
            put(
                "required",
                buildJsonArray {
                    add(JsonPrimitive("intent"))
                    add(JsonPrimitive("summaryBanner"))
                    add(JsonPrimitive("selections"))
                },
            )
            put(
                "properties",
                buildJsonObject {
                    put(
                        "intent",
                        buildJsonObject {
                            put("type", "string")
                            put(
                                "enum",
                                buildJsonArray {
                                    add(JsonPrimitive("SEARCH_RESULTS"))
                                    add(JsonPrimitive("COMPARISON"))
                                    add(JsonPrimitive("FILTER_REFINE"))
                                    add(JsonPrimitive("VISIT_FORM"))
                                },
                            )
                        },
                    )
                    put("summaryBanner", buildJsonObject { put("type", "string") })
                    put(
                        "selections",
                        buildJsonObject {
                            put("type", "array")
                            put(
                                "items",
                                buildJsonObject {
                                    put("type", "object")
                                    put("additionalProperties", false)
                                    put(
                                        "required",
                                        buildJsonArray {
                                            add(JsonPrimitive("propertyId"))
                                            add(JsonPrimitive("matchScore"))
                                        },
                                    )
                                    put(
                                        "properties",
                                        buildJsonObject {
                                            put("propertyId", buildJsonObject { put("type", "string") })
                                            put(
                                                "matchScore",
                                                buildJsonObject {
                                                    put("type", "integer")
                                                    put("minimum", 0)
                                                    put("maximum", 100)
                                                },
                                            )
                                        },
                                    )
                                },
                            )
                        },
                    )
                    put("showFilterSheet", buildJsonObject { put("type", "boolean") })
                    put("winnerPropertyId", buildJsonObject { put("type", "string") })
                    put("targetVisitPropertyId", buildJsonObject { put("type", "string") })
                    put("agencyNote", buildJsonObject { put("type", "string") })
                },
            )
        }

        fun createDefaultHttpClient(): HttpClient = HttpClient(CIO) {
            install(ContentNegotiation) {
                json(
                    Json {
                        encodeDefaults = true
                        explicitNulls = false
                        ignoreUnknownKeys = true
                    },
                )
            }
            install(HttpTimeout) {
                requestTimeoutMillis = 15_000
                connectTimeoutMillis = 5_000
                socketTimeoutMillis = 15_000
            }
        }
    }
}

object UiPlannerFactory {
    fun create(
        config: ServerConfig,
        repository: PropertyRepository,
        httpClient: HttpClient? = null,
    ): UiPlanner {
        val mockPlanner = MockUiPlanner(repository)
        if (config.mockMode) {
            return mockPlanner
        }
        val client = httpClient ?: HttpStructuredUiPlanner.createDefaultHttpClient()
        return when (config.plannerProvider) {
            PlannerProvider.GEMINI -> HttpStructuredUiPlanner(
                apiKey = requireNotNull(config.remoteApiKey),
                repository = repository,
                httpClient = client,
                baseUrl = config.plannerBaseUrl,
                modelId = config.plannerModelId,
                fallbackPlanner = mockPlanner,
            )
            PlannerProvider.OPENAI_COMPATIBLE -> OpenAiCompatibleUiPlanner(
                repository = repository,
                httpClient = client,
                apiKey = config.remoteApiKey,
                baseUrl = config.plannerBaseUrl,
                modelId = config.plannerModelId,
                fallbackPlanner = mockPlanner,
            )
        }
    }
}
