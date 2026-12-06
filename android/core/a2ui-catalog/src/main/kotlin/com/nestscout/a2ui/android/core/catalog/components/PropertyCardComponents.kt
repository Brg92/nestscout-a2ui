package com.nestscout.a2ui.android.core.catalog.components

import androidx.a2ui.compose.runtime.A2uiComponentProperties
import androidx.a2ui.compose.runtime.A2uiComponentScope
import androidx.a2ui.compose.runtime.A2uiProperty
import androidx.a2ui.compose.ui.A2uiComponent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.nestscout.a2ui.android.core.catalog.components.common.AccentPill
import com.nestscout.a2ui.android.core.catalog.components.common.EnergyClassBadge
import com.nestscout.a2ui.android.core.catalog.components.common.MatchScoreRing
import com.nestscout.a2ui.android.core.catalog.components.common.NestScoutActionNames
import com.nestscout.a2ui.android.core.catalog.components.common.SkeletonBlock
import com.nestscout.a2ui.android.core.catalog.components.common.TrackCatalogRecomposition
import com.nestscout.a2ui.android.core.catalog.components.common.VerifiedPropertyImage
import com.nestscout.a2ui.android.core.catalog.components.common.dispatchNestScoutAction
import com.nestscout.a2ui.android.core.catalog.components.common.highlightTagColors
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

    PlayfulCardContainer(
        modifier = modifier
            .fillMaxWidth()
            .testTag(if (isSkeleton) "property-card-v1-skeleton-$propertyId" else "property-card-v1-$propertyId"),
    ) {
        if (isSkeleton) {
            PropertyCardSkeleton(imageTag = null)
            return@PlayfulCardContainer
        }

        Box(modifier = Modifier.fillMaxWidth().height(168.dp)) {
            VerifiedPropertyImage(
                imageUrl = imageUrl,
                contentDescription = title,
                onUnsafeUrlBlocked = onUnsafeUrlBlocked,
                modifier = Modifier.fillMaxSize(),
            )
            NeighborhoodPill(
                neighborhood = neighborhood,
                modifier = Modifier.align(Alignment.BottomStart).padding(spacing.sm),
            )
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
            modifier = Modifier.padding(spacing.md),
        ) {
            TitleAndEnergyRow(title = title, energyClass = energyClass)
            Text(
                text = "EUR $priceEur/mese",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            PropertyFactsRow(sqm = sqm, rooms = rooms)
            PropertyActionsRow(
                compareTag = "compare-v1-$propertyId",
                visitTag = "request-visit-v1-$propertyId",
                onCompare = onCompare,
                onRequestVisit = onRequestVisit,
            )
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

    PlayfulCardContainer(
        modifier = modifier
            .fillMaxWidth()
            .testTag(if (isSkeleton) "property-card-v2-skeleton-$propertyId" else "property-card-v2-$propertyId"),
    ) {
        if (isSkeleton) {
            PropertyCardSkeleton(imageTag = "skeleton-full-image-$propertyId")
            return@PlayfulCardContainer
        }

        Box(modifier = Modifier.fillMaxWidth().height(184.dp)) {
            VerifiedPropertyImage(
                imageUrl = imageUrl,
                contentDescription = title,
                isLoading = subcomponentLoading.image,
                onUnsafeUrlBlocked = onUnsafeUrlBlocked,
                modifier = Modifier.fillMaxSize(),
            )

            if (subcomponentLoading.matchScore) {
                SkeletonBlock(
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(spacing.sm)
                        .width(112.dp)
                        .height(32.dp)
                        .testTag("match-score-skeleton-$propertyId"),
                )
            } else {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(spacing.sm)
                        .testTag("match-score-$propertyId"),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                    ) {
                        MatchScoreRing(score = matchScore)
                        Text(
                            text = "$matchScore% affinità",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            FavoritePill(
                isFavorite = isFavorite,
                onToggle = { onToggleFavorite(!isFavorite) },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(spacing.sm)
                    .testTag("favorite-toggle-$propertyId"),
            )

            NeighborhoodPill(
                neighborhood = neighborhood,
                modifier = Modifier.align(Alignment.BottomStart).padding(spacing.sm),
            )
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
            modifier = Modifier.padding(spacing.md),
        ) {
            TitleAndEnergyRow(title = title, energyClass = energyClass)

            if (subcomponentLoading.price) {
                SkeletonBlock(
                    shape = CircleShape,
                    modifier = Modifier
                        .width(150.dp)
                        .height(26.dp)
                        .testTag("price-skeleton-$propertyId"),
                )
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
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

            PropertyFactsRow(sqm = sqm, rooms = rooms)

            if (highlights.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                ) {
                    highlights.take(3).forEachIndexed { index, highlight ->
                        val (container, content) = highlightTagColors(index)
                        AccentPill(text = highlight, containerColor = container, contentColor = content)
                    }
                }
            }

            PropertyActionsRow(
                compareTag = "compare-v2-$propertyId",
                visitTag = "request-visit-v2-$propertyId",
                onCompare = onCompare,
                onRequestVisit = onRequestVisit,
            )
        }
    }
}

@Composable
private fun PlayfulCardContainer(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    ElevatedCard(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 3.dp),
        modifier = modifier,
        content = content,
    )
}

@Composable
private fun PropertyCardSkeleton(imageTag: String?) {
    val spacing = NestScoutThemeTokens.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        SkeletonBlock(
            shape = RectangleShape,
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .then(if (imageTag != null) Modifier.testTag(imageTag) else Modifier),
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
            modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.xs),
        ) {
            SkeletonBlock(shape = CircleShape, modifier = Modifier.width(220.dp).height(20.dp))
            SkeletonBlock(shape = CircleShape, modifier = Modifier.width(140.dp).height(24.dp))
            SkeletonBlock(shape = CircleShape, modifier = Modifier.width(180.dp).height(14.dp))
        }
    }
}

@Composable
private fun TitleAndEnergyRow(
    title: String,
    energyClass: EnergyClass,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(NestScoutThemeTokens.spacing.xs),
        verticalAlignment = Alignment.Top,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        EnergyClassBadge(energyClass = energyClass)
    }
}

