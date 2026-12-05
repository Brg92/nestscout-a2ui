package com.nestscout.a2ui.android.app

import android.content.Context
import com.nestscout.a2ui.android.core.catalog.registry.NestScoutCatalogRegistry
import com.nestscout.a2ui.android.core.network.KtorSseDataSource
import com.nestscout.a2ui.android.core.network.KtorUiErrorTransport
import com.nestscout.a2ui.android.core.network.NetworkEndpointConfig
import com.nestscout.a2ui.android.core.network.OfflineReplayDataSource
import com.nestscout.a2ui.android.core.network.OfflineUiErrorTransport
import com.nestscout.a2ui.android.core.network.ReplayAssetLoader
import com.nestscout.a2ui.android.core.network.UiErrorReporter
import com.nestscout.a2ui.android.core.security.ImageUrlAllowlist
import com.nestscout.a2ui.android.core.security.PayloadSanitizer
import com.nestscout.a2ui.android.core.security.SafeFallbackPolicy
import com.nestscout.a2ui.android.feature.search.SearchController
import com.nestscout.a2ui.android.feature.search.SearchViewModel

class AppContainer(
    applicationContext: Context,
    endpointConfig: NetworkEndpointConfig = NetworkEndpointConfig(),
) {
    val imageUrlAllowlist: ImageUrlAllowlist = ImageUrlAllowlist()
    val payloadSanitizer: PayloadSanitizer = PayloadSanitizer(imageUrlAllowlist = imageUrlAllowlist)
    val safeFallbackPolicy: SafeFallbackPolicy = SafeFallbackPolicy(payloadSanitizer = payloadSanitizer)

    private val replayAssetLoader: ReplayAssetLoader =
        ReplayAssetLoader.fromAndroidAssets(applicationContext.assets)

    val liveStreamDataSource: KtorSseDataSource = KtorSseDataSource(
        config = endpointConfig,
        payloadSanitizer = payloadSanitizer,
    )

    val liveErrorReporter: UiErrorReporter = UiErrorReporter(
        transport = KtorUiErrorTransport(config = endpointConfig),
        fallbackPolicy = safeFallbackPolicy,
    )

    val offlineErrorReporter: UiErrorReporter = UiErrorReporter(
        transport = OfflineUiErrorTransport(),
        fallbackPolicy = safeFallbackPolicy,
    )

    val catalogRegistry: NestScoutCatalogRegistry = NestScoutCatalogRegistry(
        urlAllowlist = imageUrlAllowlist,
    )

    val searchViewModelFactory = SearchViewModel.factory { scope ->
        SearchController(
            scope = scope,
            liveDataSource = liveStreamDataSource,
            offlineDataSourceFactory = { forcedScenario ->
                OfflineReplayDataSource(
                    assetLoader = replayAssetLoader,
                    payloadSanitizer = payloadSanitizer,
                    forcedScenario = forcedScenario,
                )
            },
            liveErrorReporter = liveErrorReporter,
            offlineErrorReporter = offlineErrorReporter,
            catalogRegistry = catalogRegistry,
        )
    }
}
