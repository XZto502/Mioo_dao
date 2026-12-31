package com.mioo.dao.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "thread_progress")
data class ThreadProgressEntity(
    @PrimaryKey val threadId: String,
    val page: Int,
    val firstVisibleIndex: Int = 0,
    @ColumnInfo(defaultValue = "0") val scrollOffset: Int = 0,
    val anchorPostId: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

/** A row exists only while this thread is in paginated reader mode.
 * PO pages have different boundaries, so never write their numbers to thread_progress.
 */
@Entity(tableName = "reader_progress")
data class ReaderProgressEntity(
    @PrimaryKey val threadId: String,
    val postId: String,
    val page: Int,
    val charOffset: Int,
    val poOnly: Boolean,
    @ColumnInfo(defaultValue = "''") val pageCounts: String = ""
)
