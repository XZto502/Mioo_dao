package com.mioo.dao.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.mioo.dao.data.local.AppDatabase
import com.mioo.dao.data.local.CloudFeedDao
import com.mioo.dao.data.local.HistoryDao
import com.mioo.dao.data.local.CacheDao
import com.mioo.dao.data.local.SettingsDataStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    /** v5 adds the cloud-feed membership cache (云端收藏夹已收藏状态). */
    private val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `cloud_feed_threads` (" +
                    "`feedUuid` TEXT NOT NULL, " +
                    "`threadId` TEXT NOT NULL, " +
                    "`savedAt` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`feedUuid`, `threadId`))"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_cloud_feed_threads_threadId` " +
                    "ON `cloud_feed_threads` (`threadId`)"
            )
        }
    }

    /** v6 adds the 发言草稿箱 table. */
    private val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `drafts` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`type` TEXT NOT NULL, " +
                    "`targetId` TEXT NOT NULL, " +
                    "`targetName` TEXT NOT NULL, " +
                    "`title` TEXT, " +
                    "`name` TEXT, " +
                    "`content` TEXT NOT NULL, " +
                    "`updatedAt` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_drafts_type_targetId` " +
                    "ON `drafts` (`type`, `targetId`)"
            )
        }
    }

    /** v7 caches the reply count per cloud-feed thread (feed API 不返回回复数，需补抓缓存). */
    private val MIGRATION_6_7 = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE `cloud_feed_threads` ADD COLUMN `replyCount` INTEGER NOT NULL DEFAULT 0"
            )
        }
    }

    /**
     * v8 adds the 已离线串 marker table (pages JSON stays in api_cache).
     * 迁移加固：v7 在存量设备上有两种历史形态——
     * 1) 正式链 v7 = MIGRATION_6_7 产物（cloud_feed_threads 已带 replyCount，无 offline_threads）；
     * 2) 2026-10-26 中间测试版的 v7 = 已建旧结构 offline_threads，且 cloud_feed_threads 缺 replyCount。
     * 形态 2 的设备升上来时 6→7 不会重跑，这里用 PRAGMA 探测补列，并强制重建 offline_threads
     * （旧结构列名完全不同，CREATE IF NOT EXISTS 会跳过导致校验崩溃；离线登记重建即可，串重新下载恢复）。
     */
    private val MIGRATION_7_8 = object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
            val cloudColumns = mutableListOf<String>()
            db.query("PRAGMA table_info(`cloud_feed_threads`)").use { cursor ->
                val nameIdx = cursor.getColumnIndexOrThrow("name")
                while (cursor.moveToNext()) cloudColumns.add(cursor.getString(nameIdx))
            }
            if ("replyCount" !in cloudColumns) {
                db.execSQL(
                    "ALTER TABLE `cloud_feed_threads` ADD COLUMN `replyCount` INTEGER NOT NULL DEFAULT 0"
                )
            }
            db.execSQL("DROP TABLE IF EXISTS `offline_threads`")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `offline_threads` (" +
                    "`threadId` TEXT NOT NULL PRIMARY KEY, " +
                    "`title` TEXT, " +
                    "`contentSummary` TEXT NOT NULL, " +
                    "`poUserHash` TEXT NOT NULL, " +
                    "`fid` TEXT, " +
                    "`forumName` TEXT NOT NULL, " +
                    "`replyCount` INTEGER NOT NULL, " +
                    "`imageFilesJson` TEXT NOT NULL, " +
                    "`imageBytes` INTEGER NOT NULL, " +
                    "`coverFile` TEXT, " +
                    "`downloadedAt` INTEGER NOT NULL)"
            )
        }
    }

    private val MIGRATION_8_9 = object : Migration(8, 9) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE thread_progress ADD COLUMN scrollOffset INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE thread_progress ADD COLUMN anchorPostId TEXT")
        }
    }

    private val MIGRATION_9_10 = object : Migration(9, 10) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE history ADD COLUMN forumName TEXT NOT NULL DEFAULT ''")
            db.execSQL("""CREATE TABLE IF NOT EXISTS post_action_history (
                id TEXT NOT NULL PRIMARY KEY, type TEXT NOT NULL, threadId TEXT, forumId TEXT,
                forumName TEXT NOT NULL, cookieHash TEXT NOT NULL, threadTitle TEXT, threadSummary TEXT NOT NULL,
                title TEXT, authorName TEXT, content TEXT NOT NULL, imageUrl TEXT, imagePath TEXT,
                timestamp INTEGER NOT NULL, minimumThreadId INTEGER)""")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_post_action_history_type_timestamp ON post_action_history(type, timestamp)")
        }
    }

    private val MIGRATION_10_11 = object : Migration(10, 11) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("DROP INDEX IF EXISTS index_drafts_type_targetId")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_drafts_type_targetId ON drafts(type, targetId)")
        }
    }

    private fun SupportSQLiteDatabase.tableColumns(table: String): Set<String> {
        val columns = mutableSetOf<String>()
        query("PRAGMA table_info(`$table`)").use { cursor ->
            val nameIdx = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) columns.add(cursor.getString(nameIdx))
        }
        return columns
    }

    internal val MIGRATION_11_12 = object : Migration(11, 12) {
        override fun migrate(db: SupportSQLiteDatabase) {
            val cloudColumns = db.tableColumns("cloud_feed_threads")
            if ("title" !in cloudColumns) {
                db.execSQL("ALTER TABLE `cloud_feed_threads` ADD COLUMN `title` TEXT")
            }
            if ("position" !in cloudColumns) {
                db.execSQL("ALTER TABLE `cloud_feed_threads` ADD COLUMN `position` INTEGER NOT NULL DEFAULT 2147483647")
            }
            db.execSQL("DROP TABLE IF EXISTS `cloud_feed_sync`")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `cloud_feed_sync` (" +
                    "`feedUuid` TEXT NOT NULL PRIMARY KEY, " +
                    "`lastCheckedAt` INTEGER NOT NULL, " +
                    "`lastFullScanAt` INTEGER NOT NULL)"
            )
        }
    }

    internal val MIGRATION_12_13 = object : Migration(12, 13) {
        override fun migrate(db: SupportSQLiteDatabase) {
            val cacheColumns = db.tableColumns("api_cache")
            if ("searchIndexed" !in cacheColumns) {
                db.execSQL("ALTER TABLE `api_cache` ADD COLUMN `searchIndexed` INTEGER NOT NULL DEFAULT 0")
            }
            if ("feedStale" !in cacheColumns) {
                db.execSQL("ALTER TABLE `api_cache` ADD COLUMN `feedStale` INTEGER NOT NULL DEFAULT 0")
            }
            db.execSQL("DROP TABLE IF EXISTS `cache_post_previews`")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `cache_post_previews` (
                    `cacheKey` TEXT NOT NULL, `page` INTEGER NOT NULL, `threadId` TEXT NOT NULL,
                    `title` TEXT, `content` TEXT NOT NULL, `userHash` TEXT NOT NULL, `now` TEXT NOT NULL,
                    `imageUrl` TEXT, `replyCount` INTEGER NOT NULL,
                    PRIMARY KEY(`cacheKey`, `page`, `threadId`),
                    FOREIGN KEY(`cacheKey`, `page`) REFERENCES `api_cache`(`cacheKey`, `page`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_cache_post_previews_threadId` " +
                    "ON `cache_post_previews` (`threadId`)"
            )
        }
    }

    internal val MIGRATION_13_14 = object : Migration(13, 14) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("DROP TABLE IF EXISTS `subscription_watch`")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `subscription_watch` (
                    `threadId` TEXT NOT NULL,
                    `title` TEXT,
                    `poUserHash` TEXT NOT NULL,
                    `source` TEXT NOT NULL,
                    `notifyMode` INTEGER NOT NULL,
                    `lastReadReplyCount` INTEGER NOT NULL,
                    `lastNotifiedReplyCount` INTEGER NOT NULL,
                    `lastKnownReplyCount` INTEGER NOT NULL,
                    `lastNotifiedReplyId` INTEGER NOT NULL,
                    `lastActivityAt` INTEGER NOT NULL,
                    `lastCheckedAt` INTEGER NOT NULL,
                    `nextCheckAt` INTEGER NOT NULL,
                    `consecutiveIdleChecks` INTEGER NOT NULL,
                    PRIMARY KEY(`threadId`)
                )
                """.trimIndent()
            )
        }
    }

    internal val MIGRATION_14_15 = object : Migration(14, 15) {
        override fun migrate(db: SupportSQLiteDatabase) {
            val watchColumns = db.tableColumns("subscription_watch")
            if ("folderUuid" !in watchColumns) {
                db.execSQL("ALTER TABLE `subscription_watch` ADD COLUMN `folderUuid` TEXT")
            }
            if ("manualOverride" !in watchColumns) {
                db.execSQL("ALTER TABLE `subscription_watch` ADD COLUMN `manualOverride` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `subscription_watch` SET `manualOverride` = 1 WHERE `notifyMode` != 1")
            }
        }
    }

    internal val MIGRATION_15_16 = object : Migration(15, 16) {
        override fun migrate(db: SupportSQLiteDatabase) {
            val historyColumns = db.tableColumns("history")
            if ("imageUrl" !in historyColumns) {
                db.execSQL("ALTER TABLE `history` ADD COLUMN `imageUrl` TEXT")
            }
        }
    }

    internal val MIGRATION_16_17 = object : Migration(16, 17) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_api_cache_cachedAt` " +
                    "ON `api_cache` (`cachedAt`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_api_cache_searchIndexed_page_cacheKey` " +
                    "ON `api_cache` (`searchIndexed`, `page`, `cacheKey`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_bookmarks_timestamp` " +
                    "ON `bookmarks` (`timestamp`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_history_forumName_fid` " +
                    "ON `history` (`forumName`, `fid`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_offline_threads_downloadedAt` " +
                    "ON `offline_threads` (`downloadedAt`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_subscription_watch_manualOverride` " +
                    "ON `subscription_watch` (`manualOverride`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_subscription_watch_nextCheckAt` " +
                    "ON `subscription_watch` (`nextCheckAt`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_cloud_feed_threads_feedUuid_position_savedAt_threadId` " +
                    "ON `cloud_feed_threads` (`feedUuid`, `position`, `savedAt`, `threadId`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_drafts_updatedAt` " +
                    "ON `drafts` (`updatedAt`)"
            )
        }
    }

    internal val MIGRATION_17_18 = object : Migration(17, 18) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE TABLE IF NOT EXISTS `floor_bookmarks` (`threadId` TEXT NOT NULL, `postId` TEXT NOT NULL, `page` INTEGER NOT NULL, `poOnly` INTEGER NOT NULL, `threadTitle` TEXT NOT NULL, `excerpt` TEXT NOT NULL, `imageUrl` TEXT, `note` TEXT NOT NULL, `savedAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`threadId`, `postId`))")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_floor_bookmarks_savedAt` ON `floor_bookmarks` (`savedAt`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `thread_updates` (`threadId` TEXT NOT NULL, `title` TEXT NOT NULL, `knownCount` INTEGER NOT NULL, `readCount` INTEGER NOT NULL, `lastReadPostId` INTEGER NOT NULL, `lastReadPage` INTEGER NOT NULL, `latestPoIndex` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `preview` TEXT, `poCheckedCount` INTEGER NOT NULL, `checkedAt` INTEGER NOT NULL, PRIMARY KEY(`threadId`))")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_thread_updates_updatedAt` ON `thread_updates` (`updatedAt`)")
        }
    }

    internal val MIGRATION_18_19 = object : Migration(18, 19) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """CREATE TABLE IF NOT EXISTS reader_progress (
                    threadId TEXT NOT NULL PRIMARY KEY, postId TEXT NOT NULL,
                    page INTEGER NOT NULL, charOffset INTEGER NOT NULL, poOnly INTEGER NOT NULL
                )""".trimIndent()
            )
        }
    }

    internal val MIGRATION_19_20 = object : Migration(19, 20) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE `reader_progress` ADD COLUMN `pageCounts` TEXT NOT NULL DEFAULT ''"
            )
        }
    }

    @Provides
    @Singleton
    fun providePostActionHistoryDao(database: AppDatabase): com.mioo.dao.data.local.PostActionHistoryDao = database.postActionHistoryDao()

    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "mioo_dao.db"
        )
            // Versions 1–3 were never given a real migration. Keep that one-time
            // destructive path. Version 4+ (favorites, history, progress, cloud-feed
            // cache) must survive later upgrades via real migrations.
            .fallbackToDestructiveMigrationFrom(1, 2, 3)
            // 侧载分发下用户可能回滚安装旧版：降级重建好过访问 DB 即崩溃循环
            .fallbackToDestructiveMigrationOnDowngrade()
            .addMigrations(MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20)
            // First open happens on IO during Application warm — keep main free for Compose.
            .setQueryExecutor(java.util.concurrent.Executors.newFixedThreadPool(2))
            .setTransactionExecutor(java.util.concurrent.Executors.newSingleThreadExecutor())
            .build()
    }

    @Provides
    @Singleton
    fun provideHistoryDao(database: AppDatabase): HistoryDao {
        return database.historyDao()
    }

    @Provides
    @Singleton
    fun provideCacheDao(database: AppDatabase): CacheDao {
        return database.cacheDao()
    }

    @Provides
    @Singleton
    fun provideProgressDao(database: AppDatabase): com.mioo.dao.data.local.ProgressDao {
        return database.progressDao()
    }

    @Provides
    @Singleton
    fun provideCloudFeedDao(database: AppDatabase): CloudFeedDao {
        return database.cloudFeedDao()
    }

    @Provides
    @Singleton
    fun provideDraftDao(database: AppDatabase): com.mioo.dao.data.local.DraftDao {
        return database.draftDao()
    }

    @Provides
    @Singleton
    fun provideOfflineThreadDao(database: AppDatabase): com.mioo.dao.data.local.OfflineThreadDao {
        return database.offlineThreadDao()
    }

    @Provides
    @Singleton
    fun provideSubscriptionWatchDao(database: AppDatabase): com.mioo.dao.data.local.SubscriptionWatchDao {
        return database.subscriptionWatchDao()
    }

    @Provides
    @Singleton
    fun provideFloorBookmarkDao(database: AppDatabase): com.mioo.dao.data.local.FloorBookmarkDao = database.floorBookmarkDao()

    @Provides
    @Singleton
    fun provideThreadUpdateDao(database: AppDatabase): com.mioo.dao.data.local.ThreadUpdateDao = database.threadUpdateDao()

    @Provides
    @Singleton
    fun provideSettingsDataStore(@ApplicationContext context: Context): SettingsDataStore {
        return SettingsDataStore.getInstance(context)
    }
}
