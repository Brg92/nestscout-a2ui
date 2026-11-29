package com.nestscout.a2ui.android.core.catalog.registry

import androidx.a2ui.compose.runtime.A2uiComponentProperties
import androidx.a2ui.compose.runtime.A2uiComponentScope
import androidx.a2ui.compose.runtime.A2uiProperty
import androidx.a2ui.compose.ui.A2uiComponent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.a2ui.catalog.MaterialA2uiBasicCatalogV1Defaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.nestscout.a2ui.android.core.catalog.components.common.SafeComponentFallbackCard
import com.nestscout.a2ui.android.core.catalog.theme.NestScoutThemeTokens
import com.nestscout.a2ui.android.core.security.SafeFallbackCardSpec
import com.nestscout.a2ui.contract.protocol.CorrectionStrategy
import com.nestscout.a2ui.contract.protocol.UiErrorCode

/**
 * Internal A2UI catalog component used to replace any quarantined or failed node in-place
 * with [SafeComponentFallbackCard] while keeping sibling components interactive.
 */
object SafeFallbackA2uiComponent : A2uiComponent {
    const val COMPONENT_NAME = "SafeFallbackCard"

    private val componentIdProp = A2uiProperty.string("componentId", required = true)
    private val titleProp = A2uiProperty.string("title", required = true)
    private val messageProp = A2uiProperty.string("message", required = true)
    private val errorCodeProp = A2uiProperty.string("errorCode", required = true)
    private val strategyProp = A2uiProperty.string("strategy", required = false)
    private val retryExhaustedProp = A2uiProperty.booleanWithDefault("retryExhausted", true)

    override val name: String = COMPONENT_NAME
    override val description: String = "Displays a verified client-side fallback card when a component fails validation."
    override val properties: List<A2uiProperty<*>> = listOf(
        componentIdProp,
        titleProp,
        messageProp,
        errorCodeProp,
        strategyProp,
        retryExhaustedProp,
    )

    @Composable
    override fun A2uiComponentScope.isReady(properties: A2uiComponentProperties): Boolean =
        properties[componentIdProp] != null && properties[titleProp] != null

    @Composable
    override fun A2uiComponentScope.Content(
        properties: A2uiComponentProperties,
        modifier: Modifier,
    ) {
        val rawCode = properties[errorCodeProp].orEmpty()
        val parsedCode = UiErrorCode.entries.firstOrNull { it.name == rawCode }
            ?: UiErrorCode.RENDER_EXCEPTION
        val rawStrategy = properties[strategyProp].orEmpty()
        val parsedStrategy = CorrectionStrategy.entries.firstOrNull { it.name == rawStrategy }
            ?: CorrectionStrategy.ABORT_RETRY_BUDGET_EXCEEDED

        SafeComponentFallbackCard(
            spec = SafeFallbackCardSpec(
                componentId = properties[componentIdProp].orEmpty(),
                title = properties[titleProp].orEmpty(),
                message = properties[messageProp].orEmpty(),
                errorCode = parsedCode,
                strategy = parsedStrategy,
                retryExhausted = properties[retryExhaustedProp] ?: true,
            ),
            modifier = modifier,
        )
    }
}

/**
 * Basic Catalog `Card` component supporting both upstream `child` component references
 * and grounded server `title`/`body` summary cards.
 */
object NestScoutBasicCardComponent : A2uiComponent {
    private val childProp = A2uiProperty.componentId("child", required = false)
    private val titleProp = A2uiProperty.dynamicString("title", required = false)
    private val bodyProp = A2uiProperty.dynamicString("body", required = false)

    override val name: String = "Card"
    override val description: String = "Material 3 card supporting child reference or title/body text."
    override val properties: List<A2uiProperty<*>> = listOf(childProp, titleProp, bodyProp)

    @Composable
    override fun A2uiComponentScope.isReady(properties: A2uiComponentProperties): Boolean {
        val hasChild = properties[childProp] != null
        val hasTitleOrBody = properties.bind(titleProp) != null || properties.bind(bodyProp) != null
        return hasChild || hasTitleOrBody
    }

    @Composable
    override fun A2uiComponentScope.Content(
        properties: A2uiComponentProperties,
        modifier: Modifier,
    ) {
        val childId = properties[childProp]
        if (!childId.isNullOrBlank()) {
            with(MaterialA2uiBasicCatalogV1Defaults.card) {
                Content(properties = properties, modifier = modifier)
            }
            return
        }

        val title = properties.bind(titleProp).orEmpty()
        val body = properties.bind(bodyProp).orEmpty()
        val spacing = NestScoutThemeTokens.spacing

        Card(
            shape = MaterialTheme.shapes.medium,
            modifier = modifier
                .fillMaxWidth()
                .testTag("basic-summary-card"),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
                modifier = Modifier.padding(spacing.md),
            ) {
                if (title.isNotBlank()) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (body.isNotBlank()) {
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
