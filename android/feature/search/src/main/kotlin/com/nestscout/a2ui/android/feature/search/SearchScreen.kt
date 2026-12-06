package com.nestscout.a2ui.android.feature.search

import androidx.a2ui.model.processor.A2uiSurfaceModel
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nestscout.a2ui.android.core.catalog.components.common.AccentPill
import com.nestscout.a2ui.android.core.catalog.components.common.CatalogRecompositionTracker
import com.nestscout.a2ui.android.core.catalog.components.common.NestScoutMascot
import com.nestscout.a2ui.android.core.catalog.registry.CatalogMode
import com.nestscout.a2ui.android.core.catalog.registry.NestScoutA2uiSurfaceHost
import com.nestscout.a2ui.android.core.catalog.theme.LocalAnimatedSkeletonEnabled
import com.nestscout.a2ui.android.core.catalog.theme.LocalDarkThemeFlag
import com.nestscout.a2ui.android.core.catalog.theme.NestScoutTheme
import com.nestscout.a2ui.android.core.catalog.theme.NestScoutThemeTokens
import com.nestscout.a2ui.android.core.network.ReplayScenario
import kotlinx.coroutines.launch

/** Top-level destinations of the consumer UI. */
enum class SearchTab(
    val emoji: String,
    val label: String,
) {
    SEARCH("🔍", "Cerca"),
    FAVORITES("❤️", "Preferiti"),
    VISITS("📅", "Visite"),
    PROFILE("🙂", "Profilo"),
}

private const val DEVELOPER_MODE_TAP_COUNT = 5

@Composable
fun SearchRoute(
    viewModel: SearchViewModel,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val recompositionCount by viewModel.recompositionCount.collectAsStateWithLifecycle()
    SearchScreen(
        uiState = uiState,
        recompositionCount = recompositionCount,
        onQueryChanged = viewModel::onQueryChanged,
        onSubmitSearch = { viewModel.submitSearch() },
        onApplyPreset = viewModel::applyQuickPreset,
        onOpenInspector = { viewModel.setInspectorOpen(true) },
        onCloseInspector = { viewModel.setInspectorOpen(false) },
        onCatalogModeSelected = viewModel::setCatalogMode,
        onStreamModeSelected = viewModel::setStreamMode,
        onReplayScenarioSelected = viewModel::selectReplayScenario,
        onClearInspectorLogs = viewModel::clearInspectorLogs,
        onSurfaceRecomposition = viewModel::recordSurfaceRecomposition,
        recompositionTracker = viewModel.recompositionTracker,
        onReplayDelaySelected = viewModel::setReplayDelayMillis,
        onLiveBaseUrlApplied = viewModel::setLiveBaseUrl,
        onDeveloperModeChanged = viewModel::setDeveloperModeEnabled,
        onDarkThemeOverrideChanged = viewModel::setDarkThemeOverride,
        onDemoStepSelected = viewModel::runDemoStep,
        modifier = modifier,
    )
}

