package com.mioo.dao.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FloorBookmarkDao {
    @Query("SELECT * FROM floor_bookmarks ORDER BY savedAt DESC")
    fun observeAll(): Flow<List<FloorBookmarkEntity>>

    @Query("SELECT * FROM floor_bookmarks WHERE threadId = :threadId AND postId = :postId LIMIT 1")
    suspend fun get(threadId: String, postId: String): FloorBookmarkEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(bookmark: FloorBookmarkEntity): Long

    @Query("UPDATE floor_bookmarks SET note = :note, updatedAt = :updatedAt WHERE threadId = :threadId AND postId = :postId")
    suspend fun updateNote(threadId: String, postId: String, note: String, updatedAt: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(bookmarks: List<FloorBookmarkEntity>)

    @Query("DELETE FROM floor_bookmarks WHERE threadId = :threadId AND postId = :postId")
    suspend fun remove(threadId: String, postId: String)
}
