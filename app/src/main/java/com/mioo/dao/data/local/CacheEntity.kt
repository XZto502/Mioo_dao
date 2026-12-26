package com.mioo.dao.data.local

import androidx.room.Entity
import androidx.room.ColumnInfo
import androidx.room.Index

@Entity(
    tableName = "api_cache",
    primaryKeys = ["cacheKey", "page"],
    indices = [
        Index(name = "index_api_cache_cachedAt", value = ["cachedAt"]),
        Index(name = "index_api_cache_searchIndexed_page_cacheKey", value = ["searchIndexed", "page", "cacheKey"])
    ]
)
data class CacheEntity(
    val cacheKey: String,
    val page: Int,
    val jsonResponse: String,
    val cachedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "0") val searchIndexed: Boolean = false,
    @ColumnInfo(defaultValue = "0") val feedStale: Boolean = false
)
