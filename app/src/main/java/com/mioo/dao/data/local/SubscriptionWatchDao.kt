package com.mioo.dao.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface SubscriptionWatchDao {
    @Query("SELECT * FROM subscription_watch")
    fun observeAll(): Flow<List<SubscriptionWatchEntity>>

    @Query("SELECT * FROM subscription_watch")
    suspend fun getAll(): List<SubscriptionWatchEntity>

    @Query("SELECT threadId FROM subscription_watch")
    suspend fun getAllThreadIds(): List<String>

    @Query("SELECT * FROM subscription_watch WHERE threadId = :threadId LIMIT 1")
    suspend fun getById(threadId: String): SubscriptionWatchEntity?

    @Query("SELECT notifyMode FROM subscription_watch WHERE threadId = :threadId LIMIT 1")
    fun observeNotifyMode(threadId: String): Flow<Int?>

    @Query("SELECT notifyMode, manualOverride FROM subscription_watch WHERE threadId = :threadId LIMIT 1")
    fun observeWatchMode(threadId: String): Flow<SubscriptionWatchModeRow?>

    @Query("SELECT threadId, notifyMode FROM subscription_watch WHERE manualOverride = 1")
    fun observeManualOverrides(): Flow<List<SubscriptionWatchOverride>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<SubscriptionWatchEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: SubscriptionWatchEntity)

    @Query("UPDATE subscription_watch SET notifyMode = :mode, manualOverride = :manualOverride WHERE threadId = :threadId")
    suspend fun updateNotifyMode(threadId: String, mode: Int, manualOverride: Boolean)

    @Query("UPDATE subscription_watch SET nextCheckAt = :maxNextCheckAt WHERE nextCheckAt > :maxNextCheckAt")
    suspend fun clampNextCheckAt(maxNextCheckAt: Long)

    @Query(
        """
        UPDATE subscription_watch
        SET lastReadReplyCount = MAX(lastReadReplyCount, :replyCount),
            lastNotifiedReplyCount = MAX(lastNotifiedReplyCount, :replyCount),
            lastKnownReplyCount = MAX(lastKnownReplyCount, :replyCount),
            lastNotifiedReplyId = MAX(lastNotifiedReplyId, :latestReplyId),
            lastActivityAt = CASE
                WHEN :replyCount > lastKnownReplyCount THEN :nowMs
                ELSE lastActivityAt
            END
        WHERE threadId = :threadId
        """
    )
    suspend fun markRead(
        threadId: String,
        replyCount: Int,
        latestReplyId: Long,
        nowMs: Long
    )

    @Query(
        """
        UPDATE subscription_watch
        SET lastReadReplyCount = CASE
                WHEN lastCheckedAt <= 0 AND lastReadReplyCount <= 0 AND lastNotifiedReplyCount <= 0 AND lastKnownReplyCount <= 0 AND :replyCount > 0 THEN :replyCount
                ELSE lastReadReplyCount
            END,
            lastNotifiedReplyCount = CASE
                WHEN lastCheckedAt <= 0 AND lastReadReplyCount <= 0 AND lastNotifiedReplyCount <= 0 AND lastKnownReplyCount <= 0 AND :replyCount > 0 THEN :replyCount
                ELSE lastNotifiedReplyCount
            END,
            lastCheckedAt = CASE
                WHEN lastCheckedAt <= 0 AND lastReadReplyCount <= 0 AND lastNotifiedReplyCount <= 0 AND lastKnownReplyCount <= 0 AND :replyCount > 0 THEN :nowMs
                ELSE lastCheckedAt
            END,
            lastActivityAt = CASE
                WHEN NOT (lastCheckedAt <= 0 AND lastReadReplyCount <= 0 AND lastNotifiedReplyCount <= 0 AND lastKnownReplyCount <= 0) AND :replyCount > lastKnownReplyCount THEN :nowMs
                ELSE lastActivityAt
            END,
            lastKnownReplyCount = MAX(lastKnownReplyCount, :replyCount),
            title = COALESCE(:title, title),
            poUserHash = CASE
                WHEN :poUserHash IS NOT NULL AND :poUserHash != '' THEN :poUserHash
                ELSE poUserHash
            END,
            consecutiveIdleChecks = CASE
                WHEN (lastCheckedAt <= 0 AND lastReadReplyCount <= 0 AND lastNotifiedReplyCount <= 0 AND lastKnownReplyCount <= 0) OR :replyCount > lastKnownReplyCount THEN 0
                ELSE consecutiveIdleChecks
            END
        WHERE threadId = :threadId
          AND (
              (lastCheckedAt <= 0 AND lastReadReplyCount <= 0 AND lastNotifiedReplyCount <= 0 AND lastKnownReplyCount <= 0 AND (:replyCount > 0 OR consecutiveIdleChecks != 0))
              OR :replyCount > lastKnownReplyCount
              OR (:title IS NOT NULL AND title IS NOT :title)
              OR (:poUserHash IS NOT NULL AND :poUserHash != '' AND poUserHash != :poUserHash)
          )
        """
    )
    suspend fun updateObservedCount(
        threadId: String,
        replyCount: Int,
        title: String?,
        poUserHash: String?,
        nowMs: Long
    )

    @Transaction
    suspend fun updateObservedCounts(updates: List<ObservedWatchUpdate>) {
        for (update in updates) {
            updateObservedCount(
                threadId = update.threadId,
                replyCount = update.replyCount,
                title = update.title,
                poUserHash = update.poUserHash,
                nowMs = update.nowMs
            )
        }
    }

    @Query("DELETE FROM subscription_watch WHERE threadId = :threadId")
    suspend fun deleteById(threadId: String)

    @Query("DELETE FROM subscription_watch WHERE threadId IN (:threadIds)")
    suspend fun deleteByIds(threadIds: List<String>)
}

data class SubscriptionWatchModeRow(val notifyMode: Int, val manualOverride: Boolean)

data class SubscriptionWatchOverride(val threadId: String, val notifyMode: Int)

data class ObservedWatchUpdate(
    val threadId: String,
    val replyCount: Int,
    val title: String?,
    val poUserHash: String?,
    val nowMs: Long
)