@Composable
fun SearchScreen(
    uiState: SearchUiState,
    recompositionCount: Int,
    onQueryChanged: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onApplyPreset: (SearchQuickPreset) -> Unit,
    onOpenInspector: () -> Unit,
    onCloseInspector: () -> Unit,
    onCatalogModeSelected: (CatalogMode) -> Unit,
    onStreamModeSelected: (StreamSourceMode) -> Unit,
    onReplayScenarioSelected: (ReplayScenario?) -> Unit,
    onClearInspectorLogs: () -> Unit,
    onSurfaceRecomposition: () -> Unit,
    modifier: Modifier = Modifier,
    recompositionTracker: CatalogRecompositionTracker? = null,
    onReplayDelaySelected: (Long) -> Unit = {},
    onLiveBaseUrlApplied: (String) -> Unit = {},
    onDeveloperModeChanged: (Boolean) -> Unit = {},
    onDarkThemeOverrideChanged: (Boolean?) -> Unit = {},
    onDemoStepSelected: (InspectorDemoStep) -> Unit = {},
) {
    val content: @Composable () -> Unit = {
        SearchScreenContent(
            uiState = uiState,
            recompositionCount = recompositionCount,
            onQueryChanged = onQueryChanged,
            onSubmitSearch = onSubmitSearch,
            onApplyPreset = onApplyPreset,
            onOpenInspector = onOpenInspector,
            onCloseInspector = onCloseInspector,
            onCatalogModeSelected = onCatalogModeSelected,
            onStreamModeSelected = onStreamModeSelected,
            onReplayScenarioSelected = onReplayScenarioSelected,
            onClearInspectorLogs = onClearInspectorLogs,
            onSurfaceRecomposition = onSurfaceRecomposition,
            recompositionTracker = recompositionTracker,
            onReplayDelaySelected = onReplayDelaySelected,
            onLiveBaseUrlApplied = onLiveBaseUrlApplied,
            onDeveloperModeChanged = onDeveloperModeChanged,
            onDarkThemeOverrideChanged = onDarkThemeOverrideChanged,
            onDemoStepSelected = onDemoStepSelected,
            modifier = modifier,
        )
    }

    val override = uiState.darkThemeOverride
    if (override != null && override != LocalDarkThemeFlag.current) {
        NestScoutTheme(
            darkTheme = override,
            animatedSkeletons = LocalAnimatedSkeletonEnabled.current,
            spacing = NestScoutThemeTokens.spacing,
            content = content,
        )
    } else {
        content()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchScreenContent(
    uiState: SearchUiState,
    recompositionCount: Int,
    onQueryChanged: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onApplyPreset: (SearchQuickPreset) -> Unit,
    onOpenInspector: () -> Unit,
    onCloseInspector: () -> Unit,
    onCatalogModeSelected: (CatalogMode) -> Unit,
    onStreamModeSelected: (StreamSourceMode) -> Unit,
    onReplayScenarioSelected: (ReplayScenario?) -> Unit,
    onClearInspectorLogs: () -> Unit,
    onSurfaceRecomposition: () -> Unit,
    recompositionTracker: CatalogRecompositionTracker?,
    onReplayDelaySelected: (Long) -> Unit,
    onLiveBaseUrlApplied: (String) -> Unit,
    onDeveloperModeChanged: (Boolean) -> Unit,
    onDarkThemeOverrideChanged: (Boolean?) -> Unit,
    onDemoStepSelected: (InspectorDemoStep) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by rememberSaveable { mutableStateOf(SearchTab.SEARCH) }
    var mascotTaps by remember { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val isDark = LocalDarkThemeFlag.current

    val onMascotTapped: () -> Unit = {
        if (!uiState.isDeveloperModeEnabled) {
            mascotTaps += 1
            if (mascotTaps >= DEVELOPER_MODE_TAP_COUNT) {
                mascotTaps = 0
                onDeveloperModeChanged(true)
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Modalità sviluppatore attivata $devModeEmoji")
                }
            }
        }
    }

    Scaffold(
        topBar = {
            NestScoutTopBar(
                uiState = uiState,
                isDark = isDark,
                onMascotTapped = onMascotTapped,
                onToggleDarkTheme = { onDarkThemeOverrideChanged(!isDark) },
            )
        },
        bottomBar = {
            NestScoutBottomBar(
                selectedTab = selectedTab,
                visitsCount = uiState.bookedVisits.size,
                onTabSelected = { selectedTab = it },
            )
        },
        floatingActionButton = {
            if (uiState.isDeveloperModeEnabled) {
                DeveloperInspectorFab(
                    recompositionCount = recompositionCount,
                    onClick = onOpenInspector,
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize(),
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (selectedTab) {
                SearchTab.SEARCH -> SearchTabContent(
                    uiState = uiState,
                    onQueryChanged = onQueryChanged,
                    onSubmitSearch = onSubmitSearch,
                    onApplyPreset = onApplyPreset,
                    recompositionTracker = recompositionTracker,
                    onSurfaceRecomposition = onSurfaceRecomposition,
                )

                SearchTab.FAVORITES -> FavoritesTabContent(
                    onGoToSearch = { selectedTab = SearchTab.SEARCH },
                )

                SearchTab.VISITS -> VisitsTabContent(
                    visits = uiState.bookedVisits,
                    onGoToSearch = { selectedTab = SearchTab.SEARCH },
                )

                SearchTab.PROFILE -> ProfileTabContent(
                    uiState = uiState,
                    isDark = isDark,
                    onToggleDarkTheme = { onDarkThemeOverrideChanged(!isDark) },
                    onDeveloperModeChanged = onDeveloperModeChanged,
                    onOpenInspector = onOpenInspector,
                )
            }
        }
    }

    if (uiState.isInspectorOpen) {
        ModalBottomSheet(
            onDismissRequest = onCloseInspector,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            A2uiInspectorPanel(
                inspector = uiState.inspector,
                recompositionCount = recompositionCount,
                onCatalogModeSelected = onCatalogModeSelected,
                onStreamModeSelected = onStreamModeSelected,
                onReplayScenarioSelected = onReplayScenarioSelected,
                onClearLogs = onClearInspectorLogs,
                onClose = onCloseInspector,
                onReplayDelaySelected = onReplayDelaySelected,
                onLiveBaseUrlApplied = onLiveBaseUrlApplied,
                onDemoStepSelected = onDemoStepSelected,
                onDisableDeveloperMode = { onDeveloperModeChanged(false) },
            )
        }
    }
}

@Composable
private fun NestScoutTopBar(
    uiState: SearchUiState,
    isDark: Boolean,
    onMascotTapped: () -> Unit,
    onToggleDarkTheme: () -> Unit,
) {
    val spacing = NestScoutThemeTokens.spacing
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        if (uiState.isDeveloperModeEnabled) {
            DeveloperModeRibbon(
                label = "$devModeEmoji Modalità sviluppatore · ${uiState.inspector.streamMode.label} · ${uiState.inspector.catalogMode.name}",
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.md, vertical = spacing.xs),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClickLabel = "Logo NestScout", onClick = onMascotTapped)
                    .testTag("mascot-logo"),
            ) {
                NestScoutMascot(size = 40.dp)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "NestScout",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Case certificate a Milano",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Surface(
                onClick = onToggleDarkTheme,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
                modifier = Modifier
                    .size(48.dp)
                    .semantics { contentDescription = if (isDark) "Passa al tema chiaro" else "Passa al tema scuro" }
                    .testTag("theme-toggle-button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(text = if (isDark) "☀️" else "🌙", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun DeveloperModeRibbon(label: String) {
    val accents = NestScoutThemeTokens.accents
    Column(modifier = Modifier.testTag("developer-mode-ribbon")) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accents.onDevContainer,
            maxLines = 1,
            modifier = Modifier
                .fillMaxWidth()
                .background(accents.devContainer)
                .padding(horizontal = 16.dp, vertical = 4.dp),
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp),
        ) {
            drawRect(color = accents.devContainer)
            val stripeWidth = size.height * 2.5f
            var x = -size.height
            while (x < size.width) {
                drawLine(
                    color = accents.devStripe,
                    start = Offset(x, size.height),
                    end = Offset(x + size.height, 0f),
                    strokeWidth = stripeWidth / 2f,
                )
                x += stripeWidth
            }
        }
    }
}

@Composable
private fun NestScoutBottomBar(
    selectedTab: SearchTab,
    visitsCount: Int,
    onTabSelected: (SearchTab) -> Unit,
) {
    val accents = NestScoutThemeTokens.accents
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
    ) {
        SearchTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = selectedTab == tab,
                onClick = { onTabSelected(tab) },
                icon = {
                    if (tab == SearchTab.VISITS && visitsCount > 0) {
                        BadgedBox(
                            badge = {
                                Badge(containerColor = MaterialTheme.colorScheme.secondary) {
                                    Text("$visitsCount")
                                }
                            },
                        ) {
                            Text(text = tab.emoji, style = MaterialTheme.typography.titleMedium)
                        }
                    } else {
                        Text(text = tab.emoji, style = MaterialTheme.typography.titleMedium)
                    }
                },
                label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) },
                colors = NavigationBarItemDefaults.colors(
                    indicatorColor = accents.mint,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier.testTag("nav-tab-${tab.name}"),
            )
        }
    }
}

