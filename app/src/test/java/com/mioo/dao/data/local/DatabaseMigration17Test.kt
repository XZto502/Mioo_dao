package com.mioo.dao.data.local

import androidx.sqlite.db.SupportSQLiteDatabase
import com.mioo.dao.di.DatabaseModule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class DatabaseMigration17Test {

    @Test
    fun migration19To20AddsReaderPageCountsWithoutDroppingProgress() {
        val migration = DatabaseModule.MIGRATION_19_20
        assertEquals(19, migration.startVersion)
        assertEquals(20, migration.endVersion)
        val sql = mutableListOf<String>()
        val db = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            check(method.name == "execSQL")
            sql.add(args[0] as String)
            null
        } as SupportSQLiteDatabase

        migration.migrate(db)
        assertEquals(
            listOf("ALTER TABLE `reader_progress` ADD COLUMN `pageCounts` TEXT NOT NULL DEFAULT ''"),
            sql
        )
        assertTrue(sql.none { it.contains("DROP TABLE", ignoreCase = true) })
    }

    @Test
    fun readerUpgradeAddsOnlyTheIndependentReaderTable() {
        val migration = DatabaseModule.MIGRATION_18_19
        assertEquals(18, migration.startVersion)
        assertEquals(19, migration.endVersion)
        val sql = mutableListOf<String>()
        val db = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            check(method.name == "execSQL")
            sql.add(args[0] as String)
            null
        } as SupportSQLiteDatabase

        migration.migrate(db)
        val create = sql.single()
        assertTrue(create.startsWith("CREATE TABLE IF NOT EXISTS reader_progress"))
        assertTrue(create.contains("threadId TEXT NOT NULL PRIMARY KEY"))
        assertTrue(create.contains("charOffset INTEGER NOT NULL"))
        assertTrue(create.contains("poOnly INTEGER NOT NULL"))
    }

    @Test
    fun migration17To18RegistersFloorBookmarksAndThreadUpdates() {
        assertEquals(17, DatabaseModule.MIGRATION_17_18.startVersion)
        assertEquals(18, DatabaseModule.MIGRATION_17_18.endVersion)
        val executedSql = mutableListOf<String>()
        val db = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            when (method.name) {
                "execSQL" -> { executedSql.add(args[0] as String); null }
                "close" -> null
                else -> error("Unexpected SupportSQLiteDatabase call: ${method.name}")
            }
        } as SupportSQLiteDatabase

        DatabaseModule.MIGRATION_17_18.migrate(db)
        assertTrue(executedSql.any { it.contains("CREATE TABLE IF NOT EXISTS `floor_bookmarks`") })
        assertTrue(executedSql.any { it.contains("CREATE INDEX IF NOT EXISTS `index_floor_bookmarks_savedAt`") })
        assertTrue(executedSql.any { it.contains("CREATE TABLE IF NOT EXISTS `thread_updates`") })
        assertTrue(executedSql.any { it.contains("CREATE INDEX IF NOT EXISTS `index_thread_updates_updatedAt`") })
        assertTrue(executedSql.none { it.contains("DROP TABLE", ignoreCase = true) })
    }

    @Test
    fun migration16To17MetadataMatchesVersions() {
        assertEquals(16, DatabaseModule.MIGRATION_16_17.startVersion)
        assertEquals(17, DatabaseModule.MIGRATION_16_17.endVersion)
    }

    @Test
    fun migration16To17CreatesAllExpectedIndexesWithoutDestructiveSql() {
        val executedSql = mutableListOf<String>()
        val db = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            when (method.name) {
                "execSQL" -> {
                    executedSql.add(args[0] as String)
                    null
                }
                "close" -> null
                else -> error("Unexpected SupportSQLiteDatabase call: ${method.name}")
            }
        } as SupportSQLiteDatabase

        DatabaseModule.MIGRATION_16_17.migrate(db)

        val expectedIndexes = listOf(
            "CREATE INDEX IF NOT EXISTS `index_api_cache_cachedAt` ON `api_cache` (`cachedAt`)",
            "CREATE INDEX IF NOT EXISTS `index_api_cache_searchIndexed_page_cacheKey` ON `api_cache` (`searchIndexed`, `page`, `cacheKey`)",
            "CREATE INDEX IF NOT EXISTS `index_bookmarks_timestamp` ON `bookmarks` (`timestamp`)",
            "CREATE INDEX IF NOT EXISTS `index_history_forumName_fid` ON `history` (`forumName`, `fid`)",
            "CREATE INDEX IF NOT EXISTS `index_offline_threads_downloadedAt` ON `offline_threads` (`downloadedAt`)",
            "CREATE INDEX IF NOT EXISTS `index_subscription_watch_manualOverride` ON `subscription_watch` (`manualOverride`)",
            "CREATE INDEX IF NOT EXISTS `index_subscription_watch_nextCheckAt` ON `subscription_watch` (`nextCheckAt`)",
            "CREATE INDEX IF NOT EXISTS `index_cloud_feed_threads_feedUuid_position_savedAt_threadId` ON `cloud_feed_threads` (`feedUuid`, `position`, `savedAt`, `threadId`)",
            "CREATE INDEX IF NOT EXISTS `index_drafts_updatedAt` ON `drafts` (`updatedAt`)"
        )

        assertEquals(expectedIndexes, executedSql)
        assertTrue(executedSql.all { it.startsWith("CREATE INDEX IF NOT EXISTS ") })
    }
}
