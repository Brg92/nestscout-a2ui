package com.nestscout.a2ui.android.core.security

import com.nestscout.a2ui.contract.protocol.UiErrorCode
import java.net.URI
import java.net.URISyntaxException

sealed interface ClientUrlValidationResult {
    data class Allowed(val normalizedUrl: String) : ClientUrlValidationResult
    data class Blocked(
        val reason: String,
        val errorCode: UiErrorCode = UiErrorCode.UNSAFE_URL_BLOCKED,
    ) : ClientUrlValidationResult
}

/**
 * Defense-in-depth client-side HTTPS URL allowlist validator shared across image and external link policies.
 */
open class UrlAllowlist(
    allowedHosts: Set<String>,
    private val urlKindLabel: String,
) {
    private val normalizedAllowedHosts: Set<String> = allowedHosts
        .map { it.trim().lowercase() }
        .filter { it.isNotEmpty() }
        .toSet()

    init {
        require(normalizedAllowedHosts.isNotEmpty()) { "allowedHosts must not be empty" }
    }

    fun validate(rawUrl: String): ClientUrlValidationResult =
        validateInternal(rawUrl, normalizedAllowedHosts, urlKindLabel)

    fun isAllowed(rawUrl: String): Boolean =
        validate(rawUrl) is ClientUrlValidationResult.Allowed

    fun sanitizeOrNull(rawUrl: String): String? =
        (validate(rawUrl) as? ClientUrlValidationResult.Allowed)?.normalizedUrl

    companion object {
        private val IPV4_LITERAL_REGEX = Regex("^\\d{1,3}(\\.\\d{1,3}){3}\$")
        private val WHITESPACE_REGEX = Regex("\\s")

        internal fun validateInternal(
            rawUrl: String,
            allowedHosts: Set<String>,
            urlKindLabel: String = "URL",
        ): ClientUrlValidationResult {
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty()) {
                return ClientUrlValidationResult.Blocked("$urlKindLabel must not be blank")
            }
            if (WHITESPACE_REGEX.containsMatchIn(trimmed)) {
                return ClientUrlValidationResult.Blocked("$urlKindLabel must not contain whitespace")
            }

            val uri = try {
                URI(trimmed)
            } catch (_: URISyntaxException) {
                return ClientUrlValidationResult.Blocked("Malformed $urlKindLabel URI syntax")
            }

            val scheme = uri.scheme?.lowercase()
            if (scheme != "https") {
                return ClientUrlValidationResult.Blocked(
                    "Only https scheme is permitted for $urlKindLabel, got: ${uri.scheme ?: "none"}",
                )
            }

            if (uri.rawUserInfo != null) {
                return ClientUrlValidationResult.Blocked("Embedded userinfo credentials are not permitted")
            }

            val host = uri.host?.lowercase()
            if (host.isNullOrBlank()) {
                return ClientUrlValidationResult.Blocked("Missing or invalid host in $urlKindLabel")
            }

            if (host.startsWith("[") || IPV4_LITERAL_REGEX.matches(host)) {
                return ClientUrlValidationResult.Blocked("Raw IP address hosts are not permitted")
            }

            val rawPath = uri.rawPath ?: ""
            if (rawPath.split('/').any { it == ".." }) {
                return ClientUrlValidationResult.Blocked("Path traversal segments are not permitted")
            }

            if (host !in allowedHosts) {
                return ClientUrlValidationResult.Blocked("Host '$host' is not in client approved allowlist")
            }

            return ClientUrlValidationResult.Allowed(uri.toASCIIString())
        }
    }
}

/**
 * Defense-in-depth client-side URL allowlist validator enforced before any image request leaves the device.
 */
class ImageUrlAllowlist(
    allowedHosts: Set<String> = DEFAULT_ALLOWED_HOSTS,
    val verifiedPlaceholderUrl: String = DEFAULT_VERIFIED_PLACEHOLDER_URL,
) : UrlAllowlist(allowedHosts = allowedHosts, urlKindLabel = "Image URL") {

    init {
        val placeholderCheck = validate(verifiedPlaceholderUrl)
        require(placeholderCheck is ClientUrlValidationResult.Allowed) {
            "verifiedPlaceholderUrl must satisfy client allowlist policy: $verifiedPlaceholderUrl"
        }
    }

    fun sanitizeOrPlaceholder(rawUrl: String): String =
        when (val result = validate(rawUrl)) {
            is ClientUrlValidationResult.Allowed -> result.normalizedUrl
            is ClientUrlValidationResult.Blocked -> verifiedPlaceholderUrl
        }

    companion object {
        val DEFAULT_ALLOWED_HOSTS: Set<String> = setOf(
            "images.unsplash.com",
            "cdn.nestscout.example",
        )

        const val DEFAULT_VERIFIED_PLACEHOLDER_URL: String =
            "https://cdn.nestscout.example/placeholders/apartment-verified.jpg"
    }
}

/**
 * Separate client-side allowlist policy for external links triggered via `openUrl`.
 */
class ExternalUrlAllowlist(
    allowedHosts: Set<String> = DEFAULT_ALLOWED_HOSTS,
) : UrlAllowlist(allowedHosts = allowedHosts, urlKindLabel = "External URL") {
    companion object {
        val DEFAULT_ALLOWED_HOSTS: Set<String> = setOf(
            "nestscout.example",
            "www.nestscout.example",
        )
    }
}
