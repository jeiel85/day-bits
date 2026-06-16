package com.jeiel85.daybits.data.repository

import com.jeiel85.daybits.data.database.DailyStoryDao
import com.jeiel85.daybits.data.model.DailyStory
import kotlinx.coroutines.flow.Flow

class DailyStoryRepository(private val dailyStoryDao: DailyStoryDao) {
    fun getStoryForDate(dateStr: String): Flow<DailyStory?> = dailyStoryDao.getStoryForDate(dateStr)

    suspend fun getStoryForDateSync(dateStr: String): DailyStory? = dailyStoryDao.getStoryForDateSync(dateStr)

    val allStories: Flow<List<DailyStory>> = dailyStoryDao.getAllStories()

    suspend fun insertStory(story: DailyStory) = dailyStoryDao.insertStory(story)

    suspend fun deleteStory(dateStr: String) = dailyStoryDao.deleteStory(dateStr)
}
