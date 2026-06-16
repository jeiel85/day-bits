package com.jeiel85.daybits.data.database

import androidx.room.*
import com.jeiel85.daybits.data.model.DailyStory
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyStoryDao {
    @Query("SELECT * FROM daily_stories WHERE dateStr = :dateStr")
    fun getStoryForDate(dateStr: String): Flow<DailyStory?>

    @Query("SELECT * FROM daily_stories WHERE dateStr = :dateStr")
    suspend fun getStoryForDateSync(dateStr: String): DailyStory?

    @Query("SELECT * FROM daily_stories ORDER BY dateStr DESC")
    fun getAllStories(): Flow<List<DailyStory>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStory(story: DailyStory)

    @Query("DELETE FROM daily_stories WHERE dateStr = :dateStr")
    suspend fun deleteStory(dateStr: String)
}
