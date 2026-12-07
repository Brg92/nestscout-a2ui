package com.nestscout.a2ui.android.core.catalog.components.common

import android.content.Context
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import coil3.ImageLoader
import coil3.compose.SubcomposeAsyncImage
import coil3.network.ktor3.KtorNetworkFetcherFactory
import com.nestscout.a2ui.android.core.catalog.theme.NestScoutThemeTokens
import com.nestscout.a2ui.android.core.security.ClientUrlValidationResult
import com.nestscout.a2ui.android.core.security.ImageUrlAllowlist
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpSend
import io.ktor.client.plugins.plugin
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.url
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import java.net.URI

@Composable
fun VerifiedPropertyImage(
    imageUrl: String,
    contentDescription: String,
    isLoading: Boolean = false,
    allowlist: ImageUrlAllowlist = remember { ImageUrlAllowlist() },
    onUnsafeUrlBlocked: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val spacing = NestScoutThemeTokens.spacing

    if (isLoading) {
        SkeletonBlock(
            shape = MaterialTheme.shapes.medium,
            modifier = modifier.testTag("property-image-skeleton"),
        )
        return
    }

    val validation = remember(imageUrl, allowlist) { allowlist.validate(imageUrl) }

    when (validation) {
        is ClientUrlValidationResult.Blocked -> {
            LaunchedEffect(imageUrl, validation.reason) {
                onUnsafeUrlBlocked?.invoke(validation.reason)
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .testTag("blocked-image-placeholder")
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f))
                    .padding(spacing.sm),
            ) {
                Text(
                    text = "Immagine non verificata bloccata",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }

        is ClientUrlValidationResult.Allowed -> {
            val context = LocalContext.current
            val imageLoader = remember(context.applicationContext, allowlist) {
                createGuardedImageLoader(context.applicationContext, allowlist)
            }
            SubcomposeAsyncImage(
                model = validation.normalizedUrl,
                imageLoader = imageLoader,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                loading = {
                    SkeletonBlock(
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxSize(),
                    )
                },
                error = { state ->
                    LaunchedEffect(imageUrl, state.result.throwable) {
                        Log.w(
                            "VerifiedPropertyImage",
                            "Failed to load image: $imageUrl",
                            state.result.throwable,
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))
                            .padding(spacing.sm),
                    ) {
                        Text(
                            text = contentDescription,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                },
                modifier = modifier
                    .testTag("verified-property-image")
                    .clip(MaterialTheme.shapes.medium),
            )
        }
    }
}

fun createGuardedImageLoader(
    context: Context,
    allowlist: ImageUrlAllowlist,
): ImageLoader = ImageLoader.Builder(context)
    .components {
        add(KtorNetworkFetcherFactory(httpClient = { createGuardedImageHttpClient(allowlist) }))
    }
    .build()

/**
 * Builds a Ktor [HttpClient] that disables automatic redirects and validates every redirect
 * hop against [allowlist] before issuing the next request.
 */
fun createGuardedImageHttpClient(
    allowlist: ImageUrlAllowlist,
    engine: HttpClientEngine = OkHttp.create(),
    maxRedirects: Int = 3,
): HttpClient {
    val client = HttpClient(engine) {
        followRedirects = false
    }
    client.plugin(HttpSend).intercept { request ->
        val initialCheck = allowlist.validate(request.url.toString())
        if (initialCheck is ClientUrlValidationResult.Blocked) {
            throw SecurityException("UNSAFE_URL_BLOCKED: ${initialCheck.reason}")
        }
        var call = execute(request)
        var redirects = 0
        while (call.response.status.value in REDIRECT_STATUS_CODES && redirects < maxRedirects) {
            val location = call.response.headers[HttpHeaders.Location] ?: break
            val resolvedUrl = URI(request.url.toString()).resolve(location).toASCIIString()
            val redirectCheck = allowlist.validate(resolvedUrl)
            if (redirectCheck is ClientUrlValidationResult.Blocked) {
                throw SecurityException("UNSAFE_REDIRECT_BLOCKED: ${redirectCheck.reason}")
            }
            redirects += 1
            val nextRequest = HttpRequestBuilder().apply {
                method = HttpMethod.Get
                url((redirectCheck as ClientUrlValidationResult.Allowed).normalizedUrl)
            }
            call = execute(nextRequest)
        }
        call
    }
    return client
}

private val REDIRECT_STATUS_CODES = setOf(301, 302, 303, 307, 308)
