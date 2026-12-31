package com.mioo.dao.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Counts use normal thread pagination, excluding the repeated promotional row. */
@Entity(tableName = "thread_updates", indices = [Index(value = ["updatedAt"])])
data class ThreadUpdateEntity(
    @PrimaryKey val threadId: String,
    val title: String,
    val knownCount: Int = 0,
    val readCount: Int = 0,
    val lastReadPostId: Long = 0L,
    val lastReadPage: Int = 1,
    val latestPoIndex: Int = 0,
    val updatedAt: Long = 0L,
    val preview: String? = null,
    val poCheckedCount: Int = 0,
    val checkedAt: Long = 0L
)
