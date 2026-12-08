package com.example.engine

import android.net.Uri
import android.util.Patterns
import com.example.data.model.BrowserTab
import com.example.data.model.SearchEngine
import java.net.URLEncoder

object UrlUtils {

    private val IP_ADDRESS_REGEX = Regex(
        "^((25[0-5]|2[0-4]\\d|[01]?\\d\\d?)\\.){3}(25[0-5]|2[0-4]\\d|[01]?\\d\\d?)(:\\d+)?(/.*)?$"
    )
    private val LOCALHOST_REGEX = Regex("^localhost(:\\d+)?(/.*)?$", RegexOption.IGNORE_CASE)

    fun resolveInputToUrl(
        rawInput: String,
        searchEngine: SearchEngine,
        httpsOnly: Boolean
    ): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return BrowserTab.HOME_URL
        if (trimmed.equals(BrowserTab.HOME_URL, ignoreCase = true)) return BrowserTab.HOME_URL

        val lower = trimmed.lowercase()
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return if (httpsOnly && lower.startsWith("http://") && !isLocalUrl(lower)) {
                "https://" + trimmed.substring(7)
            } else {
                trimmed
            }
        }

        if (lower.startsWith("about:") || lower.startsWith("file://")) {
            return trimmed
        }

        // Check if input looks like a domain, IP, or localhost without scheme
        val hasSpaces = trimmed.contains(' ')
        if (!hasSpaces && (
                LOCALHOST_REGEX.matches(trimmed) ||
                IP_ADDRESS_REGEX.matches(trimmed) ||
                (trimmed.contains('.') && Patterns.WEB_URL.matcher(trimmed).matches())
            )
        ) {
            val scheme = if (LOCALHOST_REGEX.matches(trimmed) || IP_ADDRESS_REGEX.matches(trimmed)) {
                "http://"
            } else {
                "https://"
            }
            return "$scheme$trimmed"
        }

        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        return searchEngine.searchTemplate.replace("%s", encoded)
    }

    fun extractDisplayHost(url: String): String {
        if (url == BrowserTab.HOME_URL || url.isBlank()) return "Firedog Home"
        return try {
            val uri = Uri.parse(url)
            val host = uri.host?.removePrefix("www.")
            if (!host.isNullOrBlank()) host else url
        } catch (_: Exception) {
            url
        }
    }

    fun isSecureUrl(url: String): Boolean {
        return url == BrowserTab.HOME_URL ||
            url.startsWith("https://", ignoreCase = true) ||
            url.startsWith("about:", ignoreCase = true)
    }

    private fun isLocalUrl(lowerUrl: String): Boolean {
        return lowerUrl.startsWith("http://localhost") ||
            lowerUrl.startsWith("http://127.0.0.1") ||
            lowerUrl.startsWith("http://10.") ||
            lowerUrl.startsWith("http://192.168.")
    }
}
