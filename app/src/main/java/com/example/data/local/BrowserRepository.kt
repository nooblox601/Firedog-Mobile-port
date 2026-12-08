package com.example.data.local

import com.example.data.model.BookmarkEntity
import com.example.data.model.BrowserPreferences
import com.example.data.model.HistoryEntity
import com.example.data.model.SearchEngine
import com.example.data.model.ThemeMode
import com.example.data.model.ToolbarPosition
import com.example.data.model.TrackingProtectionLevel
import kotlinx.coroutines.flow.Flow

class BrowserRepository(
    private val bookmarkDao: BookmarkDao,
    private val historyDao: HistoryDao,
    private val preferencesRepository: PreferencesRepository
) {
    val allBookmarks: Flow<List<BookmarkEntity>> = bookmarkDao.getAllBookmarks()
    val pinnedBookmarks: Flow<List<BookmarkEntity>> = bookmarkDao.getPinnedBookmarks()
    val allHistory: Flow<List<HistoryEntity>> = historyDao.getAllHistory()
    val recentHistory: Flow<List<HistoryEntity>> = historyDao.getRecentHistory(8)
    val preferences: Flow<BrowserPreferences> = preferencesRepository.preferencesFlow

    suspend fun toggleBookmark(title: String, url: String): Boolean {
        val existing = bookmarkDao.getByUrl(url)
        return if (existing != null) {
            bookmarkDao.deleteByUrl(url)
            false
        } else {
            bookmarkDao.insert(
                BookmarkEntity(
                    title = title.ifBlank { url },
                    url = url,
                    isPinned = false
                )
            )
            true
        }
    }

    suspend fun addOrUpdateBookmark(title: String, url: String, isPinned: Boolean = false) {
        val existing = bookmarkDao.getByUrl(url)
        if (existing != null) {
            bookmarkDao.updateBookmark(existing.id, title.ifBlank { url }, url)
        } else {
            bookmarkDao.insert(
                BookmarkEntity(
                    title = title.ifBlank { url },
                    url = url,
                    isPinned = isPinned
                )
            )
        }
    }

    suspend fun updateBookmarkById(id: Long, title: String, url: String) {
        bookmarkDao.updateBookmark(id, title, url)
    }

    suspend fun setBookmarkPinned(id: Long, pinned: Boolean) {
        bookmarkDao.setPinned(id, pinned)
    }

    suspend fun deleteBookmark(id: Long) {
        bookmarkDao.deleteById(id)
    }

    suspend fun recordVisit(title: String, url: String) {
        if (url.isBlank() || url.startsWith("firedog://") || url.startsWith("about:")) return
        val existing = historyDao.getByUrl(url)
        val cleanTitle = title.ifBlank { url }
        if (existing != null) {
            historyDao.insert(
                existing.copy(
                    title = cleanTitle,
                    visitedAt = System.currentTimeMillis(),
                    visitCount = existing.visitCount + 1
                )
            )
        } else {
            historyDao.insert(
                HistoryEntity(
                    title = cleanTitle,
                    url = url,
                    visitedAt = System.currentTimeMillis(),
                    visitCount = 1
                )
            )
        }
    }

    suspend fun deleteHistoryItem(id: Long) {
        historyDao.deleteById(id)
    }

    suspend fun clearHistory() {
        historyDao.clearAll()
    }

    suspend fun searchSuggestions(query: String): Pair<List<BookmarkEntity>, List<HistoryEntity>> {
        if (query.isBlank()) return emptyList<BookmarkEntity>() to emptyList()
        val bookmarks = bookmarkDao.searchBookmarks(query)
        val history = historyDao.searchHistory(query)
        return bookmarks to history
    }

    suspend fun setSearchEngine(engine: SearchEngine) = preferencesRepository.setSearchEngine(engine)
    suspend fun setToolbarPosition(position: ToolbarPosition) = preferencesRepository.setToolbarPosition(position)
    suspend fun setThemeMode(mode: ThemeMode) = preferencesRepository.setThemeMode(mode)
    suspend fun setTrackingProtectionLevel(level: TrackingProtectionLevel) =
        preferencesRepository.setTrackingProtectionLevel(level)
    suspend fun setHttpsOnlyMode(enabled: Boolean) = preferencesRepository.setHttpsOnlyMode(enabled)
    suspend fun setJavaScriptEnabled(enabled: Boolean) = preferencesRepository.setJavaScriptEnabled(enabled)
    suspend fun setTextZoom(zoom: Int) = preferencesRepository.setTextZoom(zoom)
    suspend fun incrementTrackersBlocked(count: Int = 1) =
        preferencesRepository.incrementTrackersBlocked(count)
}
