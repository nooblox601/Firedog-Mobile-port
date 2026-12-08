package com.example.ui

import android.app.Application
import android.net.Uri
import android.view.View
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.BrowserRepository
import com.example.data.local.FiredogDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.model.BookmarkEntity
import com.example.data.model.BrowserPreferences
import com.example.data.model.BrowserTab
import com.example.data.model.DownloadItem
import com.example.data.model.HistoryEntity
import com.example.data.model.SearchEngine
import com.example.data.model.ThemeMode
import com.example.data.model.ToolbarPosition
import com.example.data.model.TrackingProtectionLevel
import com.example.engine.BrowserWebViewPool
import com.example.engine.UrlUtils
import com.example.engine.WebViewCallbacks
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BrowserUiState(
    val tabs: List<BrowserTab> = listOf(BrowserTab()),
    val activeTabId: String = tabs.first().id,
    val isAddressOverlayOpen: Boolean = false,
    val addressInput: String = "",
    val suggestedBookmarks: List<BookmarkEntity> = emptyList(),
    val suggestedHistory: List<HistoryEntity> = emptyList(),
    val isFindInPageOpen: Boolean = false,
    val findQuery: String = "",
    val findActiveMatch: Int = 0,
    val findTotalMatches: Int = 0,
    val isMenuSheetOpen: Boolean = false,
    val isShieldSheetOpen: Boolean = false,
    val downloads: List<DownloadItem> = emptyList(),
    val snackbarMessage: String? = null
) {
    val activeTab: BrowserTab
        get() = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()

    val normalTabsCount: Int
        get() = tabs.count { !it.isPrivate }

    val privateTabsCount: Int
        get() = tabs.count { it.isPrivate }
}

class BrowserViewModel(application: Application) : AndroidViewModel(application), WebViewCallbacks {

    private val database = FiredogDatabase.getInstance(application)
    private val preferencesRepo = PreferencesRepository(application)
    val repository = BrowserRepository(
        bookmarkDao = database.bookmarkDao(),
        historyDao = database.historyDao(),
        preferencesRepository = preferencesRepo
    )

    private val _uiState = MutableStateFlow(BrowserUiState())
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    val preferences: StateFlow<BrowserPreferences> = repository.preferences
        .stateIn(viewModelScope, SharingStarted.Eagerly, BrowserPreferences())

