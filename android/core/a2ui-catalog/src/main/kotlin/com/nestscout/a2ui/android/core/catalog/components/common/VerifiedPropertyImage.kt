package com.nestscout.a2ui.android.core.catalog.components.common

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
import androidx.compose.ui.platform.testTag
import coil3.compose.SubcomposeAsyncImage
import com.nestscout.a2ui.android.core.catalog.theme.NestScoutThemeTokens
import com.nestscout.a2ui.android.core.security.ClientUrlValidationResult
import com.nestscout.a2ui.android.core.security.ImageUrlAllowlist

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
            SubcomposeAsyncImage(
                model = validation.normalizedUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                loading = {
                    SkeletonBlock(
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxSize(),
                    )
                },
                error = {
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
