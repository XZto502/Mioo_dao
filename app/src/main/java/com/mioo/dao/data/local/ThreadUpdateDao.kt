package com.mioo.dao.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ThreadUpdateDao {
    @Query("SELECT * FROM thread_updates ORDER BY updatedAt DESC, threadId")
    fun observeAll(): Flow<List<ThreadUpdateEntity>>

    @Query("SELECT * FROM thread_updates WHERE threadId = :threadId LIMIT 1")
    suspend fun get(threadId: String): ThreadUpdateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ThreadUpdateEntity)

    @Query("DELETE FROM thread_updates WHERE threadId = :threadId")
    suspend fun delete(threadId: String)

    @Query("""
        UPDATE thread_updates SET
          knownCount = MAX(knownCount, :readCount),
          readCount = :readCount,
          lastReadPostId = 0,
          lastReadPage = 1
        WHERE threadId = :threadId AND readCount < :readCount
    """)
    suspend fun markReadCount(threadId: String, readCount: Int)
}
