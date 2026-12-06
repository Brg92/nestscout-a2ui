package com.nestscout.a2ui.android.core.catalog.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.nestscout.a2ui.android.core.catalog.components.common.AccentPill
import com.nestscout.a2ui.android.core.catalog.components.common.EmojiSectionLabel
import com.nestscout.a2ui.android.core.catalog.components.common.EnergyClassBadge
import com.nestscout.a2ui.android.core.catalog.components.common.MatchScoreRing
import com.nestscout.a2ui.android.core.catalog.components.common.NestScoutMascot
import com.nestscout.a2ui.android.core.catalog.components.common.SafeComponentFallbackCard
import com.nestscout.a2ui.android.core.catalog.components.common.VerifiedPropertyImage
import com.nestscout.a2ui.android.core.catalog.theme.NestScoutTheme
import com.nestscout.a2ui.android.core.catalog.theme.NestScoutThemeTokens
import com.nestscout.a2ui.android.core.security.SafeFallbackCardSpec
import com.nestscout.a2ui.contract.catalog.ComparisonItemV1
import com.nestscout.a2ui.contract.catalog.ComparisonItemV2
import com.nestscout.a2ui.contract.catalog.SubcomponentLoadingState
import com.nestscout.a2ui.contract.catalog.VisitSubmissionStatus
import com.nestscout.a2ui.contract.domain.EnergyClass
import com.nestscout.a2ui.contract.domain.VisitMode
import com.nestscout.a2ui.contract.domain.VisitTimeSlot
import com.nestscout.a2ui.contract.protocol.CorrectionStrategy
import com.nestscout.a2ui.contract.protocol.UiErrorCode

@Preview(showBackground = true, name = "PropertyCard V1 vs V2")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "PropertyCard V1 vs V2 Dark")
@Composable
private fun PropertyCardV1VsV2Preview() {
    NestScoutTheme {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(12.dp)) {
            PropertyCardV1(
                propertyId = "apt-01",
                title = "Bilocale luminoso (v1)",
                neighborhood = "Isola",
                priceEur = 1550,
                sqm = 65,
                rooms = 2,
                energyClass = EnergyClass.A2,
                imageUrl = "https://images.unsplash.com/photo-1502672260266-1c1ef2d93688",
                isSkeleton = false,
                onRequestVisit = {},
                onCompare = {},
            )
            PropertyCardV2(
                propertyId = "apt-01",
                title = "Bilocale luminoso con terrazzo (v2)",
                neighborhood = "Isola",
                priceEur = 1550,
                pricePerSqm = 24,
                sqm = 65,
                rooms = 2,
                energyClass = EnergyClass.A2,
                imageUrl = "https://images.unsplash.com/photo-1502672260266-1c1ef2d93688",
                matchScore = 94,
                highlights = listOf("Terrazzo 18mq", "Metro M5 a 200m"),
                isFavorite = true,
                isSkeleton = false,
                subcomponentLoading = SubcomponentLoadingState(),
                onToggleFavorite = {},
                onRequestVisit = {},
                onCompare = {},
            )
        }
    }
}

