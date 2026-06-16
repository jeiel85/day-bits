package com.jeiel85.daybits.data.database

import androidx.room.*
import com.jeiel85.daybits.data.model.Clip
import kotlinx.coroutines.flow.Flow

@Dao
interface ClipDao {
    @Query("SELECT * FROM clips WHERE dateStr = :dateStr ORDER BY displayOrder ASC, timestamp ASC")
    fun getClipsForDate(dateStr: String): Flow<List<Clip>>

    @Query("SELECT * FROM clips WHERE dateStr = :dateStr ORDER BY displayOrder ASC, timestamp ASC")
    suspend fun getClipsForDateSync(dateStr: String): List<Clip>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClip(clip: Clip): Long

    @Update
    suspend fun updateClips(clips: List<Clip>)

    @Query("DELETE FROM clips WHERE id = :id")
    suspend fun deleteClipById(id: Long)

    @Query("SELECT DISTINCT dateStr FROM clips")
    fun getRecordedDates(): Flow<List<String>>
}
