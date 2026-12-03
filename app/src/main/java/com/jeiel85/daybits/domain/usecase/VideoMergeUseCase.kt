package com.jeiel85.daybits.domain.usecase

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.util.Log
import com.jeiel85.daybits.data.storage.AtomicFileReplace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer

class VideoMergeUseCase {

    companion object {
        private const val TAG = "VideoMergeUseCase"
    }

    /**
     * Merges multiple MP4 video files into a single MP4 file sequentially.
     * Moves presentation timestamps (PTS) to prevent temporal overlapping.
     *
     * The result is written to a temp file and only replaces [outputFile] once the muxer
     * finalized successfully, so a failed merge (e.g. storage full, corrupt clip) keeps the
     * previously compiled vlog intact and never leaves a truncated file behind.
     */
    suspend fun mergeVideos(inputFiles: List<File>, outputFile: File): Boolean = withContext(Dispatchers.IO) {
        val validFiles = inputFiles.filter { it.exists() && it.length() > 0 }
        if (validFiles.isEmpty()) return@withContext false
        try {
            AtomicFileReplace.replace(outputFile) { tmp ->
                if (validFiles.size == 1) {
                    validFiles[0].copyTo(tmp, overwrite = true)
                    true
                } else {
                    muxInto(validFiles, tmp)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failure during media merging", e)
            false
        }
    }

    private fun muxInto(validFiles: List<File>, target: File): Boolean {
        var videoFormat: MediaFormat? = null
        var audioFormat: MediaFormat? = null
        val referenceExtractor = MediaExtractor()
        try {
            referenceExtractor.setDataSource(validFiles[0].absolutePath)
            for (i in 0 until referenceExtractor.trackCount) {
                val format = referenceExtractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("video/")) {
                    videoFormat = format
                } else if (mime.startsWith("audio/")) {
                    audioFormat = format
                }
            }
        } finally {
            referenceExtractor.release()
        }

        if (videoFormat == null) {
            Log.e(TAG, "Error: No video track in source file")
            return false
        }

        val muxer = MediaMuxer(target.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        try {
            val outVideoIndex = muxer.addTrack(videoFormat)
            val outAudioIndex = if (audioFormat != null) muxer.addTrack(audioFormat) else -1
            muxer.start()

            var videoOffsetUs = 0L
            var audioOffsetUs = 0L

            val buffer = ByteBuffer.allocate(2 * 1024 * 1024) // 2MB frame buffer
            val bufferInfo = MediaCodec.BufferInfo()

            for (file in validFiles) {
                val extractor = MediaExtractor()
                try {
                    extractor.setDataSource(file.absolutePath)

                    var fileVideoTrackIndex = -1
                    var fileAudioTrackIndex = -1
                    for (i in 0 until extractor.trackCount) {
                        val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: ""
                        if (mime.startsWith("video/")) {
                            fileVideoTrackIndex = i
                        } else if (mime.startsWith("audio/")) {
                            fileAudioTrackIndex = i
                        }
                    }

                    val lastVideoPts = if (fileVideoTrackIndex != -1) {
                        copyTrack(extractor, fileVideoTrackIndex, muxer, outVideoIndex, videoOffsetUs, buffer, bufferInfo)
                    } else 0L

                    val lastAudioPts = if (fileAudioTrackIndex != -1 && outAudioIndex != -1) {
                        copyTrack(extractor, fileAudioTrackIndex, muxer, outAudioIndex, audioOffsetUs, buffer, bufferInfo)
                    } else 0L

                    // Increment offsets for sequential concatenation
                    videoOffsetUs += lastVideoPts + 33_000L // 33ms buffer
                    audioOffsetUs += lastAudioPts + 23_000L // 23ms buffer
                } finally {
                    extractor.release()
                }
            }

            // stop() finalizes the moov atom; if it throws the file is unplayable, so it
            // must count as a failure rather than being swallowed during cleanup.
            muxer.stop()
            return true
        } finally {
            try {
                muxer.release()
            } catch (e: Exception) {
                Log.e(TAG, "Muxer release failed", e)
            }
        }
    }

    private fun copyTrack(
        extractor: MediaExtractor,
        trackIndex: Int,
        muxer: MediaMuxer,
        outTrackIndex: Int,
        offsetUs: Long,
        buffer: ByteBuffer,
        bufferInfo: MediaCodec.BufferInfo
    ): Long {
        var lastPts = 0L
        extractor.selectTrack(trackIndex)
        while (true) {
            bufferInfo.offset = 0
            bufferInfo.size = extractor.readSampleData(buffer, 0)
            if (bufferInfo.size < 0) break
            val pts = extractor.sampleTime
            bufferInfo.presentationTimeUs = offsetUs + pts
            bufferInfo.flags = extractor.sampleFlags
            muxer.writeSampleData(outTrackIndex, buffer, bufferInfo)
            lastPts = pts
            extractor.advance()
        }
        extractor.unselectTrack(trackIndex)
        return lastPts
    }
}