@Preview(showBackground = true, name = "PropertyCard V2 Skeleton")
@Composable
private fun PropertyCardV2SkeletonPreview() {
    NestScoutTheme {
        PropertyCardV2(
            propertyId = "apt-skeleton",
            title = "",
            neighborhood = "",
            priceEur = 0,
            pricePerSqm = 0,
            sqm = 0,
            rooms = 0,
            energyClass = EnergyClass.A1,
            imageUrl = "",
            matchScore = 0,
            highlights = emptyList(),
            isFavorite = false,
            isSkeleton = true,
            subcomponentLoading = SubcomponentLoadingState(image = true, price = true, matchScore = true),
            onToggleFavorite = {},
            onRequestVisit = {},
            onCompare = {},
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Preview(showBackground = true, name = "Comparison V1 vs V2")
@Composable
private fun ComparisonPreview() {
    NestScoutTheme {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(12.dp)) {
            PropertyComparisonTableV1(
                items = listOf(
                    ComparisonItemV1("apt-01", "Isola Terrazzo", 1550, 65, 2, 4, 120),
                    ComparisonItemV1("apt-02", "Porta Romana", 1420, 58, 2, 2, 95),
                ),
                onRequestVisit = {},
            )
            PropertyComparisonTableV2(
                items = listOf(
                    ComparisonItemV2("apt-01", "Isola Terrazzo", 1550, 65, 2, 4, 120, EnergyClass.A2, 3),
                    ComparisonItemV2("apt-02", "Porta Romana", 1420, 58, 2, 2, 95, EnergyClass.B, 6),
                ),
                highlightBestValue = true,
                showOnlyDiff = false,
                winnerPropertyId = "apt-01",
                onToggleShowOnlyDiff = {},
                onRequestVisit = {},
            )
        }
    }
}

@Preview(showBackground = true, name = "FilterRefineSheet V2")
@Composable
private fun FilterRefineSheetV2Preview() {
    NestScoutTheme {
        FilterRefineSheetV2(
            availableNeighborhoods = listOf("Isola", "Porta Romana", "Navigli"),
            selectedMaxPriceEur = 1600,
            selectedMinRooms = 2,
            selectedNeighborhood = "Isola",
            selectedMinSqm = 60,
            selectedEnergyClasses = listOf("A2", "A1"),
            selectedAmenities = listOf("TERRACE", "NEAR_METRO"),
            selectedSortBy = "BEST_MATCH",
            matchingCount = 3,
            onMaxPriceChanged = {},
            onMinRoomsChanged = {},
            onNeighborhoodChanged = {},
            onMinSqmChanged = {},
            onEnergyClassesChanged = {},
            onAmenitiesChanged = {},
            onSortByChanged = {},
            onApplyFilters = {},
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Preview(showBackground = true, name = "VisitRequestForm V2")
@Composable
private fun VisitRequestFormV2Preview() {
    NestScoutTheme {
        VisitRequestFormV2(
            propertyId = "apt-01",
            propertyTitle = "Bilocale Isola",
            availableDates = listOf("2026-12-05", "2026-12-09"),
            selectedDate = "2026-12-05",
            selectedTimeSlot = VisitTimeSlot.MORNING,
            selectedVisitMode = VisitMode.IN_PERSON,
            visitorName = "Mario Rossi",
            visitorEmail = "mario@example.com",
            notes = "Preferibilmente ore 10:00",
            explicitConfirmed = true,
            status = VisitSubmissionStatus.CONFIRMED,
            agencyNote = "Visite accompagnate dal referente certificato.",
            onDateSelected = {},
            onTimeSlotSelected = {},
            onVisitModeSelected = {},
            onVisitorNameChanged = {},
            onVisitorEmailChanged = {},
            onNotesChanged = {},
            onExplicitConfirmedChanged = {},
            onConfirmedSubmit = {},
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Preview(showBackground = true, name = "SafeFallbackCard Error State")
@Composable
private fun SafeFallbackCardPreview() {
    NestScoutTheme {
        SafeComponentFallbackCard(
            spec = SafeFallbackCardSpec(
                componentId = "card-unsafe-url",
                title = "Risorsa esterna bloccata",
                message = "Host '192.168.1.1' bloccato dalla policy di sicurezza del client.",
                errorCode = UiErrorCode.UNSAFE_URL_BLOCKED,
                strategy = CorrectionStrategy.ABORT_RETRY_BUDGET_EXCEEDED,
                retryExhausted = true,
            ),
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Preview(showBackground = true, name = "FilterRefineSheet V1")
@Composable
private fun FilterRefineSheetV1Preview() {
    NestScoutTheme {
        FilterRefineSheetV1(
            availableNeighborhoods = listOf("Isola", "Porta Romana", "Navigli"),
            selectedMaxPriceEur = 1500,
            selectedMinRooms = 2,
            selectedNeighborhood = "Isola",
            onMaxPriceChanged = {},
            onMinRoomsChanged = {},
            onNeighborhoodChanged = {},
            onApplyFilters = {},
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Preview(showBackground = true, name = "VisitRequestForm V1")
@Composable
private fun VisitRequestFormV1Preview() {
    NestScoutTheme {
        VisitRequestFormV1(
            propertyId = "apt-01",
            propertyTitle = "Bilocale Isola",
            availableDates = listOf("2026-12-05", "2026-12-09"),
            selectedDate = "2026-12-05",
            selectedTimeSlot = VisitTimeSlot.MORNING,
            visitorName = "Mario Rossi",
            visitorEmail = "mario@example.com",
            notes = "Preferibilmente ore 10:00",
            explicitConfirmed = true,
            onDateSelected = {},
            onTimeSlotSelected = {},
            onVisitorNameChanged = {},
            onVisitorEmailChanged = {},
            onNotesChanged = {},
            onExplicitConfirmedChanged = {},
            onConfirmedSubmit = {},
            modifier = Modifier.padding(12.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Preview(showBackground = true, name = "EnergyClass Badges Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "EnergyClass Badges Dark")
@Composable
private fun EnergyClassBadgesPreview() {
    NestScoutTheme {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(12.dp),
        ) {
            EnergyClass.entries.forEach { energyClass ->
                EnergyClassBadge(energyClass = energyClass)
            }
        }
    }
}

@Preview(showBackground = true, name = "VerifiedPropertyImage States")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "VerifiedPropertyImage States Dark")
@Composable
private fun VerifiedPropertyImageStatesPreview() {
    NestScoutTheme {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(12.dp),
        ) {
            VerifiedPropertyImage(
                imageUrl = "https://images.unsplash.com/photo-1502672260266-1c1ef2d93688",
                contentDescription = "Loading skeleton state",
                isLoading = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp),
            )
            VerifiedPropertyImage(
                imageUrl = "http://192.168.1.1/unsafe.jpg",
                contentDescription = "Blocked host state",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp),
            )
        }
    }
}

@Preview(showBackground = true, name = "Playful Primitives Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Playful Primitives Dark")
@Composable
private fun PlayfulPrimitivesPreview() {
    NestScoutTheme(animatedSkeletons = false) {
        val accents = NestScoutThemeTokens.accents
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(12.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NestScoutMascot()
                MatchScoreRing(score = 94)
                MatchScoreRing(score = 76)
                MatchScoreRing(score = 55)
            }
            EmojiSectionLabel(emoji = "✨", text = "Pills & Accents")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AccentPill(text = "Mint", emoji = "🌿", containerColor = accents.mint, contentColor = accents.onMint)
                AccentPill(text = "Coral", emoji = "🏡", containerColor = accents.coral, contentColor = accents.onCoral)
                AccentPill(text = "Sun", emoji = "📍", containerColor = accents.sun, contentColor = accents.onSun)
            }
        }
    }
}