@Composable
private fun DeveloperInspectorFab(
    recompositionCount: Int,
    onClick: () -> Unit,
) {
    val accents = NestScoutThemeTokens.accents
    FloatingActionButton(
        onClick = onClick,
        shape = CircleShape,
        containerColor = accents.devContainer,
        contentColor = accents.onDevContainer,
        modifier = Modifier
            .semantics { contentDescription = "Apri Inspector A2UI" }
            .testTag("open-inspector-button"),
    ) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = accents.sun,
                    contentColor = accents.onSun,
                ) {
                    Text(text = if (recompositionCount > 99) "99+" else "$recompositionCount")
                }
            },
        ) {
            Text(text = devModeEmoji, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun SearchTabContent(
    uiState: SearchUiState,
    onQueryChanged: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onApplyPreset: (SearchQuickPreset) -> Unit,
    recompositionTracker: CatalogRecompositionTracker?,
    onSurfaceRecomposition: () -> Unit,
) {
    val spacing = NestScoutThemeTokens.spacing
    Column(
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.md, vertical = spacing.xs),
    ) {
        SearchHero(
            query = uiState.queryInput,
            onQueryChanged = onQueryChanged,
            onSubmitSearch = onSubmitSearch,
        )

        QuickPresetRow(onApplyPreset = onApplyPreset)

        if (uiState.isStreaming) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                Text(
                    text = "🐦 Sto cercando le case migliori per te…",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                LinearProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = NestScoutThemeTokens.accents.mint.copy(alpha = 0.4f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .testTag("search-streaming-indicator"),
                )
            }
        }

        uiState.noticeMessage?.let { notice ->
            MessageBanner(
                emoji = "💡",
                text = notice,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.testTag("search-notice-banner"),
            )
        }

        uiState.errorMessage?.let { error ->
            MessageBanner(
                emoji = "😕",
                text = error,
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.testTag("search-error-banner"),
            )
        }

        SearchSurfaceSection(
            activeSurface = uiState.activeSurface,
            recompositionTracker = recompositionTracker,
            onSurfaceRecomposition = onSurfaceRecomposition,
            onRunDefaultSearch = onSubmitSearch,
        )

        Spacer(modifier = Modifier.height(if (uiState.isDeveloperModeEnabled) 88.dp else spacing.lg))
    }
}

