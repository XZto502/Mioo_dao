package com.mioo.dao.di

import android.database.Cursor
import androidx.sqlite.db.SupportSQLiteDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class DatabaseMigrationTest {

    @Test
    fun migration12To13AddsMissingColumnsAndRebuildsOrphanPreviewTable() {
        val db = FakeSupportDatabase(
            tableColumns = mapOf(
                "api_cache" to listOf("cacheKey", "page", "jsonResponse", "cachedAt")
            )
        )

        DatabaseModule.MIGRATION_12_13.migrate(db.asProxy())

        assertTrue(db.executedSql.any { it.contains("ALTER TABLE `api_cache` ADD COLUMN `searchIndexed`") })
        assertTrue(db.executedSql.any { it.contains("ALTER TABLE `api_cache` ADD COLUMN `feedStale`") })

        val dropIdx = db.executedSql.indexOfFirst { it == "DROP TABLE IF EXISTS `cache_post_previews`" }
        val createIdx = db.executedSql.indexOfFirst { it.contains("CREATE TABLE IF NOT EXISTS `cache_post_previews`") }
        val indexIdx = db.executedSql.indexOfFirst {
            it == "CREATE INDEX IF NOT EXISTS `index_cache_post_previews_threadId` ON `cache_post_previews` (`threadId`)"
        }
        assertTrue("Expected DROP TABLE before CREATE TABLE", dropIdx in 0 until createIdx)
        assertTrue("Expected CREATE INDEX after CREATE TABLE", indexIdx > createIdx)
        assertTrue(
            db.executedSql[createIdx].contains("ON UPDATE NO ACTION ON DELETE CASCADE")
        )
    }

    @Test
    fun migration12To13SkipsExistingColumnsWhenRebuildingPreviewTable() {
        val db = FakeSupportDatabase(
            tableColumns = mapOf(
                "api_cache" to listOf("cacheKey", "page", "jsonResponse", "cachedAt", "searchIndexed", "feedStale")
            )
        )

        DatabaseModule.MIGRATION_12_13.migrate(db.asProxy())

        assertFalse(db.executedSql.any { it.startsWith("ALTER TABLE `api_cache`") })
        assertEquals(
            listOf(
                "DROP TABLE IF EXISTS `cache_post_previews`",
                "CREATE INDEX IF NOT EXISTS `index_cache_post_previews_threadId` ON `cache_post_previews` (`threadId`)"
            ),
            listOf(db.executedSql.first(), db.executedSql.last())
        )
    }

    @Test
    fun migration11To12GuardsColumnsAndRebuildsCloudFeedSync() {
        val missingColsDb = FakeSupportDatabase(
            tableColumns = mapOf(
                "cloud_feed_threads" to listOf("feedUuid", "threadId", "savedAt", "replyCount")
            )
        )
        DatabaseModule.MIGRATION_11_12.migrate(missingColsDb.asProxy())

        assertTrue(missingColsDb.executedSql.any { it.contains("ALTER TABLE `cloud_feed_threads` ADD COLUMN `title`") })
        assertTrue(missingColsDb.executedSql.any { it.contains("ALTER TABLE `cloud_feed_threads` ADD COLUMN `position`") })
        val dropIdx = missingColsDb.executedSql.indexOf("DROP TABLE IF EXISTS `cloud_feed_sync`")
        val createIdx = missingColsDb.executedSql.indexOfFirst { it.contains("CREATE TABLE IF NOT EXISTS `cloud_feed_sync`") }
        assertTrue(dropIdx in 0 until createIdx)

        val existingColsDb = FakeSupportDatabase(
            tableColumns = mapOf(
                "cloud_feed_threads" to listOf("feedUuid", "threadId", "savedAt", "replyCount", "title", "position")
            )
        )
        DatabaseModule.MIGRATION_11_12.migrate(existingColsDb.asProxy())
        assertFalse(existingColsDb.executedSql.any { it.startsWith("ALTER TABLE `cloud_feed_threads`") })
        assertTrue(existingColsDb.executedSql.contains("DROP TABLE IF EXISTS `cloud_feed_sync`"))
    }

    @Test
    fun migration13To14RebuildsSubscriptionWatchTable() {
        val db = FakeSupportDatabase(tableColumns = emptyMap())

        DatabaseModule.MIGRATION_13_14.migrate(db.asProxy())

        val dropIdx = db.executedSql.indexOf("DROP TABLE IF EXISTS `subscription_watch`")
        val createIdx = db.executedSql.indexOfFirst { it.contains("CREATE TABLE IF NOT EXISTS `subscription_watch`") }
        assertTrue("Expected DROP TABLE before CREATE TABLE", dropIdx in 0 until createIdx)
        val createSql = db.executedSql[createIdx]
        assertTrue(createSql.contains("PRIMARY KEY(`threadId`)"))
        assertTrue(createSql.contains("`notifyMode` INTEGER NOT NULL"))
        assertTrue(createSql.contains("`nextCheckAt` INTEGER NOT NULL"))
    }

    @Test
    fun migration14To15AddsMissingColumnsAndBackfillsManualOverride() {
        val db = FakeSupportDatabase(
            tableColumns = mapOf(
                "subscription_watch" to listOf(
                    "threadId", "title", "poUserHash", "source", "notifyMode",
                    "lastReadReplyCount", "lastNotifiedReplyCount", "lastKnownReplyCount",
                    "lastNotifiedReplyId", "lastActivityAt", "lastCheckedAt",
                    "nextCheckAt", "consecutiveIdleChecks"
                )
            )
        )

        DatabaseModule.MIGRATION_14_15.migrate(db.asProxy())

        val folderIdx = db.executedSql.indexOf("ALTER TABLE `subscription_watch` ADD COLUMN `folderUuid` TEXT")
        val overrideIdx = db.executedSql.indexOf(
            "ALTER TABLE `subscription_watch` ADD COLUMN `manualOverride` INTEGER NOT NULL DEFAULT 0"
        )
        val backfillIdx = db.executedSql.indexOf(
            "UPDATE `subscription_watch` SET `manualOverride` = 1 WHERE `notifyMode` != 1"
        )
        assertTrue("Expected folderUuid column addition", folderIdx >= 0)
        assertTrue("Expected manualOverride column addition", overrideIdx > folderIdx)
        assertTrue("Expected manualOverride backfill after adding column", backfillIdx > overrideIdx)
    }

    @Test
    fun migration14To15SkipsExistingColumnsWithoutOverwritingManualOverride() {
        val db = FakeSupportDatabase(
            tableColumns = mapOf(
                "subscription_watch" to listOf(
                    "threadId", "title", "poUserHash", "source", "notifyMode",
                    "lastReadReplyCount", "lastNotifiedReplyCount", "lastKnownReplyCount",
                    "lastNotifiedReplyId", "lastActivityAt", "lastCheckedAt",
                    "nextCheckAt", "consecutiveIdleChecks", "folderUuid", "manualOverride"
                )
            )
        )

        DatabaseModule.MIGRATION_14_15.migrate(db.asProxy())

        assertTrue(db.executedSql.isEmpty())
    }

    @Test
    fun migration15To16AddsHistoryImageUrlWhenMissing() {
        val db = FakeSupportDatabase(
            tableColumns = mapOf(
                "history" to listOf(
                    "id", "fid", "content", "userid", "now", "title", "name", "timestamp", "forumName"
                )
            )
        )

        DatabaseModule.MIGRATION_15_16.migrate(db.asProxy())

        assertEquals(
            listOf("ALTER TABLE `history` ADD COLUMN `imageUrl` TEXT"),
            db.executedSql
        )
    }

    @Test
    fun migration15To16SkipsExistingHistoryImageUrlColumn() {
        val db = FakeSupportDatabase(
            tableColumns = mapOf(
                "history" to listOf(
                    "id", "fid", "content", "userid", "now", "title", "name", "timestamp", "forumName", "imageUrl"
                )
            )
        )

        DatabaseModule.MIGRATION_15_16.migrate(db.asProxy())

        assertTrue(db.executedSql.isEmpty())
    }

    private class FakeSupportDatabase(
        private val tableColumns: Map<String, List<String>>
    ) {
        val executedSql = mutableListOf<String>()

        fun asProxy(): SupportSQLiteDatabase = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            when (method.name) {
                "execSQL" -> {
                    executedSql.add(args[0] as String)
                    null
                }
                "query" -> {
                    val sql = args[0] as String
                    val match = Regex("""PRAGMA table_info\(`?([^`)]+)`?\)""").find(sql)
                    val cols = match?.groupValues?.get(1)?.let { tableColumns[it] }.orEmpty()
                    createColumnCursor(cols)
                }
                "close" -> null
                else -> error("Unexpected SupportSQLiteDatabase call: ${method.name}")
            }
        } as SupportSQLiteDatabase

        private fun createColumnCursor(columns: List<String>): Cursor {
            var index = -1
            return Proxy.newProxyInstance(
                Cursor::class.java.classLoader,
                arrayOf(Cursor::class.java)
            ) { _, method, args ->
                when (method.name) {
                    "getColumnIndexOrThrow" -> {
                        assertEquals("name", args[0])
                        1
                    }
                    "moveToNext" -> {
                        index++
                        index < columns.size
                    }
                    "getString" -> columns[index]
                    "close" -> null
                    else -> error("Unexpected Cursor call: ${method.name}")
                }
            } as Cursor
        }
    }
}
