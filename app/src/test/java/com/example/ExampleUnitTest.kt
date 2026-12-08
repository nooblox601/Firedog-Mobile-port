package com.example

import com.example.data.model.SearchEngine
import com.example.data.model.TrackingProtectionLevel
import com.example.engine.TrackerBlocker
import com.example.engine.UrlUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun urlUtils_upgradesHttpWhenHttpsOnlyEnabled() {
        val result = UrlUtils.resolveInputToUrl(
            rawInput = "http://example.com/path",
            searchEngine = SearchEngine.DUCKDUCKGO,
            httpsOnly = true
        )
        assertEquals("https://example.com/path", result)
    }

    @Test
    fun urlUtils_buildsSearchQueryForKeywords() {
        val result = UrlUtils.resolveInputToUrl(
            rawInput = "firefox mobile browser",
            searchEngine = SearchEngine.DUCKDUCKGO,
            httpsOnly = true
        )
        assertEquals("https://duckduckgo.com/?q=firefox+mobile+browser", result)
    }

    @Test
    fun trackerBlocker_blocksKnownAnalyticsTracker() {
        val blocked = TrackerBlocker.matchTracker(
            requestHost = "www.google-analytics.com",
            pageHost = "wikipedia.org",
            level = TrackingProtectionLevel.STANDARD
        )
        assertNotNull(blocked)
    }

    @Test
    fun trackerBlocker_allowsFirstPartyDomain() {
        val blocked = TrackerBlocker.matchTracker(
            requestHost = "en.wikipedia.org",
            pageHost = "wikipedia.org",
            level = TrackingProtectionLevel.STRICT
        )
        assertNull(blocked)
    }
}
