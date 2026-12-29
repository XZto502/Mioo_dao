package com.mioo.dao.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface ProgressDao {
    @Query("SELECT * FROM reader_progress WHERE threadId = :threadId")
    suspend fun reader(threadId: String): ReaderProgressEntity?

    @Query("SELECT * FROM reader_progress")
    suspend fun allReaders(): List<ReaderProgressEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveReaders(positions: List<ReaderProgressEntity>)

    @Query("DELETE FROM reader_progress WHERE threadId = :threadId")
    suspend fun deleteReader(threadId: String)

    @Transaction
    suspend fun exitReader(threadId: String, position: ThreadProgressEntity?) {
        if (position != null) upsert(position)
        deleteReader(threadId)
    }

    @Transaction
    suspend fun clearThread(threadId: String) {
        deleteReader(threadId)
        delete(threadId)
    }

    @Query("SELECT * FROM thread_progress")
    suspend fun getAll(): List<ThreadProgressEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(progress: List<ThreadProgressEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(progress: ThreadProgressEntity)

    @Query("SELECT * FROM thread_progress WHERE threadId = :threadId LIMIT 1")
    suspend fun get(threadId: String): ThreadProgressEntity?

    @Query("DELETE FROM thread_progress WHERE threadId = :threadId")
    suspend fun delete(threadId: String)

    @Query("DELETE FROM thread_progress")
    suspend fun clearLists()

    @Query("DELETE FROM reader_progress")
    suspend fun clearReaders()

    @Transaction
    suspend fun clearAll() {
        clearLists()
        clearReaders()
    }
}
