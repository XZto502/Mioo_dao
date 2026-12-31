package com.mioo.dao.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        HistoryEntity::class,
        BookmarkEntity::class,
        CacheEntity::class,
        CachePostPreview::class,
        ThreadProgressEntity::class,
        ReaderProgressEntity::class,
        CloudFeedThreadEntity::class,
        CloudFeedSyncEntity::class,
        DraftEntity::class,
        OfflineThreadEntity::class,
        PostActionHistoryEntity::class,
        SubscriptionWatchEntity::class,
        FloorBookmarkEntity::class,
        ThreadUpdateEntity::class
    ],
    version = 20,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun postActionHistoryDao(): PostActionHistoryDao
    abstract fun historyDao(): HistoryDao
    abstract fun cacheDao(): CacheDao
    abstract fun progressDao(): ProgressDao
    abstract fun cloudFeedDao(): CloudFeedDao
    abstract fun draftDao(): DraftDao
    abstract fun offlineThreadDao(): OfflineThreadDao
    abstract fun subscriptionWatchDao(): SubscriptionWatchDao
    abstract fun floorBookmarkDao(): FloorBookmarkDao
    abstract fun threadUpdateDao(): ThreadUpdateDao
}