@Composable
private fun PropertyFactsRow(
    sqm: Int,
    rooms: Int,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(NestScoutThemeTokens.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "🚪 $rooms locali",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "📐 $sqm mq",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun NeighborhoodPill(
    neighborhood: String,
    modifier: Modifier = Modifier,
) {
    val accents = NestScoutThemeTokens.accents
    AccentPill(
        text = neighborhood,
        emoji = "📍",
        containerColor = accents.sun,
        contentColor = accents.onSun,
        modifier = modifier,
    )
}

@Composable
private fun FavoritePill(
    isFavorite: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accents = NestScoutThemeTokens.accents
    val heartScale by animateFloatAsState(
        targetValue = if (isFavorite) 1.2f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioHighBouncy),
        label = "heartScale",
    )
    Surface(
        onClick = onToggle,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
        shadowElevation = 2.dp,
        modifier = modifier
            .heightIn(min = 44.dp)
            .semantics { stateDescription = if (isFavorite) "Salvato nei preferiti" else "Non salvato" },
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Text(
                text = if (isFavorite) "❤️" else "🤍",
                style = MaterialTheme.typography.labelLarge,
                color = if (isFavorite) accents.heart else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.scale(heartScale),
            )
            Text(
                text = if (isFavorite) "Salvato" else "Salva",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun PropertyActionsRow(
    compareTag: String,
    visitTag: String,
    onCompare: () -> Unit,
    onRequestVisit: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(NestScoutThemeTokens.spacing.xs),
        modifier = Modifier.fillMaxWidth(),
    ) {
        FilledTonalButton(
            onClick = onCompare,
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            ),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag(compareTag),
        ) {
            Text("⚖️ Confronta")
        }
        Button(
            onClick = onRequestVisit,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag(visitTag),
        ) {
            Text("📅 Richiedi visita")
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
