package com.jeiel85.daybits.domain.usecase

import com.jeiel85.daybits.data.model.DailyStory
import com.jeiel85.daybits.data.repository.ClipRepository
import com.jeiel85.daybits.data.repository.DailyStoryRepository
import com.jeiel85.daybits.data.storage.LocalFileManager
import java.io.File

class CreateDailyStoryUseCase(
    private val clipRepository: ClipRepository,
    private val dailyStoryRepository: DailyStoryRepository,
    private val localFileManager: LocalFileManager,
    private val videoMergeUseCase: VideoMergeUseCase
) {
    suspend fun execute(dateStr: String): Result<DailyStory> {
        val clips = clipRepository.getClipsForDateSync(dateStr)
        if (clips.isEmpty()) {
            return Result.failure(Exception("No clips found for $dateStr"))
        }

        val inputFiles = clips.map { File(it.filePath) }
        val outputFile = localFileManager.generateVlogFile(dateStr)

        val success = videoMergeUseCase.mergeVideos(inputFiles, outputFile)
        return if (success) {
            val existingStory = dailyStoryRepository.getStoryForDateSync(dateStr)
            val updatedStory = DailyStory(
                dateStr = dateStr,
                filePath = outputFile.absolutePath,
                title = existingStory?.title ?: "vlog-$dateStr",
                isMerged = true
            )
            dailyStoryRepository.insertStory(updatedStory)
            Result.success(updatedStory)
        } else {
            Result.failure(Exception("Video merge failed for $dateStr"))
        }
    }
}
