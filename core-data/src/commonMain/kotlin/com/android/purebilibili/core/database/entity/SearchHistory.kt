package com.android.purebilibili.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.android.purebilibili.core.platform.currentEpochMillis

@Entity(tableName = "search_history")
data class SearchHistory(
    @PrimaryKey
    val keyword: String,
    val timestamp: Long = currentEpochMillis(),
)
