package com.jeiel85.daybits.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "clips")
data class Clip(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateStr: String, // format "yyyy-MM-dd"
    val filePath: String,
    val durationMs: Long,
    val timestamp: Long = System.currentTimeMillis(),
    val displayOrder: Int = 0,
    val title: String? = null
)
