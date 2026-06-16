package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_stories")
data class DailyStory(
    @PrimaryKey val dateStr: String, // format "yyyy-MM-dd"
    val filePath: String?,
    val title: String?,
    val createdAt: Long = System.currentTimeMillis(),
    val isMerged: Boolean = false
)
