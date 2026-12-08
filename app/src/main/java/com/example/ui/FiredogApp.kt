package com.example.ui

import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.data.model.BrowserTab
import com.example.data.model.ThemeMode
import com.example.data.model.ToolbarPosition
import com.example.engine.BrowserWebViewPool
import com.example.ui.components.AddressSearchOverlay
import com.example.ui.components.BrowserMenuSheet
import com.example.ui.components.FindInPageBar
import com.example.ui.components.OmniboxToolbar
import com.example.ui.components.SiteShieldSheet
import com.example.ui.screens.BookmarksScreen
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.FiredogHomeScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TabTrayScreen
import com.example.ui.theme.FiredogTheme

object FiredogRoutes {
    const val ROUTE_BROWSER = "browser"
    const val ROUTE_TABS = "tabs"
    const val ROUTE_BOOKMARKS = "bookmarks"
    const val ROUTE_HISTORY = "history"
    const val ROUTE_DOWNLOADS = "downloads"
    const val ROUTE_SETTINGS = "settings"
}

@Composable
fun FiredogApp(
    viewModel: BrowserViewModel,
    webViewPool: BrowserWebViewPool
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val pinnedBookmarks by viewModel.pinnedBookmarks.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val recentHistory by viewModel.recentHistory.collectAsStateWithLifecycle()
    val isBookmarked by viewModel.isCurrentPageBookmarked.collectAsStateWithLifecycle()

    val systemDark = isSystemInDarkTheme()
    val useDarkTheme = when (preferences.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val activeTab = uiState.activeTab
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    var fullscreenView by remember { mutableStateOf<View?>(null) }
    var fullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    DisposableEffect(viewModel) {
        viewModel.fullscreenHandler = { view, callback ->
            fullscreenView = view
            fullscreenCallback = callback
        }
        onDispose {
            viewModel.fullscreenHandler = null
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    FiredogTheme(
        darkTheme = useDarkTheme,
        isPrivateMode = activeTab.isPrivate
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = FiredogRoutes.ROUTE_BROWSER
            ) {
                composable(FiredogRoutes.ROUTE_BROWSER) {
                    BackHandler(
                        enabled = uiState.isAddressOverlayOpen ||
                            uiState.isFindInPageOpen ||
                            !activeTab.isHomeScreen
                    ) {
                        viewModel.goBack()
                    }

                    BrowserMainView(
                        uiState = uiState,
                        toolbarPosition = preferences.toolbarPosition,
                        searchEngine = preferences.searchEngine,
                        totalTrackersBlocked = preferences.totalTrackersBlocked,
                        pinnedBookmarks = pinnedBookmarks,
                        recentHistory = recentHistory,
                        webViewPool = webViewPool,
                        snackbarHostState = snackbarHostState,
                        onOpenSearch = { viewModel.openAddressOverlay() },
                        onOpenShield = { viewModel.setShieldSheetOpen(true) },
                        onHomeClick = { viewModel.navigateHome() },
                        onReloadOrStop = { viewModel.reloadOrStop() },
                        onOpenTabs = { navController.navigate(FiredogRoutes.ROUTE_TABS) },
                        onQuickNewTab = { viewModel.createNewTab(isPrivate = activeTab.isPrivate) },
                        onOpenMenu = { viewModel.setMenuSheetOpen(true) },
                        onTogglePrivateMode = { viewModel.togglePrivateModeFromHome() },
                        onOpenUrl = { url -> viewModel.openUrl(url) },
                        onOpenBookmarks = { navController.navigate(FiredogRoutes.ROUTE_BOOKMARKS) },
                        onOpenHistory = { navController.navigate(FiredogRoutes.ROUTE_HISTORY) },
                        onFindQueryChange = { viewModel.updateFindQuery(it) },
                        onFindPrev = { viewModel.findNext(false) },
                        onFindNext = { viewModel.findNext(true) },
                        onFindClose = { viewModel.closeFindInPage() }
                    )
                }

                composable(FiredogRoutes.ROUTE_TABS) {
                    TabTrayScreen(
                        tabs = uiState.tabs,
                        activeTabId = uiState.activeTabId,
                        initialShowPrivate = activeTab.isPrivate,
                        onSelectTab = { tabId ->
                            viewModel.selectTab(tabId)
                            navController.popBackStack()
                        },
                        onCloseTab = { tabId -> viewModel.closeTab(tabId) },
                        onNewTab = { isPrivate ->
                            viewModel.createNewTab(isPrivate = isPrivate)
                            navController.popBackStack()
                        },
                        onCloseAllTabs = { privateOnly ->
                            viewModel.closeAllTabs(privateOnly)
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(FiredogRoutes.ROUTE_BOOKMARKS) {
                    BookmarksScreen(
                        bookmarks = bookmarks,
                        onOpenUrl = { url ->
                            viewModel.openUrl(url)
                            navController.popBackStack()
                        },
                        onAddBookmark = { title, url, pinned ->
                            viewModel.addBookmark(title, url, pinned)
                        },
                        onTogglePinned = { id, pinned ->
                            viewModel.toggleBookmarkPinned(id, pinned)
                        },
                        onDeleteBookmark = { id -> viewModel.deleteBookmark(id) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(FiredogRoutes.ROUTE_HISTORY) {
                    HistoryScreen(
                        history = history,
                        onOpenUrl = { url ->
                            viewModel.openUrl(url)
                            navController.popBackStack()
                        },
                        onDeleteItem = { id -> viewModel.deleteHistoryItem(id) },
                        onClearHistory = { viewModel.clearHistory() },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(FiredogRoutes.ROUTE_DOWNLOADS) {
                    DownloadsScreen(
                        downloads = uiState.downloads,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(FiredogRoutes.ROUTE_SETTINGS) {
                    SettingsScreen(
                        preferences = preferences,
                        onSearchEngineChange = { viewModel.setSearchEngine(it) },
                        onToolbarPositionChange = { viewModel.setToolbarPosition(it) },
                        onThemeModeChange = { viewModel.setThemeMode(it) },
                        onTrackingLevelChange = { viewModel.setTrackingProtectionLevel(it) },
                        onHttpsOnlyChange = { viewModel.setHttpsOnlyMode(it) },
                        onJavaScriptChange = { viewModel.setJavaScriptEnabled(it) },
                        onTextZoomChange = { viewModel.setTextZoom(it) },
                        onClearAllData = { viewModel.clearAllBrowserData() },
                        onBack = { navController.popBackStack() }
                    )
                }
            }

            // Address & Search Overlay
            AnimatedVisibility(
                visible = uiState.isAddressOverlayOpen,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                AddressSearchOverlay(
                    query = uiState.addressInput,
                    activeSearchEngine = preferences.searchEngine,
                    suggestedBookmarks = uiState.suggestedBookmarks,
                    suggestedHistory = uiState.suggestedHistory,
                    onQueryChange = { viewModel.updateAddressInput(it) },
                    onSearchEngineSelected = { viewModel.setSearchEngine(it) },
                    onSubmitUrl = { input -> viewModel.openUrl(input) },
                    onDismiss = { viewModel.closeAddressOverlay() }
                )
            }

            // Browser Menu Modal Sheet
            if (uiState.isMenuSheetOpen) {
                BrowserMenuSheet(
                    activeTab = activeTab,
                    isBookmarked = isBookmarked,
                    onBack = { viewModel.goBack() },
                    onForward = { viewModel.goForward() },
                    onReload = { viewModel.reloadOrStop() },
                    onToggleBookmark = { viewModel.toggleCurrentBookmark() },
                    onShare = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, activeTab.title)
                            putExtra(Intent.EXTRA_TEXT, activeTab.url)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share via"))
                    },
                    onNewTab = { viewModel.createNewTab(isPrivate = false) },
                    onNewPrivateTab = { viewModel.createNewTab(isPrivate = true) },
                    onOpenBookmarks = {
                        viewModel.setMenuSheetOpen(false)
                        navController.navigate(FiredogRoutes.ROUTE_BOOKMARKS)
                    },
                    onOpenHistory = {
                        viewModel.setMenuSheetOpen(false)
                        navController.navigate(FiredogRoutes.ROUTE_HISTORY)
                    },
                    onOpenDownloads = {
                        viewModel.setMenuSheetOpen(false)
                        navController.navigate(FiredogRoutes.ROUTE_DOWNLOADS)
                    },
                    onFindInPage = { viewModel.openFindInPage() },
                    onToggleDesktopMode = { viewModel.toggleDesktopMode() },
                    onOpenSettings = {
                        viewModel.setMenuSheetOpen(false)
                        navController.navigate(FiredogRoutes.ROUTE_SETTINGS)
                    },
                    onDismiss = { viewModel.setMenuSheetOpen(false) }
                )
            }

            // Site Security & Tracking Protection Sheet
            if (uiState.isShieldSheetOpen && !activeTab.isHomeScreen) {
                SiteShieldSheet(
                    tab = activeTab,
                    trackingLevel = preferences.trackingProtectionLevel,
                    onTrackingLevelChange = { viewModel.setTrackingProtectionLevel(it) },
                    onToggleDesktopMode = { viewModel.toggleDesktopMode() },
                    onDismiss = { viewModel.setShieldSheetOpen(false) }
                )
            }

            // Fullscreen Video Overlay
            val activeFullscreen = fullscreenView
            if (activeFullscreen != null) {
                BackHandler {
                    fullscreenCallback?.onCustomViewHidden()
                    fullscreenView = null
                    fullscreenCallback = null
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                ) {
                    AndroidView(
                        factory = { ctx ->
                            FrameLayout(ctx).apply {
                                (activeFullscreen.parent as? ViewGroup)?.removeView(activeFullscreen)
                                addView(
                                    activeFullscreen,
                                    ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                )
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
private fun BrowserMainView(
    uiState: BrowserUiState,
    toolbarPosition: ToolbarPosition,
    searchEngine: com.example.data.model.SearchEngine,
    totalTrackersBlocked: Long,
    pinnedBookmarks: List<com.example.data.model.BookmarkEntity>,
    recentHistory: List<com.example.data.model.HistoryEntity>,
    webViewPool: BrowserWebViewPool,
    snackbarHostState: SnackbarHostState,
    onOpenSearch: () -> Unit,
    onOpenShield: () -> Unit,
    onHomeClick: () -> Unit,
    onReloadOrStop: () -> Unit,
    onOpenTabs: () -> Unit,
    onQuickNewTab: () -> Unit,
    onOpenMenu: () -> Unit,
    onTogglePrivateMode: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onFindQueryChange: (String) -> Unit,
    onFindPrev: () -> Unit,
    onFindNext: () -> Unit,
    onFindClose: () -> Unit
) {
    val activeTab = uiState.activeTab
    val currentModeTabsCount = if (activeTab.isPrivate) uiState.privateTabsCount else uiState.normalTabsCount

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            if (toolbarPosition == ToolbarPosition.TOP) {
                OmniboxToolbar(
                    activeTab = activeTab,
                    tabsCount = currentModeTabsCount,
                    toolbarPosition = ToolbarPosition.TOP,
                    onAddressClick = onOpenSearch,
                    onShieldClick = onOpenShield,
                    onHomeClick = onHomeClick,
                    onReloadOrStopClick = onReloadOrStop,
                    onTabsClick = onOpenTabs,
                    onTabsLongClick = onQuickNewTab,
                    onMenuClick = onOpenMenu
                )
            }
        },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                AnimatedVisibility(visible = uiState.isFindInPageOpen) {
                    FindInPageBar(
                        query = uiState.findQuery,
                        activeMatch = uiState.findActiveMatch,
                        totalMatches = uiState.findTotalMatches,
                        onQueryChange = onFindQueryChange,
                        onPrevious = onFindPrev,
                        onNext = onFindNext,
                        onClose = onFindClose
                    )
                }
                if (toolbarPosition == ToolbarPosition.BOTTOM) {
                    OmniboxToolbar(
                        activeTab = activeTab,
                        tabsCount = currentModeTabsCount,
                        toolbarPosition = ToolbarPosition.BOTTOM,
                        onAddressClick = onOpenSearch,
                        onShieldClick = onOpenShield,
                        onHomeClick = onHomeClick,
                        onReloadOrStopClick = onReloadOrStop,
                        onTabsClick = onOpenTabs,
                        onTabsLongClick = onQuickNewTab,
                        onMenuClick = onOpenMenu
                    )
                }
            }
        }
    ) { innerPadding ->
        val topInsetModifier = if (toolbarPosition == ToolbarPosition.BOTTOM) {
            Modifier.windowInsetsPadding(WindowInsets.statusBars)
        } else {
            Modifier
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .then(topInsetModifier)
        ) {
            if (activeTab.isHomeScreen) {
                FiredogHomeScreen(
                    isPrivateMode = activeTab.isPrivate,
                    searchEngine = searchEngine,
                    totalTrackersBlocked = totalTrackersBlocked,
                    pinnedBookmarks = pinnedBookmarks,
                    recentHistory = recentHistory,
                    onTogglePrivateMode = onTogglePrivateMode,
                    onOpenSearch = onOpenSearch,
                    onOpenUrl = onOpenUrl,
                    onOpenBookmarks = onOpenBookmarks,
                    onOpenHistory = onOpenHistory
                )
            } else {
                ActiveWebViewHost(
                    tab = activeTab,
                    webViewPool = webViewPool,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun ActiveWebViewHost(
    tab: BrowserTab,
    webViewPool: BrowserWebViewPool,
    modifier: Modifier = Modifier
) {
    val containerHolder = remember { mutableStateOf<FrameLayout?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            containerHolder.value?.removeAllViews()
        }
    }

    AndroidView(
        factory = { ctx ->
            FrameLayout(ctx).also { container ->
                containerHolder.value = container
            }
        },
        update = { container ->
            val webView = webViewPool.getOrCreateWebView(tab)
            if (container.childCount != 1 || container.getChildAt(0) !== webView) {
                (webView.parent as? ViewGroup)?.removeView(webView)
                container.removeAllViews()
                container.addView(
                    webView,
                    ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                )
            }
        },
        modifier = modifier
    )
}
