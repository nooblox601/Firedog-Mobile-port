package com.example.data.model

import java.util.UUID

data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Firedog Home",
    val url: String = HOME_URL,
    val isPrivate: Boolean = false,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isSecure: Boolean = true,
    val isDesktopMode: Boolean = false,
    val blockedTrackers: List<String> = emptyList(),
    val lastAccessedAt: Long = System.currentTimeMillis()
) {
    val isHomeScreen: Boolean
        get() = url == HOME_URL || url.isBlank()

    companion object {
        const val HOME_URL = "firedog://home"
    }
}

data class DownloadItem(
    val id: String = UUID.randomUUID().toString(),
    val fileName: String,
    val url: String,
    val mimeType: String,
    val timestamp: Long = System.currentTimeMillis(),
    val downloadManagerId: Long = -1L
)
