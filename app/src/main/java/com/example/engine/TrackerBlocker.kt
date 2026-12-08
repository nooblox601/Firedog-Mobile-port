package com.example.engine

import com.example.data.model.TrackingProtectionLevel

object TrackerBlocker {

    private val STANDARD_TRACKER_DOMAINS = setOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "google-analytics.com",
        "googletagmanager.com",
        "googletagservices.com",
        "adservice.google.com",
        "connect.facebook.net",
        "pixel.facebook.com",
        "an.facebook.com",
        "ads.twitter.com",
        "analytics.twitter.com",
        "static.ads-twitter.com",
        "bat.bing.com",
        "clarity.ms",
        "scorecardresearch.com",
        "quantserve.com",
        "taboola.com",
        "outbrain.com",
        "criteo.com",
        "criteo.net",
        "pubmatic.com",
        "rubiconproject.com",
        "openx.net",
        "adnxs.com",
        "adsrvr.org",
        "demdex.net",
        "omtrdc.net",
        "krxd.net",
        "hotjar.com",
        "mixpanel.com",
        "segment.io",
        "segment.com",
        "amplitude.com",
        "fullstory.com",
        "mouseflow.com",
        "newrelic.com",
        "nr-data.net",
        "branch.io",
        "appsflyer.com",
        "adjust.com",
        "chartbeat.com",
        "moatads.com",
        "amazon-adsystem.com",
        "media.net",
        "zemanta.com",
        "yieldmo.com",
        "sharethrough.com",
        "casalemedia.com",
        "indexww.com",
        "3lift.com",
        "smartadserver.com",
        "adform.net",
        "bingads.microsoft.com",
        "tiktok.com"
    )

    private val STRICT_SUBDOMAIN_TOKENS = listOf(
        "ad.", "ads.", "adserver.", "analytics.", "telemetry.",
        "tracker.", "tracking.", "pixel.", "metrics.", "beacon."
    )

    /**
     * Checks whether [requestHost] should be blocked under [level].
     * Returns the matched tracker domain/label if blocked, or null if allowed.
     */
    fun matchTracker(
        requestHost: String?,
        pageHost: String?,
        level: TrackingProtectionLevel
    ): String? {
        if (level == TrackingProtectionLevel.OFF || requestHost.isNullOrBlank()) return null

        val host = requestHost.lowercase().trim()
        val currentHost = pageHost?.lowercase()?.trim()

        // Allow first-party requests from the exact same root domain
        if (currentHost != null && (host == currentHost || host.endsWith(".$currentHost"))) {
            return null
        }

        // Exact or subdomain match against known tracker domains
        for (tracker in STANDARD_TRACKER_DOMAINS) {
            if (host == tracker || host.endsWith(".$tracker")) {
                return tracker
            }
        }

        if (level == TrackingProtectionLevel.STRICT) {
            for (token in STRICT_SUBDOMAIN_TOKENS) {
                if (host.startsWith(token) || host.contains(".$token")) {
                    return host
                }
            }
        }

        return null
    }
}
