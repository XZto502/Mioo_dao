package com.mioo.dao.data.local

import androidx.room.Entity
import androidx.room.Index

@Entity(
    tableName = "floor_bookmarks",
    primaryKeys = ["threadId", "postId"],
    indices = [Index(value = ["savedAt"])]
)
data class FloorBookmarkEntity(
    val threadId: String,
    val postId: String,
    val page: Int,
    val poOnly: Boolean,
    val threadTitle: String,
    val excerpt: String,
    val imageUrl: String? = null,
    val note: String = "",
    val savedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
