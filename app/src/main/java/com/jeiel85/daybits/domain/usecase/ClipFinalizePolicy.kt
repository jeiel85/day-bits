package com.jeiel85.daybits.domain.usecase

import androidx.camera.video.VideoRecordEvent

/**
 * Decides whether a finished CameraX recording should be kept as a clip.
 *
 * CameraX reports some "errors" after which the output file is still a valid, playable
 * recording (limit reached, camera closed because the screen went to the background,
 * storage ran out mid-recording). Dropping those silently loses footage the user shot, while
 * keeping files from real failures leaves garbage in the clip list that breaks merging.
 */
object ClipFinalizePolicy {

    private val ERRORS_WITH_VALID_OUTPUT = setOf(
        VideoRecordEvent.Finalize.ERROR_NONE,
        VideoRecordEvent.Finalize.ERROR_DURATION_LIMIT_REACHED,
        VideoRecordEvent.Finalize.ERROR_FILE_SIZE_LIMIT_REACHED,
        VideoRecordEvent.Finalize.ERROR_SOURCE_INACTIVE,
        VideoRecordEvent.Finalize.ERROR_INSUFFICIENT_STORAGE
    )

    fun shouldKeep(errorCode: Int, fileSizeBytes: Long, recordedDurationNanos: Long): Boolean =
        errorCode in ERRORS_WITH_VALID_OUTPUT && fileSizeBytes > 0L && recordedDurationNanos > 0L
}
