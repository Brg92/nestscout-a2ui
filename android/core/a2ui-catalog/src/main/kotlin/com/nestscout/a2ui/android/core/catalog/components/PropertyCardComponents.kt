package com.nestscout.a2ui.android.core.catalog.components

import androidx.a2ui.compose.runtime.A2uiComponentProperties
import androidx.a2ui.compose.runtime.A2uiComponentScope
import androidx.a2ui.compose.runtime.A2uiProperty
import androidx.a2ui.compose.ui.A2uiComponent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.nestscout.a2ui.android.core.catalog.components.common.EnergyClassBadge
import com.nestscout.a2ui.android.core.catalog.components.common.NestScoutActionNames
import com.nestscout.a2ui.android.core.catalog.components.common.SkeletonBlock
import com.nestscout.a2ui.android.core.catalog.components.common.TrackCatalogRecomposition
import com.nestscout.a2ui.android.core.catalog.components.common.VerifiedPropertyImage
import com.nestscout.a2ui.android.core.catalog.components.common.dispatchNestScoutAction
import com.nestscout.a2ui.android.core.catalog.theme.NestScoutThemeTokens
import com.nestscout.a2ui.contract.catalog.SubcomponentLoadingState
import com.nestscout.a2ui.contract.domain.EnergyClass
import com.nestscout.a2ui.contract.protocol.A2uiCatalogIds