    val bookmarks: StateFlow<List<BookmarkEntity>> = repository.allBookmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pinnedBookmarks: StateFlow<List<BookmarkEntity>> = repository.pinnedBookmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history: StateFlow<List<HistoryEntity>> = repository.allHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentHistory: StateFlow<List<HistoryEntity>> = repository.recentHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isCurrentPageBookmarked: StateFlow<Boolean> = combine(_uiState, bookmarks) { state, list ->
        val url = state.activeTab.url
        !state.activeTab.isHomeScreen && list.any { it.url == url }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private var webViewPool: BrowserWebViewPool? = null
    private var suggestionJob: Job? = null
    private var pendingTrackerIncrements = 0
    private var trackerFlushJob: Job? = null

    var fileChooserHandler: ((ValueCallback<Array<Uri>>, Array<String>?) -> Boolean)? = null
    var fullscreenHandler: ((View?, WebChromeClient.CustomViewCallback?) -> Unit)? = null

    init {
        viewModelScope.launch {
            preferences.collectLatest { prefs ->
                webViewPool?.updatePreferences(prefs)
            }
        }
    }

    fun attachWebViewPool(pool: BrowserWebViewPool) {
        webViewPool = pool
        pool.updatePreferences(preferences.value)
    }

    fun detachWebViewPool() {
        webViewPool = null
        fileChooserHandler = null
        fullscreenHandler = null
    }

    fun getWebViewPool(): BrowserWebViewPool? = webViewPool

    fun openUrl(rawInput: String, inNewTab: Boolean = false, isPrivate: Boolean = _uiState.value.activeTab.isPrivate) {
        val prefs = preferences.value
        val resolvedUrl = UrlUtils.resolveInputToUrl(rawInput, prefs.searchEngine, prefs.httpsOnlyMode)
        if (inNewTab) {
            val newTab = BrowserTab(
                title = if (resolvedUrl == BrowserTab.HOME_URL) "Firedog Home" else UrlUtils.extractDisplayHost(resolvedUrl),
                url = resolvedUrl,
                isPrivate = isPrivate,
                isSecure = UrlUtils.isSecureUrl(resolvedUrl)
            )
            _uiState.update { state ->
                state.copy(
                    tabs = state.tabs + newTab,
                    activeTabId = newTab.id,
                    isAddressOverlayOpen = false,
                    addressInput = ""
                )
            }
            if (!newTab.isHomeScreen) {
                webViewPool?.loadUrl(newTab, resolvedUrl)
            }
        } else {
            val currentTab = _uiState.value.activeTab
            val updated = currentTab.copy(
                url = resolvedUrl,
                title = if (resolvedUrl == BrowserTab.HOME_URL) "Firedog Home" else UrlUtils.extractDisplayHost(resolvedUrl),
                isSecure = UrlUtils.isSecureUrl(resolvedUrl),
                blockedTrackers = emptyList(),
                isLoading = resolvedUrl != BrowserTab.HOME_URL,
                progress = if (resolvedUrl == BrowserTab.HOME_URL) 0 else 10,
                lastAccessedAt = System.currentTimeMillis()
            )
            updateTab(updated)
            _uiState.update { it.copy(isAddressOverlayOpen = false, addressInput = "") }
            if (!updated.isHomeScreen) {
                webViewPool?.loadUrl(updated, resolvedUrl)
            }
        }
    }

    fun createNewTab(isPrivate: Boolean = false, initialUrl: String = BrowserTab.HOME_URL) {
        val resolved = if (initialUrl == BrowserTab.HOME_URL) {
            BrowserTab.HOME_URL
        } else {
            UrlUtils.resolveInputToUrl(initialUrl, preferences.value.searchEngine, preferences.value.httpsOnlyMode)
        }
        val newTab = BrowserTab(
            title = if (isPrivate && resolved == BrowserTab.HOME_URL) "Private Tab"
            else if (resolved == BrowserTab.HOME_URL) "Firedog Home"
            else UrlUtils.extractDisplayHost(resolved),
            url = resolved,
            isPrivate = isPrivate,
            isSecure = UrlUtils.isSecureUrl(resolved)
        )
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs + newTab,
                activeTabId = newTab.id,
                isMenuSheetOpen = false,
                isFindInPageOpen = false
            )
        }
        if (!newTab.isHomeScreen) {
            webViewPool?.loadUrl(newTab, resolved)
        }
    }

    fun selectTab(tabId: String) {
        _uiState.update { state ->
            val updatedTabs = state.tabs.map {
                if (it.id == tabId) it.copy(lastAccessedAt = System.currentTimeMillis()) else it
            }
            state.copy(
                tabs = updatedTabs,
                activeTabId = tabId,
                isFindInPageOpen = false,
                isMenuSheetOpen = false
            )
        }
    }

    fun closeTab(tabId: String) {
        webViewPool?.closeTab(tabId)
        _uiState.update { state ->
            val remaining = state.tabs.filterNot { it.id == tabId }
            if (remaining.isEmpty()) {
                val fresh = BrowserTab()
                state.copy(
                    tabs = listOf(fresh),
                    activeTabId = fresh.id,
                    isFindInPageOpen = false
                )
            } else {
                val newActive = if (state.activeTabId == tabId) {
                    remaining.maxByOrNull { it.lastAccessedAt }?.id ?: remaining.last().id
                } else {
                    state.activeTabId
                }
                state.copy(
                    tabs = remaining,
                    activeTabId = newActive,
                    isFindInPageOpen = false
                )
            }
        }
    }

    fun closeAllTabs(privateOnly: Boolean) {
        val toClose = _uiState.value.tabs.filter { !privateOnly || it.isPrivate }
        toClose.forEach { webViewPool?.closeTab(it.id) }
        _uiState.update { state ->
            val remaining = if (privateOnly) {
                state.tabs.filterNot { it.isPrivate }
            } else {
                emptyList()
            }
            if (remaining.isEmpty()) {
                val fresh = BrowserTab()
                state.copy(
                    tabs = listOf(fresh),
                    activeTabId = fresh.id,
                    isFindInPageOpen = false
                )
            } else {
                val activeExists = remaining.any { it.id == state.activeTabId }
                state.copy(
                    tabs = remaining,
                    activeTabId = if (activeExists) state.activeTabId else remaining.last().id,
                    isFindInPageOpen = false
                )
            }
        }
        if (privateOnly) {
            showSnackbar("Private tabs & session cleared")
        }
    }

    fun togglePrivateModeFromHome() {
        val current = _uiState.value.activeTab
        if (current.isPrivate) {
            val normal = _uiState.value.tabs.lastOrNull { !it.isPrivate }
            if (normal != null) {
                selectTab(normal.id)
            } else {
                createNewTab(isPrivate = false)
            }
        } else {
            val existingPrivate = _uiState.value.tabs.lastOrNull { it.isPrivate }
            if (existingPrivate != null) {
                selectTab(existingPrivate.id)
            } else {
                createNewTab(isPrivate = true)
            }
        }
    }

    fun goBack(): Boolean {
        val state = _uiState.value
        if (state.isAddressOverlayOpen) {
            closeAddressOverlay()
            return true
        }
        if (state.isFindInPageOpen) {
            closeFindInPage()
            return true
        }
        val active = state.activeTab
        if (active.isHomeScreen) return false
        val wentBack = webViewPool?.goBack(active.id) ?: false
        if (!wentBack) {
            navigateHome(active.id)
        }
        return true
    }

    fun goForward() {
        val active = _uiState.value.activeTab
        if (!active.isHomeScreen) {
            webViewPool?.goForward(active.id)
        }
    }

    fun reloadOrStop() {
        val active = _uiState.value.activeTab
        if (active.isHomeScreen) return
        if (active.isLoading) {
            webViewPool?.stopLoading(active.id)
            updateTab(active.copy(isLoading = false, progress = 0))
        } else {
            webViewPool?.reload(active.id)
        }
    }

    fun navigateHome(tabId: String = _uiState.value.activeTabId) {
        val tab = _uiState.value.tabs.firstOrNull { it.id == tabId } ?: return
        webViewPool?.stopLoading(tabId)
        updateTab(
            tab.copy(
                title = if (tab.isPrivate) "Private Tab" else "Firedog Home",
                url = BrowserTab.HOME_URL,
                isLoading = false,
                progress = 0,
                canGoBack = false,
                canGoForward = false,
                isSecure = true,
                blockedTrackers = emptyList()
            )
        )
    }

    fun toggleDesktopMode() {
        val active = _uiState.value.activeTab
        val next = !active.isDesktopMode
        updateTab(active.copy(isDesktopMode = next))
        webViewPool?.setDesktopMode(active.id, next)
        _uiState.update { it.copy(isMenuSheetOpen = false) }
        showSnackbar(if (next) "Desktop site enabled" else "Mobile site enabled")
    }

    fun openAddressOverlay() {
        val active = _uiState.value.activeTab
        val initialText = if (active.isHomeScreen) "" else active.url
        _uiState.update {
            it.copy(
                isAddressOverlayOpen = true,
                addressInput = initialText,
                isMenuSheetOpen = false,
                isShieldSheetOpen = false
            )
        }
        updateAddressInput(initialText)
    }

    fun closeAddressOverlay() {
        _uiState.update {
            it.copy(
                isAddressOverlayOpen = false,
                addressInput = "",
                suggestedBookmarks = emptyList(),
                suggestedHistory = emptyList()
            )
        }
    }

    fun updateAddressInput(input: String) {
        _uiState.update { it.copy(addressInput = input) }
        suggestionJob?.cancel()
        suggestionJob = viewModelScope.launch {
            delay(80)
            val (bms, hist) = repository.searchSuggestions(input.trim())
            _uiState.update {
                it.copy(suggestedBookmarks = bms, suggestedHistory = hist)
            }
        }
    }

    fun setMenuSheetOpen(open: Boolean) {
        _uiState.update { it.copy(isMenuSheetOpen = open) }
    }

    fun setShieldSheetOpen(open: Boolean) {
        _uiState.update { it.copy(isShieldSheetOpen = open) }
    }

    fun openFindInPage() {
        _uiState.update {
            it.copy(
                isFindInPageOpen = true,
                isMenuSheetOpen = false,
                findQuery = "",
                findActiveMatch = 0,
                findTotalMatches = 0
            )
        }
    }

    fun closeFindInPage() {
        webViewPool?.clearFindMatches(_uiState.value.activeTabId)
        _uiState.update {
            it.copy(
                isFindInPageOpen = false,
                findQuery = "",
                findActiveMatch = 0,
                findTotalMatches = 0
            )
        }
    }

    fun updateFindQuery(query: String) {
        _uiState.update { it.copy(findQuery = query) }
        webViewPool?.findAllAsync(_uiState.value.activeTabId, query)
    }

    fun findNext(forward: Boolean) {
        webViewPool?.findNext(_uiState.value.activeTabId, forward)
    }

    fun toggleCurrentBookmark() {
        val active = _uiState.value.activeTab
        if (active.isHomeScreen) return
        viewModelScope.launch {
            val added = repository.toggleBookmark(active.title, active.url)
            showSnackbar(if (added) "Bookmarked \"${active.title.take(28)}\"" else "Bookmark removed")
        }
    }

    fun addBookmark(title: String, url: String, isPinned: Boolean = false) {
        viewModelScope.launch {
            val resolved = UrlUtils.resolveInputToUrl(url, preferences.value.searchEngine, preferences.value.httpsOnlyMode)
            repository.addOrUpdateBookmark(title, resolved, isPinned)
            showSnackbar("Bookmark saved")
        }
    }

    fun updateBookmark(id: Long, title: String, url: String) {
        viewModelScope.launch {
            repository.updateBookmarkById(id, title, url)
            showSnackbar("Bookmark updated")
        }
    }

    fun toggleBookmarkPinned(id: Long, pinned: Boolean) {
        viewModelScope.launch {
            repository.setBookmarkPinned(id, pinned)
        }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch {
            repository.deleteBookmark(id)
            showSnackbar("Bookmark removed")
        }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch {
            repository.deleteHistoryItem(id)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            showSnackbar("Browsing history cleared")
        }
    }

    fun clearAllBrowserData() {
        viewModelScope.launch {
            repository.clearHistory()
            webViewPool?.clearAllBrowserData()
            showSnackbar("History, cache & cookies cleared")
        }
    }

    fun setSearchEngine(engine: SearchEngine) {
        viewModelScope.launch { repository.setSearchEngine(engine) }
    }

    fun setToolbarPosition(position: ToolbarPosition) {
        viewModelScope.launch { repository.setToolbarPosition(position) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setTrackingProtectionLevel(level: TrackingProtectionLevel) {
        viewModelScope.launch { repository.setTrackingProtectionLevel(level) }
    }

    fun setHttpsOnlyMode(enabled: Boolean) {
        viewModelScope.launch { repository.setHttpsOnlyMode(enabled) }
    }

    fun setJavaScriptEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setJavaScriptEnabled(enabled) }
    }

    fun setTextZoom(zoom: Int) {
        viewModelScope.launch { repository.setTextZoom(zoom) }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun showSnackbar(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    private fun updateTab(updated: BrowserTab) {
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { if (it.id == updated.id) updated else it }
            )
        }
    }

    // --- WebViewCallbacks ---

    override fun onPageStarted(tabId: String, url: String) {
        viewModelScope.launch {
            val tab = _uiState.value.tabs.firstOrNull { it.id == tabId } ?: return@launch
            updateTab(
                tab.copy(
                    url = url,
                    isLoading = true,
                    progress = 12,
                    isSecure = UrlUtils.isSecureUrl(url),
                    blockedTrackers = emptyList()
                )
            )
        }
    }

    override fun onPageFinished(
        tabId: String,
        url: String,
        title: String,
        canGoBack: Boolean,
        canGoForward: Boolean
    ) {
        viewModelScope.launch {
            val tab = _uiState.value.tabs.firstOrNull { it.id == tabId } ?: return@launch
            updateTab(
                tab.copy(
                    url = url,
                    title = title,
                    isLoading = false,
                    progress = 100,
                    canGoBack = canGoBack,
                    canGoForward = canGoForward,
                    isSecure = UrlUtils.isSecureUrl(url)
                )
            )
            if (!tab.isPrivate) {
                repository.recordVisit(title, url)
            }
        }
    }

    override fun onProgressChanged(tabId: String, progress: Int) {
        viewModelScope.launch {
            val tab = _uiState.value.tabs.firstOrNull { it.id == tabId } ?: return@launch
            updateTab(tab.copy(progress = progress, isLoading = progress in 1..99))
        }
    }

    override fun onTitleReceived(tabId: String, title: String) {
        viewModelScope.launch {
            val tab = _uiState.value.tabs.firstOrNull { it.id == tabId } ?: return@launch
            if (!tab.isHomeScreen) {
                updateTab(tab.copy(title = title))
            }
        }
    }

    override fun onTrackerBlocked(tabId: String, trackerDomain: String) {
        viewModelScope.launch {
            val tab = _uiState.value.tabs.firstOrNull { it.id == tabId } ?: return@launch
            val updatedList = (tab.blockedTrackers + trackerDomain).distinct()
            updateTab(tab.copy(blockedTrackers = updatedList))

            pendingTrackerIncrements += 1
            if (trackerFlushJob?.isActive != true) {
                trackerFlushJob = viewModelScope.launch {
                    delay(500)
                    val delta = pendingTrackerIncrements
                    pendingTrackerIncrements = 0
                    if (delta > 0) {
                        repository.incrementTrackersBlocked(delta)
                    }
                }
            }
        }
    }

    override fun onFindResultReceived(tabId: String, activeMatchOrdinal: Int, numberOfMatches: Int) {
        if (_uiState.value.activeTabId == tabId) {
            _uiState.update {
                it.copy(
                    findActiveMatch = if (numberOfMatches > 0) activeMatchOrdinal + 1 else 0,
                    findTotalMatches = numberOfMatches
                )
            }
        }
    }

    override fun onDownloadStarted(fileName: String, url: String, mimeType: String, downloadId: Long) {
        viewModelScope.launch {
            val item = DownloadItem(
                fileName = fileName,
                url = url,
                mimeType = mimeType,
                downloadManagerId = downloadId
            )
            _uiState.update { it.copy(downloads = listOf(item) + it.downloads) }
            showSnackbar("Downloading $fileName")
        }
    }

    override fun onOpenFileChooser(
        filePathCallback: ValueCallback<Array<Uri>>,
        acceptTypes: Array<String>?
    ): Boolean {
        return fileChooserHandler?.invoke(filePathCallback, acceptTypes) ?: false
    }

    override fun onShowCustomView(view: View, callback: WebChromeClient.CustomViewCallback) {
        fullscreenHandler?.invoke(view, callback)
    }

    override fun onHideCustomView() {
        fullscreenHandler?.invoke(null, null)
    }

    override fun onOpenNewTabRequested(url: String, isPrivate: Boolean) {
        viewModelScope.launch {
            openUrl(url, inNewTab = true, isPrivate = isPrivate)
        }
    }
}
