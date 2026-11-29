package com.nestscout.a2ui.android.core.catalog

import androidx.a2ui.compose.ui.testing.A2uiTestController
import androidx.a2ui.compose.ui.testing.A2uiTestSurface
import androidx.a2ui.model.protocol.A2uiComponentPayload
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import com.nestscout.a2ui.android.core.catalog.components.common.NestScoutActionNames
import com.nestscout.a2ui.android.core.catalog.registry.A2uiWireBridge
import com.nestscout.a2ui.android.core.catalog.registry.CatalogMode
import com.nestscout.a2ui.android.core.catalog.registry.NestScoutCatalogRegistry
import com.nestscout.a2ui.android.core.catalog.theme.NestScoutTheme
import com.nestscout.a2ui.contract.protocol.A2uiCatalogIds
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NestScoutComponentsUiTest {

    private val registry = NestScoutCatalogRegistry()
    private val v2Catalog = registry.buildCatalogs(CatalogMode.V1_AND_V2)
        .first { it.id == A2uiCatalogIds.NESTSCOUT_V2_CATALOG_ID }
    private val v1Catalog = registry.buildCatalogs(CatalogMode.V1_ONLY)
        .first { it.id == A2uiCatalogIds.NESTSCOUT_V1_CATALOG_ID }

    @Test
    fun propertyCardV2_progressiveSkeletonTransition_andTwoWayFavoriteBinding() = runComposeUiTest {
        val baseProps = mapOf<String, Any?>(
            "propertyId" to "apt-01",
            "title" to "Bilocale luminoso con terrazzo piantumato",
            "neighborhood" to "Isola",
            "priceEur" to 1550,
            "pricePerSqm" to 23,
            "sqm" to 65,
            "rooms" to 2,
            "energyClass" to "A2",
            "imageUrl" to "https://images.unsplash.com/photo-1502672260266-1c1ef2d93688",
            "matchScore" to 94,
            "highlights" to listOf("Terrazzo esposto a sud", "Metro M5 Isola"),
            "isFavoriteBinding" to mapOf("path" to "/favorites/apt-01"),
            "isSkeleton" to true,
            "subcomponentLoading" to mapOf("image" to true, "price" to true, "matchScore" to true),
        )

        val controller = A2uiTestController(
            catalog = v2Catalog,
            initialComponents = listOf(
                A2uiComponentPayload(
                    id = "root",
                    type = A2uiCatalogIds.V2.PROPERTY_CARD,
                    properties = baseProps,
                ),
            ),
            initialData = mapOf("favorites" to mapOf("apt-01" to false)),
        )
        controller.start()

        setContent {
            NestScoutTheme(animatedSkeletons = false) {
                A2uiTestSurface(
                    controller.surface,
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            }
        }

        onNodeWithTag("property-card-v2-skeleton-apt-01").assertIsDisplayed()

        val partialLoadingProps = baseProps + mapOf(
            "isSkeleton" to false,
            "subcomponentLoading" to mapOf("image" to false, "price" to true, "matchScore" to true),
        )
        controller.updateComponent("root", A2uiCatalogIds.V2.PROPERTY_CARD, partialLoadingProps)
        controller.waitForIdle()
        waitForIdle()

        onNodeWithText("Bilocale luminoso con terrazzo piantumato").assertIsDisplayed()
        onNodeWithTag("price-skeleton-apt-01").assertIsDisplayed()
        onNodeWithTag("match-score-skeleton-apt-01").assertIsDisplayed()

        val hydratedProps = baseProps + mapOf(
            "isSkeleton" to false,
            "subcomponentLoading" to mapOf("image" to false, "price" to false, "matchScore" to false),
        )
        controller.updateComponent("root", A2uiCatalogIds.V2.PROPERTY_CARD, hydratedProps)
        controller.waitForIdle()
        waitForIdle()

        onNodeWithText("EUR 1550/mese").assertIsDisplayed()
        onNodeWithText("94% affinità").assertIsDisplayed()

        onNodeWithTag("favorite-toggle-apt-01").performClick()
        controller.waitForIdle()
        waitForIdle()
        assertEquals(true, controller.getRawData("/favorites/apt-01"))
        onNodeWithText("Salvato").assertIsDisplayed()

        onNodeWithTag("request-visit-v2-apt-01").performScrollTo().performClick()
        controller.waitForIdle()
        waitForIdle()
        val action = A2uiWireBridge.toContractActionEvent(controller.outboundEvents.single())
        assertEquals(NestScoutActionNames.REQUEST_VISIT, action.actionName)
    }

    @Test
    fun propertyComparisonTableV2_highlightsWinner_andFiltersIdenticalRowsViaTwoWayBinding() = runComposeUiTest {
        val items = listOf(
            mapOf(
                "propertyId" to "apt-01",
                "title" to "Bilocale Isola",
                "priceEur" to 1550,
                "sqm" to 65,
                "rooms" to 2,
                "floor" to 4,
                "condoFeesEur" to 140,
                "energyClass" to "A2",
                "transitMinutes" to 3,
            ),
            mapOf(
                "propertyId" to "apt-04",
                "title" to "Bilocale Porta Romana",
                "priceEur" to 1680,
                "sqm" to 68,
                "rooms" to 2,
                "floor" to 5,
                "condoFeesEur" to 160,
                "energyClass" to "A4",
                "transitMinutes" to 4,
            ),
        )

        val controller = A2uiTestController(
            catalog = v2Catalog,
            initialComponents = listOf(
                A2uiComponentPayload(
                    id = "root",
                    type = A2uiCatalogIds.V2.PROPERTY_COMPARISON_TABLE,
                    properties = mapOf(
                        "items" to items,
                        "highlightBestValue" to true,
                        "showOnlyDiffBinding" to mapOf("path" to "/comparison/showOnlyDiff"),
                        "winnerPropertyId" to "apt-04",
                    ),
                ),
            ),
            initialData = mapOf("comparison" to mapOf("showOnlyDiff" to false)),
        )
        controller.start()

        setContent {
            NestScoutTheme(animatedSkeletons = false) {
                A2uiTestSurface(
                    controller.surface,
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            }
        }

        onNodeWithTag("winner-badge-apt-04").assertIsDisplayed()
        onNodeWithTag("comparison-row-price").assertIsDisplayed()
        onNodeWithTag("comparison-row-rooms").assertIsDisplayed()

        onNodeWithTag("comparison-show-only-diff-toggle").performClick()
        controller.waitForIdle()
        waitForIdle()

        assertEquals(true, controller.getRawData("/comparison/showOnlyDiff"))
        onNodeWithTag("comparison-row-price").assertIsDisplayed()
        onNodeWithTag("comparison-row-rooms").assertDoesNotExist()
    }

    @Test
    fun filterRefineSheetV2_updatesTwoWayFilterBindings_andDispatchesRefineAction() = runComposeUiTest {
        val controller = A2uiTestController(
            catalog = v2Catalog,
            initialComponents = listOf(
                A2uiComponentPayload(
                    id = "root",
                    type = A2uiCatalogIds.V2.FILTER_REFINE_SHEET,
                    properties = mapOf(
                        "availableNeighborhoods" to listOf("Isola", "Navigli", "Porta Romana"),
                        "maxPriceBinding" to mapOf("path" to "/filters/maxPriceEur"),
                        "minRoomsBinding" to mapOf("path" to "/filters/minRooms"),
                        "neighborhoodBinding" to mapOf("path" to "/filters/neighborhood"),
                        "minSqmBinding" to mapOf("path" to "/filters/minSqm"),
                        "energyClassesBinding" to mapOf("path" to "/filters/energyClasses"),
                        "amenitiesBinding" to mapOf("path" to "/filters/amenities"),
                        "sortByBinding" to mapOf("path" to "/filters/sortBy"),
                        "matchingCount" to 12,
                    ),
                ),
            ),
            initialData = mapOf(
                "filters" to mapOf(
                    "maxPriceEur" to null,
                    "minRooms" to null,
                    "neighborhood" to null,
                    "minSqm" to null,
                    "energyClasses" to emptyList<String>(),
                    "amenities" to emptyList<String>(),
                    "sortBy" to "RELEVANCE",
                ),
            ),
        )
        controller.start()

        setContent {
            NestScoutTheme(animatedSkeletons = false) {
                A2uiTestSurface(
                    controller.surface,
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            }
        }

        onNodeWithTag("filter-v2-price-1500").performClick()
        onNodeWithTag("filter-v2-zone-Isola").performClick()
        onNodeWithTag("filter-v2-energy-A4").performScrollTo().performClick()
        controller.waitForIdle()
        waitForIdle()

        assertEquals(1500, (controller.getRawData("/filters/maxPriceEur") as? Number)?.toInt())
        assertEquals("Isola", controller.getRawData("/filters/neighborhood"))
        assertEquals(listOf("A4"), controller.getRawData("/filters/energyClasses"))

        onNodeWithTag("filter-v2-apply").performScrollTo().performClick()
        controller.waitForIdle()
        waitForIdle()

        val action = A2uiWireBridge.toContractActionEvent(controller.outboundEvents.single())
        assertEquals(NestScoutActionNames.REFINE_FILTERS, action.actionName)
    }

    @Test
    fun visitRequestFormV2_blocksUnconfirmedSubmit_andDispatchesOnlyAfterExplicitConfirmation() = runComposeUiTest {
        val controller = A2uiTestController(
            catalog = v2Catalog,
            initialComponents = listOf(
                A2uiComponentPayload(
                    id = "root",
                    type = A2uiCatalogIds.V2.VISIT_REQUEST_FORM,
                    properties = mapOf(
                        "propertyId" to "apt-01",
                        "propertyTitle" to "Bilocale Isola",
                        "availableDates" to listOf("2026-12-02", "2026-12-05"),
                        "dateBinding" to mapOf("path" to "/visitForm/preferredDate"),
                        "timeSlotBinding" to mapOf("path" to "/visitForm/timeSlot"),
                        "visitModeBinding" to mapOf("path" to "/visitForm/visitMode"),
                        "visitorNameBinding" to mapOf("path" to "/visitForm/visitorName"),
                        "visitorEmailBinding" to mapOf("path" to "/visitForm/visitorEmail"),
                        "notesBinding" to mapOf("path" to "/visitForm/notes"),
                        "explicitConfirmedBinding" to mapOf("path" to "/visitForm/explicitConfirmed"),
                        "statusBinding" to mapOf("path" to "/visitForm/status"),
                        "agencyNote" to "Conferma richiesta prima dell'invio.",
                    ),
                ),
            ),
            initialData = mapOf(
                "visitForm" to mapOf(
                    "preferredDate" to "2026-12-02",
                    "timeSlot" to "MORNING",
                    "visitMode" to "IN_PERSON",
                    "visitorName" to "",
                    "visitorEmail" to "",
                    "notes" to "",
                    "explicitConfirmed" to false,
                    "status" to "IDLE",
                ),
            ),
        )
        controller.start()

        setContent {
            NestScoutTheme(animatedSkeletons = false) {
                A2uiTestSurface(
                    controller.surface,
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            }
        }

        onNodeWithTag("visit-agency-note").assertIsDisplayed()
        onNodeWithTag("visit-name-input").performScrollTo().performTextReplacement("Giulia Verdi")
        onNodeWithTag("visit-email-input").performScrollTo()
            .performTextReplacement("giulia.verdi@example.com")
        controller.waitForIdle()
        waitForIdle()

        onNodeWithTag("visit-submit-button").performScrollTo().assertIsNotEnabled()
        assertTrue(controller.outboundEvents.isEmpty(), "Submit must remain blocked while explicitConfirmed is false")

        onNodeWithTag("visit-explicit-confirm-checkbox").performScrollTo().performClick()
        controller.waitForIdle()
        waitForIdle()

        assertEquals(true, controller.getRawData("/visitForm/explicitConfirmed"))
        onNodeWithTag("visit-submit-button").performScrollTo().assertIsEnabled()

        onNodeWithTag("visit-submit-button").performClick()
        controller.waitForIdle()
        waitForIdle()

        assertEquals("SUBMITTING", controller.getRawData("/visitForm/status"))
        val event = A2uiWireBridge.toContractActionEvent(controller.outboundEvents.single())
        assertEquals(NestScoutActionNames.SUBMIT_VISIT, event.actionName)
        assertEquals("true", event.payload["explicitConfirmed"]?.toString())
    }

    @Test
    fun catalogV1Downgrade_rendersV1ComponentsCleanly() = runComposeUiTest {
        val controller = A2uiTestController(
            catalog = v1Catalog,
            initialComponents = listOf(
                A2uiComponentPayload(
                    id = "root",
                    type = A2uiCatalogIds.V1.PROPERTY_CARD,
                    properties = mapOf(
                        "propertyId" to "apt-02",
                        "title" to "Monolocale vista Darsena",
                        "neighborhood" to "Navigli",
                        "priceEur" to 1050,
                        "sqm" to 40,
                        "rooms" to 1,
                        "energyClass" to "B",
                        "imageUrl" to "https://images.unsplash.com/photo-1522708323590-d24dbb6b0267",
                        "isSkeleton" to false,
                    ),
                ),
            ),
        )
        controller.start()

        setContent {
            NestScoutTheme(animatedSkeletons = false) {
                A2uiTestSurface(
                    controller.surface,
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            }
        }

        onNodeWithTag("property-card-v1-apt-02").assertIsDisplayed()
        onNodeWithText("Monolocale vista Darsena").assertIsDisplayed()
        onNodeWithText("EUR 1050/mese").assertIsDisplayed()
    }
}
