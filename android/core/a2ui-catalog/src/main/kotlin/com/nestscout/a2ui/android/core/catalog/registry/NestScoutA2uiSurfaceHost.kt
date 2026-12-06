package com.nestscout.a2ui.android.core.catalog.registry

import androidx.a2ui.model.processor.A2uiSurfaceModel
import androidx.compose.material3.a2ui.A2uiSurface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import com.nestscout.a2ui.android.core.catalog.components.common.CatalogRecompositionTracker
import com.nestscout.a2ui.android.core.catalog.components.common.LocalCatalogRecompositionTracker

/**
 * Renders an [A2uiSurfaceModel] inside the active [com.nestscout.a2ui.android.core.catalog.theme.NestScoutTheme]
 * and exposes host render + per-component recomposition tracking for the A2UI Inspector.
 */
@Composable
fun NestScoutA2uiSurfaceHost(
    surfaceModel: A2uiSurfaceModel,
    modifier: Modifier = Modifier,
    recompositionTracker: CatalogRecompositionTracker? = null,
    onRecomposition: (() -> Unit)? = null,
) {
    if (onRecomposition != null) {
        SideEffect {
            onRecomposition()
        }
    }

    CompositionLocalProvider(LocalCatalogRecompositionTracker provides recompositionTracker) {
        A2uiSurface(
            surfaceModel = surfaceModel,
            modifier = modifier,
        )
    }
}