@Composable
private fun SearchHero(
    query: String,
    onQueryChanged: (String) -> Unit,
    onSubmitSearch: () -> Unit,
) {
    val spacing = NestScoutThemeTokens.spacing
    val accents = NestScoutThemeTokens.accents
    Column(
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(Brush.linearGradient(accents.heroGradient))
            .padding(spacing.lg),
    ) {
        Text(
            text = "Ciao! 👋",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "Che casa cerchi oggi?",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(spacing.xs))
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = spacing.md, end = 6.dp, top = 4.dp, bottom = 4.dp),
            ) {
                Text(text = "🔍", style = MaterialTheme.typography.titleMedium)
                TextField(
                    value = query,
                    onValueChange = onQueryChanged,
                    placeholder = { Text("Bilocale luminoso a Milano…") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSubmitSearch() }),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .semantics { contentDescription = "Cerca immobile o azione" }
                        .testTag("search-query-input"),
                )
                FilledIconButton(
                    onClick = onSubmitSearch,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = "Cerca" }
                        .testTag("search-submit-button"),
                ) {
                    Text(text = "➤", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun QuickPresetRow(onApplyPreset: (SearchQuickPreset) -> Unit) {
    val spacing = NestScoutThemeTokens.spacing
    Row(
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
    ) {
        SearchQuickPreset.entries.forEach { preset ->
            val (emoji, colors) = presetStyle(preset)
            Surface(
                onClick = { onApplyPreset(preset) },
                shape = CircleShape,
                color = colors.first,
                contentColor = colors.second,
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .testTag("preset-${preset.name}"),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = spacing.md, vertical = 10.dp),
                ) {
                    Text(text = emoji, style = MaterialTheme.typography.labelLarge)
                    Text(text = preset.label, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun presetStyle(preset: SearchQuickPreset): Pair<String, Pair<Color, Color>> {
    val accents = NestScoutThemeTokens.accents
    return when (preset) {
        SearchQuickPreset.SEARCH_MILAN -> "🏠" to (accents.mint to accents.onMint)
        SearchQuickPreset.COMPARE -> "⚖️" to (accents.sky to accents.onSky)
        SearchQuickPreset.FILTERS -> "🎛️" to (accents.sun to accents.onSun)
        SearchQuickPreset.VISIT -> "📅" to (accents.coral to accents.onCoral)
        SearchQuickPreset.ATTACK -> "🛡️" to
            (MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer)
    }
}

@Composable
private fun MessageBanner(
    emoji: String,
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    val spacing = NestScoutThemeTokens.spacing
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(spacing.sm),
        ) {
            Text(text = emoji, style = MaterialTheme.typography.titleMedium)
            Text(text = text, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun SearchSurfaceSection(
    activeSurface: A2uiSurfaceModel?,
    recompositionTracker: CatalogRecompositionTracker?,
    onSurfaceRecomposition: () -> Unit,
    onRunDefaultSearch: () -> Unit,
) {
    val spacing = NestScoutThemeTokens.spacing
    if (activeSurface == null) {
        FriendlyEmptyState(
            title = "Il tuo nido ti aspetta 🏡",
            message = "Descrivi la casa dei tuoi sogni o tocca un suggerimento qui sopra.",
            ctaLabel = "Inizia a esplorare",
            onCta = onRunDefaultSearch,
            ctaTag = "empty-state-start-button",
            showMascot = true,
            modifier = Modifier.testTag("search-empty-state"),
        )
    } else {
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("search-surface-container"),
        ) {
            Text(
                text = "✨ Selezionati per te",
                style = MaterialTheme.typography.titleMedium,
            )
            NestScoutA2uiSurfaceHost(
                surfaceModel = activeSurface,
                recompositionTracker = recompositionTracker,
                onRecomposition = onSurfaceRecomposition,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun FavoritesTabContent(onGoToSearch: () -> Unit) {
    TabPage(title = "I tuoi preferiti 💚") {
        FriendlyEmptyState(
            title = "Salva le case che ti piacciono",
            message = "Tocca ♡ Salva su un annuncio per tenerlo d'occhio durante la sessione di ricerca.",
            ctaLabel = "Vai alla ricerca",
            onCta = onGoToSearch,
            ctaTag = "favorites-go-to-search",
            emoji = "💚",
            modifier = Modifier.testTag("favorites-empty-state"),
        )
    }
}

@Composable
private fun VisitsTabContent(
    visits: List<BookedVisit>,
    onGoToSearch: () -> Unit,
) {
    val spacing = NestScoutThemeTokens.spacing
    TabPage(title = "Le tue visite 📅") {
        if (visits.isEmpty()) {
            FriendlyEmptyState(
                title = "Nessuna visita prenotata",
                message = "Richiedi una visita da un annuncio: la troverai qui.",
                ctaLabel = "Trova una casa",
                onCta = onGoToSearch,
                ctaTag = "visits-go-to-search",
                emoji = "🗓️",
                modifier = Modifier.testTag("visits-empty-state"),
            )
        } else {
            visits.forEach { visit ->
                ElevatedCard(
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("booked-visit-${visit.propertyId}"),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(spacing.sm),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .background(NestScoutThemeTokens.accents.mint),
                        ) {
                            Text(text = "🏡", style = MaterialTheme.typography.titleLarge)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                            Text(
                                text = "Annuncio ${visit.propertyId}",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            AccentPill(
                                text = "${visit.preferredDate} · ${timeSlotLabel(visit.timeSlot)} · ${visitModeLabel(visit.visitMode)}",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileTabContent(
    uiState: SearchUiState,
    isDark: Boolean,
    onToggleDarkTheme: () -> Unit,
    onDeveloperModeChanged: (Boolean) -> Unit,
    onOpenInspector: () -> Unit,
) {
    val spacing = NestScoutThemeTokens.spacing
    val accents = NestScoutThemeTokens.accents
    TabPage(title = null) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.extraLarge)
                .background(Brush.linearGradient(accents.heroGradient))
                .padding(spacing.lg),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface),
            ) {
                Text(text = "🙂", style = MaterialTheme.typography.headlineMedium)
            }
            Text(text = "Ospite", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "Milano · in cerca di casa",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        ProfileRow(emoji = "📅", title = "Visite prenotate") {
            Text(
                text = "${uiState.bookedVisits.size}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        ProfileSwitchRow(
            emoji = "🌙",
            title = "Tema scuro",
            subtitle = null,
            checked = isDark,
            onCheckedChange = { onToggleDarkTheme() },
            modifier = Modifier.testTag("dark-theme-toggle"),
        )

        Text(
            text = "Strumenti avanzati",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = spacing.sm, start = spacing.xxs),
        )

        ProfileSwitchRow(
            emoji = devModeEmoji,
            title = "Modalità sviluppatore",
            subtitle = "Debug, test e demo del rendering A2UI",
            checked = uiState.isDeveloperModeEnabled,
            onCheckedChange = onDeveloperModeChanged,
            modifier = Modifier.testTag("developer-mode-toggle"),
        )

        if (uiState.isDeveloperModeEnabled) {
            Button(
                onClick = onOpenInspector,
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accents.devContainer,
                    contentColor = accents.onDevContainer,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("profile-open-inspector"),
            ) {
                Text("🔧 Apri Inspector A2UI")
            }
        }
    }
}

@Composable
private fun TabPage(
    title: String?,
    content: @Composable () -> Unit,
) {
    val spacing = NestScoutThemeTokens.spacing
    Column(
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.md, vertical = spacing.xs),
    ) {
        if (title != null) {
            Text(text = title, style = MaterialTheme.typography.headlineSmall)
        }
        content()
        Spacer(modifier = Modifier.height(88.dp))
    }
}

@Composable
private fun ProfileRow(
    emoji: String,
    title: String,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit,
) {
    val spacing = NestScoutThemeTokens.spacing
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .heightIn(min = 56.dp)
                .padding(horizontal = spacing.md, vertical = spacing.xs),
        ) {
            Text(text = emoji, style = MaterialTheme.typography.titleMedium)
            Text(text = title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            trailing()
        }
    }
}

@Composable
private fun ProfileSwitchRow(
    emoji: String,
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = NestScoutThemeTokens.spacing
    Surface(
        checked = checked,
        onCheckedChange = onCheckedChange,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .heightIn(min = 56.dp)
                .padding(horizontal = spacing.md, vertical = spacing.xs),
        ) {
            Text(text = emoji, style = MaterialTheme.typography.titleMedium)
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall)
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Switch(checked = checked, onCheckedChange = null)
        }
    }
}

@Composable
private fun FriendlyEmptyState(
    title: String,
    message: String,
    ctaLabel: String,
    onCta: () -> Unit,
    ctaTag: String,
    modifier: Modifier = Modifier,
    emoji: String? = null,
    showMascot: Boolean = false,
) {
    val spacing = NestScoutThemeTokens.spacing
    ElevatedCard(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(112.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
            ) {
                if (showMascot) {
                    NestScoutMascot(size = 80.dp)
                } else if (emoji != null) {
                    Text(text = emoji, style = MaterialTheme.typography.headlineMedium)
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Button(
                onClick = onCta,
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag(ctaTag),
            ) {
                Text(ctaLabel)
            }
        }
    }
}

private fun timeSlotLabel(raw: String): String = when (raw) {
    "MORNING" -> "☀️ Mattina"
    "AFTERNOON" -> "🌤️ Pomeriggio"
    "EVENING" -> "🌙 Sera"
    else -> raw
}

private fun visitModeLabel(raw: String): String = when (raw) {
    "VIDEO_CALL" -> "📹 Video"
    "IN_PERSON" -> "🏠 Di persona"
    else -> raw
}
