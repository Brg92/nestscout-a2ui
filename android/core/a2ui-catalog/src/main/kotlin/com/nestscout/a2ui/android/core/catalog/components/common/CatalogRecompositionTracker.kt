package com.nestscout.a2ui.android.core.catalog.components.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Tracks per-component recomposition counts for the A2UI Inspector without
 * causing parent recompositions when counters increment.
 */
class CatalogRecompositionTracker {
    private val counts = ConcurrentHashMap<String, AtomicInteger>()

    fun record(componentKey: String) {
        counts.computeIfAbsent(componentKey) { AtomicInteger(0) }.incrementAndGet()
    }

    fun snapshot(): Map<String, Int> = counts.entries
        .associate { (key, value) -> key to value.get() }
        .toSortedMap()

    fun reset() {
        counts.clear()
    }
}

val LocalCatalogRecompositionTracker = staticCompositionLocalOf<CatalogRecompositionTracker?> { null }

@Composable
fun TrackCatalogRecomposition(componentKey: String) {
    val tracker = LocalCatalogRecompositionTracker.current ?: return
    SideEffect {
        tracker.record(componentKey)
    }
}
