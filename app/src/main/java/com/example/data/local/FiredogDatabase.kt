package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.BookmarkEntity
import com.example.data.model.HistoryEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Database(
    entities = [BookmarkEntity::class, HistoryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class FiredogDatabase : RoomDatabase() {
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun historyDao(): HistoryDao

    companion object {
        @Volatile
        private var INSTANCE: FiredogDatabase? = null

        fun getInstance(context: Context): FiredogDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    FiredogDatabase::class.java,
                    "firedog_browser.db"
                )
                    .addCallback(SeedCallback())
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private class SeedCallback : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
                scope.launch {
                    INSTANCE?.bookmarkDao()?.insertAllIgnore(defaultBookmarks())
                }
            }
        }

        private fun defaultBookmarks(): List<BookmarkEntity> {
            val now = System.currentTimeMillis()
            return listOf(
                BookmarkEntity(
                    title = "DuckDuckGo",
                    url = "https://duckduckgo.com",
                    isPinned = true,
                    createdAt = now - 6000
                ),
                BookmarkEntity(
                    title = "Wikipedia",
                    url = "https://en.wikipedia.org",
                    isPinned = true,
                    createdAt = now - 5000
                ),
                BookmarkEntity(
                    title = "MDN Web Docs",
                    url = "https://developer.mozilla.org",
                    isPinned = true,
                    createdAt = now - 4000
                ),
                BookmarkEntity(
                    title = "GitHub",
                    url = "https://github.com",
                    isPinned = true,
                    createdAt = now - 3000
                ),
                BookmarkEntity(
                    title = "Hacker News",
                    url = "https://news.ycombinator.com",
                    isPinned = true,
                    createdAt = now - 2000
                ),
                BookmarkEntity(
                    title = "Mozilla",
                    url = "https://www.mozilla.org",
                    isPinned = true,
                    createdAt = now - 1000
                )
            )
        }
    }
}