@Composable
fun PropertyCardV1(
    propertyId: String,
    title: String,
    neighborhood: String,
    priceEur: Int,
    sqm: Int,
    rooms: Int,
    energyClass: EnergyClass,
    imageUrl: String,
    isSkeleton: Boolean,
    onRequestVisit: () -> Unit,
    onCompare: () -> Unit,
    onUnsafeUrlBlocked: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    TrackCatalogRecomposition("PropertyCardV1:$propertyId")
    val spacing = NestScoutThemeTokens.spacing

    Card(
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .fillMaxWidth()
            .testTag(if (isSkeleton) "property-card-v1-skeleton-$propertyId" else "property-card-v1-$propertyId"),
    ) {
        if (isSkeleton) {
            Column(
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
                modifier = Modifier.padding(spacing.md),
            ) {
                SkeletonBlock(modifier = Modifier.fillMaxWidth().height(150.dp))
                SkeletonBlock(modifier = Modifier.width(200.dp).height(20.dp))
                SkeletonBlock(modifier = Modifier.width(140.dp).height(16.dp))
            }
            return@Card
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
            modifier = Modifier.padding(spacing.md),
        ) {
            VerifiedPropertyImage(
                imageUrl = imageUrl,
                contentDescription = title,
                onUnsafeUrlBlocked = onUnsafeUrlBlocked,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp),
            )

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "$neighborhood · $sqm mq · $rooms locali",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                EnergyClassBadge(energyClass = energyClass)
            }

            Text(
                text = "EUR $priceEur/mese",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedButton(
                    onClick = onCompare,
                    modifier = Modifier.weight(1f).testTag("compare-v1-$propertyId"),
                ) {
                    Text("Confronta")
                }
                Button(
                    onClick = onRequestVisit,
                    modifier = Modifier.weight(1f).testTag("request-visit-v1-$propertyId"),
                ) {
                    Text("Richiedi visita")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PropertyCardV2(
    propertyId: String,
    title: String,
    neighborhood: String,
    priceEur: Int,
    pricePerSqm: Int,
    sqm: Int,
    rooms: Int,
    energyClass: EnergyClass,
    imageUrl: String,
    matchScore: Int,
    highlights: List<String>,
    isFavorite: Boolean,
    isSkeleton: Boolean,
    subcomponentLoading: SubcomponentLoadingState,
    onToggleFavorite: (Boolean) -> Unit,
    onRequestVisit: () -> Unit,
    onCompare: () -> Unit,
    onUnsafeUrlBlocked: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    TrackCatalogRecomposition("PropertyCardV1:$propertyId")
    val spacing = NestScoutThemeTokens.spacing

    Card(
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .testTag(if (isSkeleton) "property-card-v2-skeleton-$propertyId" else "property-card-v2-$propertyId"),
    ) {
        if (isSkeleton) {
            Column(
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
                modifier = Modifier.padding(spacing.md),
            ) {
                SkeletonBlock(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .testTag("skeleton-full-image-$propertyId"),
                )
                SkeletonBlock(modifier = Modifier.width(220.dp).height(22.dp))
                SkeletonBlock(modifier = Modifier.width(160.dp).height(18.dp))
            }
            return@Card
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
            modifier = Modifier.padding(spacing.md),
        ) {
            VerifiedPropertyImage(
                imageUrl = imageUrl,
                contentDescription = title,
                isLoading = subcomponentLoading.image,
                onUnsafeUrlBlocked = onUnsafeUrlBlocked,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp),
            )

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (subcomponentLoading.matchScore) {
                    SkeletonBlock(
                        modifier = Modifier
                            .width(96.dp)
                            .height(24.dp)
                            .testTag("match-score-skeleton-$propertyId"),
                    )
                } else {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.testTag("match-score-$propertyId"),
                    ) {
                        Text(
                            text = "$matchScore% affinità",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = spacing.xs, vertical = spacing.xxs),
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EnergyClassBadge(energyClass = energyClass)
                    FilterChip(
                        selected = isFavorite,
                        onClick = { onToggleFavorite(!isFavorite) },
                        label = { Text(if (isFavorite) "Salvato" else "Salva") },
                        modifier = Modifier.testTag("favorite-toggle-$propertyId"),
                    )
                }
            }

            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = "$neighborhood · $sqm mq · $rooms locali",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (subcomponentLoading.price) {
                SkeletonBlock(
                    modifier = Modifier
                        .width(150.dp)
                        .height(26.dp)
                        .testTag("price-skeleton-$propertyId"),
                )
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        text = "EUR $priceEur/mese",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "(EUR $pricePerSqm/mq)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (highlights.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                ) {
                    highlights.take(3).forEach { highlight ->
                        AssistChip(
                            onClick = {},
                            label = { Text(highlight, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedButton(
                    onClick = onCompare,
                    modifier = Modifier.weight(1f).testTag("compare-v2-$propertyId"),
                ) {
                    Text("Confronta")
                }
                Button(
                    onClick = onRequestVisit,
                    modifier = Modifier.weight(1f).testTag("request-visit-v2-$propertyId"),
                ) {
                    Text("Richiedi visita")
                }
            }
        }
    }
}

object PropertyCardV1A2uiComponent : A2uiComponent {
    private val propertyIdProp = A2uiProperty.string("propertyId", required = true)
    private val titleProp = A2uiProperty.string("title", required = true)
    private val neighborhoodProp = A2uiProperty.string("neighborhood", required = true)
    private val priceEurProp = A2uiProperty.number("priceEur", required = true)
    private val sqmProp = A2uiProperty.number("sqm", required = true)
    private val roomsProp = A2uiProperty.number("rooms", required = true)
    private val energyClassProp = A2uiProperty.string("energyClass", required = true)
    private val imageUrlProp = A2uiProperty.string("imageUrl", required = true)
    private val isSkeletonProp = A2uiProperty.booleanWithDefault("isSkeleton", false)

    override val name: String = A2uiCatalogIds.V1.PROPERTY_CARD
    override val description: String = "Certified v1 property card listing apartment attributes."
    override val properties: List<A2uiProperty<*>> = listOf(
        propertyIdProp,
        titleProp,
        neighborhoodProp,
        priceEurProp,
        sqmProp,
        roomsProp,
        energyClassProp,
        imageUrlProp,
        isSkeletonProp,
    )

    @Composable
    override fun A2uiComponentScope.isReady(properties: A2uiComponentProperties): Boolean =
        properties[propertyIdProp] != null && properties[titleProp] != null

    @Composable
    override fun A2uiComponentScope.Content(
        properties: A2uiComponentProperties,
        modifier: Modifier,
    ) {
        val propertyId = properties[propertyIdProp].orEmpty()
        val rawEnergy = properties[energyClassProp].orEmpty()
        val energyClass = EnergyClass.entries.firstOrNull { it.name == rawEnergy } ?: EnergyClass.C

        PropertyCardV1(
            propertyId = propertyId,
            title = properties[titleProp].orEmpty(),
            neighborhood = properties[neighborhoodProp].orEmpty(),
            priceEur = properties[priceEurProp]?.toInt() ?: 0,
            sqm = properties[sqmProp]?.toInt() ?: 0,
            rooms = properties[roomsProp]?.toInt() ?: 1,
            energyClass = energyClass,
            imageUrl = properties[imageUrlProp].orEmpty(),
            isSkeleton = properties[isSkeletonProp] ?: false,
            onRequestVisit = {
                dispatchNestScoutAction(
                    actionName = NestScoutActionNames.REQUEST_VISIT,
                    context = mapOf("propertyId" to propertyId),
                )
            },
            onCompare = {
                dispatchNestScoutAction(
                    actionName = NestScoutActionNames.COMPARE_PROPERTIES,
                    context = mapOf("propertyIds" to listOf(propertyId)),
                )
            },
            modifier = modifier,
        )
    }
}

object PropertyCardV2A2uiComponent : A2uiComponent {
    private val propertyIdProp = A2uiProperty.string("propertyId", required = true)
    private val titleProp = A2uiProperty.string("title", required = true)
    private val neighborhoodProp = A2uiProperty.string("neighborhood", required = true)
    private val priceEurProp = A2uiProperty.number("priceEur", required = true)
    private val pricePerSqmProp = A2uiProperty.number("pricePerSqm", required = true)
    private val sqmProp = A2uiProperty.number("sqm", required = true)
    private val roomsProp = A2uiProperty.number("rooms", required = true)
    private val energyClassProp = A2uiProperty.string("energyClass", required = true)
    private val imageUrlProp = A2uiProperty.string("imageUrl", required = true)
    private val matchScoreProp = A2uiProperty.number("matchScore", required = true)
    private val highlightsProp = A2uiProperty.stringList("highlights", required = false)
    private val isFavoriteBindingProp = A2uiProperty.dynamicBoolean("isFavoriteBinding", required = true)
    private val isSkeletonProp = A2uiProperty.booleanWithDefault("isSkeleton", false)
    private val subcomponentLoadingProp = A2uiProperty.any("subcomponentLoading", required = false)

    override val name: String = A2uiCatalogIds.V2.PROPERTY_CARD
    override val description: String = "Rich v2 property card with granular skeleton states and favorite data binding."
    override val properties: List<A2uiProperty<*>> = listOf(
        propertyIdProp,
        titleProp,
        neighborhoodProp,
        priceEurProp,
        pricePerSqmProp,
        sqmProp,
        roomsProp,
        energyClassProp,
        imageUrlProp,
        matchScoreProp,
        highlightsProp,
        isFavoriteBindingProp,
        isSkeletonProp,
        subcomponentLoadingProp,
    )

    @Composable
    override fun A2uiComponentScope.isReady(properties: A2uiComponentProperties): Boolean =
        properties[propertyIdProp] != null && properties[titleProp] != null

    @Composable
    override fun A2uiComponentScope.Content(
        properties: A2uiComponentProperties,
        modifier: Modifier,
    ) {
        val propertyId = properties[propertyIdProp].orEmpty()
        val rawEnergy = properties[energyClassProp].orEmpty()
        val energyClass = EnergyClass.entries.firstOrNull { it.name == rawEnergy } ?: EnergyClass.C
        val isFavorite = properties.bind(isFavoriteBindingProp) ?: false
        val updateFavorite = properties.bindUpdater(isFavoriteBindingProp)
        val rawLoading = properties[subcomponentLoadingProp] as? Map<*, *>
        val loadingState = SubcomponentLoadingState(
            image = rawLoading?.get("image") as? Boolean ?: false,
            price = rawLoading?.get("price") as? Boolean ?: false,
            matchScore = rawLoading?.get("matchScore") as? Boolean ?: false,
        )

        PropertyCardV2(
            propertyId = propertyId,
            title = properties[titleProp].orEmpty(),
            neighborhood = properties[neighborhoodProp].orEmpty(),
            priceEur = properties[priceEurProp]?.toInt() ?: 0,
            pricePerSqm = properties[pricePerSqmProp]?.toInt() ?: 0,
            sqm = properties[sqmProp]?.toInt() ?: 0,
            rooms = properties[roomsProp]?.toInt() ?: 1,
            energyClass = energyClass,
            imageUrl = properties[imageUrlProp].orEmpty(),
            matchScore = (properties[matchScoreProp]?.toInt() ?: 0).coerceIn(0, 100),
            highlights = properties[highlightsProp].orEmpty(),
            isFavorite = isFavorite,
            isSkeleton = properties[isSkeletonProp] ?: false,
            subcomponentLoading = loadingState,
            onToggleFavorite = { next -> updateFavorite?.invoke(next) },
            onRequestVisit = {
                dispatchNestScoutAction(
                    actionName = NestScoutActionNames.REQUEST_VISIT,
                    context = mapOf("propertyId" to propertyId),
                )
            },
            onCompare = {
                dispatchNestScoutAction(
                    actionName = NestScoutActionNames.COMPARE_PROPERTIES,
                    context = mapOf("propertyIds" to listOf(propertyId)),
                )
            },
            modifier = modifier,
        )
    }
}
