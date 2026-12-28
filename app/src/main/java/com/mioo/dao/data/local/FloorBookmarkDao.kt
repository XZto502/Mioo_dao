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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(bookmark: FloorBookmarkEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(bookmarks: List<FloorBookmarkEntity>)

    @Query("DELETE FROM floor_bookmarks WHERE threadId = :threadId AND postId = :postId")
    suspend fun remove(threadId: String, postId: String)
}
