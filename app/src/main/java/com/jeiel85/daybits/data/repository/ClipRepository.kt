package com.jeiel85.daybits.data.repository

import com.jeiel85.daybits.data.database.ClipDao
import com.jeiel85.daybits.data.model.Clip
import kotlinx.coroutines.flow.Flow

class ClipRepository(private val clipDao: ClipDao) {
    fun getClipsForDate(dateStr: String): Flow<List<Clip>> = clipDao.getClipsForDate(dateStr)
    
    suspend fun getClipsForDateSync(dateStr: String): List<Clip> = clipDao.getClipsForDateSync(dateStr)

    suspend fun insertClip(clip: Clip): Long = clipDao.insertClip(clip)

    suspend fun updateClips(clips: List<Clip>) = clipDao.updateClips(clips)

    suspend fun deleteClipById(id: Long) = clipDao.deleteClipById(id)

    val recordedDates: Flow<List<String>> = clipDao.getRecordedDates()
}
