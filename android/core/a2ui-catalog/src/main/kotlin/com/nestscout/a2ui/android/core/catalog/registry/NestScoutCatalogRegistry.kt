package com.nestscout.a2ui.android.core.catalog.registry

import androidx.a2ui.compose.ui.A2uiCatalog
import androidx.a2ui.compose.ui.A2uiComponent
import androidx.a2ui.compose.ui.A2uiMessageProcessor
import androidx.a2ui.compose.ui.catalog.A2uiBasicCatalogV1
import androidx.a2ui.model.processor.A2uiMessageProcessor as EngineMessageProcessor
import androidx.a2ui.model.protocol.A2uiExecutionContext
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.material3.a2ui.catalog.A2uiAudioPlayerRenderer
import androidx.compose.material3.a2ui.catalog.A2uiImageRenderer
import androidx.compose.material3.a2ui.catalog.A2uiVideoRenderer
import androidx.compose.material3.a2ui.catalog.MaterialA2uiBasicCatalogV1Defaults
import androidx.compose.material3.a2ui.catalog.materialA2uiBasicCatalogV1
import com.nestscout.a2ui.android.core.catalog.components.FilterRefineSheetV1A2uiComponent
import com.nestscout.a2ui.android.core.catalog.components.FilterRefineSheetV2A2uiComponent
import com.nestscout.a2ui.android.core.catalog.components.NeighborhoodChipV2A2uiComponent
import com.nestscout.a2ui.android.core.catalog.components.PropertyCardV1A2uiComponent
import com.nestscout.a2ui.android.core.catalog.components.PropertyCardV2A2uiComponent
import com.nestscout.a2ui.android.core.catalog.components.PropertyComparisonTableV1A2uiComponent
import com.nestscout.a2ui.android.core.catalog.components.PropertyComparisonTableV2A2uiComponent
import com.nestscout.a2ui.android.core.catalog.components.VisitRequestFormV1A2uiComponent
import com.nestscout.a2ui.android.core.catalog.components.VisitRequestFormV2A2uiComponent
import com.nestscout.a2ui.android.core.catalog.components.common.VerifiedPropertyImage
import com.nestscout.a2ui.android.core.security.ExternalUrlAllowlist
import com.nestscout.a2ui.android.core.security.ImageUrlAllowlist
import com.nestscout.a2ui.contract.protocol.A2uiCatalogIds
import com.nestscout.a2ui.contract.protocol.ClientCapabilities

enum class CatalogMode {
    V1_AND_V2,
    V1_ONLY,
    BASIC_ONLY,
    ;

    fun toClientCapabilities(): ClientCapabilities = when (this) {
        V1_AND_V2 -> ClientCapabilities(
            supportedCatalogIds = setOf(
                A2uiCatalogIds.BASIC_M3_CATALOG_ID,
                A2uiCatalogIds.NESTSCOUT_V1_CATALOG_ID,
                A2uiCatalogIds.NESTSCOUT_V2_CATALOG_ID,
            ),
            maxComparisonItems = 3,
        )

        V1_ONLY -> ClientCapabilities(
            supportedCatalogIds = setOf(
                A2uiCatalogIds.BASIC_M3_CATALOG_ID,
                A2uiCatalogIds.NESTSCOUT_V1_CATALOG_ID,
            ),
            maxComparisonItems = 2,
        )

        BASIC_ONLY -> ClientCapabilities(
            supportedCatalogIds = setOf(
                A2uiCatalogIds.BASIC_M3_CATALOG_ID,
            ),
            maxComparisonItems = 1,
        )
    }
}

/**
 * Assembles strictly allowlisted Material 3 + NestScout `v1`/`v2` catalogs for `A2uiMessageProcessor`.
 */
