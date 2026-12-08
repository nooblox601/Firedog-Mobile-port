package com.example.data.model

enum class SearchEngine(
    val displayName: String,
    val shortCode: String,
    val searchTemplate: String,
    val homeUrl: String
) {
    DUCKDUCKGO(
        displayName = "DuckDuckGo",
        shortCode = "DDG",
        searchTemplate = "https://duckduckgo.com/?q=%s",
        homeUrl = "https://duckduckgo.com"
    ),
    GOOGLE(
        displayName = "Google",
        shortCode = "G",
        searchTemplate = "https://www.google.com/search?q=%s",
        homeUrl = "https://www.google.com"
    ),
    BRAVE(
        displayName = "Brave Search",
        shortCode = "BRV",
        searchTemplate = "https://search.brave.com/search?q=%s",
        homeUrl = "https://search.brave.com"
    ),
    ECOSIA(
        displayName = "Ecosia",
        shortCode = "ECO",
        searchTemplate = "https://www.ecosia.org/search?q=%s",
        homeUrl = "https://www.ecosia.org"
    ),
    WIKIPEDIA(
        displayName = "Wikipedia",
        shortCode = "W",
        searchTemplate = "https://en.wikipedia.org/wiki/Special:Search?search=%s",
        homeUrl = "https://en.wikipedia.org"
    )
}

enum class ToolbarPosition {
    BOTTOM,
    TOP
}

enum class ThemeMode(val label: String) {
    SYSTEM("System Default"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class TrackingProtectionLevel(val label: String, val description: String) {
    STANDARD("Standard", "Blocks known ad & analytics trackers while keeping sites smooth"),
    STRICT("Strict", "Aggressively blocks trackers, pixels, telemetry & social embeds"),
    OFF("Off", "Allows all third-party trackers (not recommended)")
}

data class BrowserPreferences(
    val searchEngine: SearchEngine = SearchEngine.DUCKDUCKGO,
    val toolbarPosition: ToolbarPosition = ToolbarPosition.BOTTOM,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val trackingProtectionLevel: TrackingProtectionLevel = TrackingProtectionLevel.STANDARD,
    val httpsOnlyMode: Boolean = true,
    val javaScriptEnabled: Boolean = true,
    val textZoom: Int = 100,
    val totalTrackersBlocked: Long = 0L
)
