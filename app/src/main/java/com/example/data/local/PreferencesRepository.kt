package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.BrowserPreferences
import com.example.data.model.SearchEngine
import com.example.data.model.ThemeMode
import com.example.data.model.ToolbarPosition
import com.example.data.model.TrackingProtectionLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.firedogDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "firedog_preferences"
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val SEARCH_ENGINE = stringPreferencesKey("search_engine")
        val TOOLBAR_POSITION = stringPreferencesKey("toolbar_position")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val TRACKING_LEVEL = stringPreferencesKey("tracking_level")
        val HTTPS_ONLY = booleanPreferencesKey("https_only")
        val JAVASCRIPT_ENABLED = booleanPreferencesKey("javascript_enabled")
        val TEXT_ZOOM = intPreferencesKey("text_zoom")
        val TOTAL_TRACKERS_BLOCKED = longPreferencesKey("total_trackers_blocked")
    }

    val preferencesFlow: Flow<BrowserPreferences> = context.firedogDataStore.data.map { prefs ->
        BrowserPreferences(
            searchEngine = prefs[Keys.SEARCH_ENGINE]?.let { name ->
                SearchEngine.entries.firstOrNull { it.name == name }
            } ?: SearchEngine.DUCKDUCKGO,
            toolbarPosition = prefs[Keys.TOOLBAR_POSITION]?.let { name ->
                ToolbarPosition.entries.firstOrNull { it.name == name }
            } ?: ToolbarPosition.BOTTOM,
            themeMode = prefs[Keys.THEME_MODE]?.let { name ->
                ThemeMode.entries.firstOrNull { it.name == name }
            } ?: ThemeMode.SYSTEM,
            trackingProtectionLevel = prefs[Keys.TRACKING_LEVEL]?.let { name ->
                TrackingProtectionLevel.entries.firstOrNull { it.name == name }
            } ?: TrackingProtectionLevel.STANDARD,
            httpsOnlyMode = prefs[Keys.HTTPS_ONLY] ?: true,
            javaScriptEnabled = prefs[Keys.JAVASCRIPT_ENABLED] ?: true,
            textZoom = prefs[Keys.TEXT_ZOOM] ?: 100,
            totalTrackersBlocked = prefs[Keys.TOTAL_TRACKERS_BLOCKED] ?: 0L
        )
    }

    suspend fun setSearchEngine(engine: SearchEngine) {
        context.firedogDataStore.edit { it[Keys.SEARCH_ENGINE] = engine.name }
    }

    suspend fun setToolbarPosition(position: ToolbarPosition) {
        context.firedogDataStore.edit { it[Keys.TOOLBAR_POSITION] = position.name }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.firedogDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setTrackingProtectionLevel(level: TrackingProtectionLevel) {
        context.firedogDataStore.edit { it[Keys.TRACKING_LEVEL] = level.name }
    }

    suspend fun setHttpsOnlyMode(enabled: Boolean) {
        context.firedogDataStore.edit { it[Keys.HTTPS_ONLY] = enabled }
    }

    suspend fun setJavaScriptEnabled(enabled: Boolean) {
        context.firedogDataStore.edit { it[Keys.JAVASCRIPT_ENABLED] = enabled }
    }

    suspend fun setTextZoom(zoom: Int) {
        context.firedogDataStore.edit { it[Keys.TEXT_ZOOM] = zoom.coerceIn(75, 175) }
    }

    suspend fun incrementTrackersBlocked(count: Int = 1) {
        context.firedogDataStore.edit { prefs ->
            val current = prefs[Keys.TOTAL_TRACKERS_BLOCKED] ?: 0L
            prefs[Keys.TOTAL_TRACKERS_BLOCKED] = current + count
        }
    }
}
