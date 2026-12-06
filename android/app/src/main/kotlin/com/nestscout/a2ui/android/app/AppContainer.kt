package com.nestscout.a2ui.android.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.nestscout.a2ui.android.core.catalog.registry.NestScoutCatalogRegistry
import com.nestscout.a2ui.android.core.network.KtorSseDataSource
import com.nestscout.a2ui.android.core.network.KtorUiErrorTransport
import com.nestscout.a2ui.android.core.network.NetworkEndpointConfig
import com.nestscout.a2ui.android.core.network.OfflineReplayDataSource
import com.nestscout.a2ui.android.core.network.OfflineUiErrorTransport
import com.nestscout.a2ui.android.core.network.ReplayAssetLoader
import com.nestscout.a2ui.android.core.network.UiErrorReporter
import com.nestscout.a2ui.android.core.security.ExternalUrlAllowlist
import com.nestscout.a2ui.android.core.security.ImageUrlAllowlist
import com.nestscout.a2ui.android.core.security.PayloadSanitizer
import com.nestscout.a2ui.android.core.security.SafeFallbackPolicy
import com.nestscout.a2ui.android.feature.search.SearchController
import com.nestscout.a2ui.android.feature.search.SearchViewModel
import java.util.UUID

class AppContainer(
    applicationContext: Context,
    endpointConfig: NetworkEndpointConfig = NetworkEndpointConfig(
        baseUrl = BuildConfig.NESTSCOUT_LIVE_BASE_URL,
    ),
) {
    val imageUrlAllowlist: ImageUrlAllowlist = ImageUrlAllowlist()
    val externalUrlAllowlist: ExternalUrlAllowlist = ExternalUrlAllowlist()
    val payloadSanitizer: PayloadSanitizer = PayloadSanitizer(
        imageUrlAllowlist = imageUrlAllowlist,
        externalUrlAllowlist = externalUrlAllowlist,
    )
    val safeFallbackPolicy: SafeFallbackPolicy = SafeFallbackPolicy(payloadSanitizer = payloadSanitizer)

    private val installationSessionId: String = resolveInstallationSessionId(applicationContext)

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
        externalUrlAllowlist = externalUrlAllowlist,
        onAllowedExternalUrlRequested = { safeUrl ->
            runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                applicationContext.startActivity(intent)
            }
        },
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
            sessionId = installationSessionId,
            payloadSanitizer = payloadSanitizer,
            offlineDataSourceWithDelayFactory = { forcedScenario, delayMs ->
                OfflineReplayDataSource(
                    assetLoader = replayAssetLoader,
                    payloadSanitizer = payloadSanitizer,
                    interFrameDelayMillis = delayMs,
                    forcedScenario = forcedScenario,
                )
            },
            liveDataSourceFactory = { baseUrl ->
                KtorSseDataSource(
                    config = endpointConfig.copy(baseUrl = baseUrl),
                    payloadSanitizer = payloadSanitizer,
                )
            },
            liveErrorReporterFactory = { baseUrl ->
                UiErrorReporter(
                    transport = KtorUiErrorTransport(
                        config = endpointConfig.copy(baseUrl = baseUrl),
                    ),
                    fallbackPolicy = safeFallbackPolicy,
                )
            },
            initialLiveBaseUrl = endpointConfig.normalizedBaseUrl,
        )
    }

    private fun resolveInstallationSessionId(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getString(KEY_SESSION_ID, null)
        if (!existing.isNullOrBlank()) return existing
        val generated = "session-${UUID.randomUUID().toString().take(12)}"
        prefs.edit().putString(KEY_SESSION_ID, generated).apply()
        return generated
    }

    private companion object {
        const val PREFS_NAME = "nestscout_a2ui_prefs"
        const val KEY_SESSION_ID = "installation_session_id"
    }
}