class NestScoutCatalogRegistry(
    private val v1Components: List<A2uiComponent> = DEFAULT_V1_COMPONENTS,
    private val v2Components: List<A2uiComponent> = DEFAULT_V2_COMPONENTS,
    private val urlAllowlist: ImageUrlAllowlist = ImageUrlAllowlist(),
    private val externalUrlAllowlist: ExternalUrlAllowlist = ExternalUrlAllowlist(),
    private val onAllowedExternalUrlRequested: ((String) -> Unit)? = null,
) {
    private val guardedFunctions = object : A2uiBasicCatalogV1.Functions {
        override fun openUrl(url: String, executionContext: A2uiExecutionContext) {
            externalUrlAllowlist.sanitizeOrNull(url)?.let { safeUrl ->
                onAllowedExternalUrlRequested?.invoke(safeUrl)
            }
        }
    }

    private val verifiedImageRenderer = A2uiImageRenderer { url, contentDescription, _, modifier, onError ->
        VerifiedPropertyImage(
            imageUrl = url,
            contentDescription = contentDescription ?: "Immagine certificata",
            allowlist = urlAllowlist,
            onUnsafeUrlBlocked = { reason ->
                onError(SecurityException("UNSAFE_URL_BLOCKED: $reason"))
            },
            modifier = modifier,
        )
    }

    private val disabledVideoRenderer = A2uiVideoRenderer { _, modifier, _ ->
        Box(modifier = modifier) {
            Text("Riproduzione video esterna disabilitata")
        }
    }

    private val disabledAudioRenderer = A2uiAudioPlayerRenderer { _, _, modifier, _ ->
        Box(modifier = modifier) {
            Text("Riproduzione audio esterna disabilitata")
        }
    }

    fun buildCatalogs(mode: CatalogMode = CatalogMode.V1_AND_V2): List<A2uiCatalog> {
        val upstreamBasic = materialA2uiBasicCatalogV1(
            image = MaterialA2uiBasicCatalogV1Defaults.image(verifiedImageRenderer),
            video = MaterialA2uiBasicCatalogV1Defaults.video(disabledVideoRenderer),
            audioPlayer = MaterialA2uiBasicCatalogV1Defaults.audioPlayer(disabledAudioRenderer),
            functions = guardedFunctions,
        )
        val mergedBasicComponents: List<A2uiComponent> =
            upstreamBasic.components.filterNot { it.name == NestScoutBasicCardComponent.name } +
                listOf(NestScoutBasicCardComponent, SafeFallbackA2uiComponent)

        val basicCatalog = A2uiCatalog(
            catalogId = A2uiCatalogIds.BASIC_M3_CATALOG_ID,
            components = mergedBasicComponents,
            functions = upstreamBasic.functions,
            themeSchema = upstreamBasic.themeSchema,
        )

        val v1Catalog = A2uiCatalog(
            catalogId = A2uiCatalogIds.NESTSCOUT_V1_CATALOG_ID,
            components = mergedBasicComponents + v1Components,
            functions = upstreamBasic.functions,
            themeSchema = upstreamBasic.themeSchema,
        )

        val v2Catalog = A2uiCatalog(
            catalogId = A2uiCatalogIds.NESTSCOUT_V2_CATALOG_ID,
            components = mergedBasicComponents + v1Components + v2Components,
            functions = upstreamBasic.functions,
            themeSchema = upstreamBasic.themeSchema,
        )

        return when (mode) {
            CatalogMode.BASIC_ONLY -> listOf(basicCatalog)
            CatalogMode.V1_ONLY -> listOf(basicCatalog, v1Catalog)
            CatalogMode.V1_AND_V2 -> listOf(basicCatalog, v1Catalog, v2Catalog)
        }
    }

    fun createMessageProcessor(mode: CatalogMode = CatalogMode.V1_AND_V2): EngineMessageProcessor =
        A2uiMessageProcessor(catalogs = buildCatalogs(mode))

    companion object {
        val DEFAULT_V1_COMPONENTS: List<A2uiComponent> = listOf(
            PropertyCardV1A2uiComponent,
            PropertyComparisonTableV1A2uiComponent,
            FilterRefineSheetV1A2uiComponent,
            VisitRequestFormV1A2uiComponent,
        )

        val DEFAULT_V2_COMPONENTS: List<A2uiComponent> = listOf(
            PropertyCardV2A2uiComponent,
            PropertyComparisonTableV2A2uiComponent,
            FilterRefineSheetV2A2uiComponent,
            VisitRequestFormV2A2uiComponent,
            NeighborhoodChipV2A2uiComponent,
        )
    }
}
