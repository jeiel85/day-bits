package com.jeiel85.daybits

import androidx.camera.video.VideoRecordEvent.Finalize
import com.jeiel85.daybits.domain.usecase.ClipFinalizePolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipFinalizePolicyTest {

    private val size = 1_024L
    private val duration = 3_000_000_000L

    @Test
    fun keepsSuccessfulRecording() {
        assertTrue(ClipFinalizePolicy.shouldKeep(Finalize.ERROR_NONE, size, duration))
    }

    @Test
    fun keepsRecordingsWhoseOutputCameraXReportsAsValid() {
        listOf(
            Finalize.ERROR_DURATION_LIMIT_REACHED,
            Finalize.ERROR_FILE_SIZE_LIMIT_REACHED,
            Finalize.ERROR_SOURCE_INACTIVE, // app went to background / screen left mid-recording
            Finalize.ERROR_INSUFFICIENT_STORAGE // storage ran out after some footage was written
        ).forEach { code ->
            assertTrue("error $code", ClipFinalizePolicy.shouldKeep(code, size, duration))
        }
    }

    @Test
    fun discardsRealFailures() {
        listOf(
            Finalize.ERROR_UNKNOWN,
            Finalize.ERROR_INVALID_OUTPUT_OPTIONS,
            Finalize.ERROR_ENCODING_FAILED,
            Finalize.ERROR_RECORDER_ERROR,
            Finalize.ERROR_NO_VALID_DATA
        ).forEach { code ->
            assertFalse("error $code", ClipFinalizePolicy.shouldKeep(code, size, duration))
        }
    }

    @Test
    fun discardsEmptyOutputEvenWithoutError() {
        assertFalse(ClipFinalizePolicy.shouldKeep(Finalize.ERROR_NONE, 0L, duration))
        assertFalse(ClipFinalizePolicy.shouldKeep(Finalize.ERROR_INSUFFICIENT_STORAGE, size, 0L))
    }
}
