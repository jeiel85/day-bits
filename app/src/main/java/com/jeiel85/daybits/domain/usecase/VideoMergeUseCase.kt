package com.jeiel85.daybits.domain.usecase

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.util.Log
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
     */
    suspend fun mergeVideos(inputFiles: List<File>, outputFile: File): Boolean = withContext(Dispatchers.IO) {
        val validFiles = inputFiles.filter { it.exists() && it.length() > 0 }
        if (validFiles.isEmpty()) return@withContext false
        if (validFiles.size == 1) {
            return@withContext try {
                validFiles[0].copyTo(outputFile, overwrite = true)
                true
            } catch (e: Exception) {
                Log.e(TAG, "Failed copying single clip", e)
                false
            }
        }

        var muxer: MediaMuxer? = null
        try {
            // Find track formats from the first file
            val referenceFile = validFiles[0]
            val videoExtractorRef = MediaExtractor()
            videoExtractorRef.setDataSource(referenceFile.absolutePath)

            var videoFormat: MediaFormat? = null
            var audioFormat: MediaFormat? = null

            for (i in 0 until videoExtractorRef.trackCount) {
                val format = videoExtractorRef.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("video/")) {
                    videoFormat = format
                } else if (mime.startsWith("audio/")) {
                    audioFormat = format
                }
            }

            if (videoFormat == null) {
                Log.e(TAG, "Error: No video track in source file")
                videoExtractorRef.release()
                return@withContext false
            }

            // Target destination file
            if (outputFile.exists()) outputFile.delete()
            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            // Add audio and video tracks
            val outVideoIndex = muxer.addTrack(videoFormat)
            val outAudioIndex = if (audioFormat != null) muxer.addTrack(audioFormat) else -1

            muxer.start()
            videoExtractorRef.release()

            var videoOffsetUs = 0L
            var audioOffsetUs = 0L

            val buffer = ByteBuffer.allocate(2 * 1024 * 1024) // 2MB frame buffer
            val bufferInfo = MediaCodec.BufferInfo()

            for (file in validFiles) {
                val extractor = MediaExtractor()
                extractor.setDataSource(file.absolutePath)

                var fileVideoTrackIndex = -1
                var fileAudioTrackIndex = -1

                for (i in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(i)
                    val mime = format.getString(MediaFormat.KEY_MIME) ?: ""
                    if (mime.startsWith("video/")) {
                        fileVideoTrackIndex = i
                    } else if (mime.startsWith("audio/")) {
                        fileAudioTrackIndex = i
                    }
                }

                // Process video
                var currentFileLastVideoPts = 0L
                if (fileVideoTrackIndex != -1) {
                    extractor.selectTrack(fileVideoTrackIndex)
                    var done = false
                    while (!done) {
                        bufferInfo.offset = 0
                        bufferInfo.size = extractor.readSampleData(buffer, 0)
                        if (bufferInfo.size < 0) {
                            done = true
                        } else {
                            val pts = extractor.sampleTime
                            bufferInfo.presentationTimeUs = videoOffsetUs + pts
                            bufferInfo.flags = extractor.sampleFlags
                            muxer.writeSampleData(outVideoIndex, buffer, bufferInfo)
                            currentFileLastVideoPts = pts
                            extractor.advance()
                        }
                    }
                    extractor.unselectTrack(fileVideoTrackIndex)
                }

                // Process audio
                var currentFileLastAudioPts = 0L
                if (fileAudioTrackIndex != -1 && outAudioIndex != -1) {
                    extractor.selectTrack(fileAudioTrackIndex)
                    var done = false
                    while (!done) {
                        bufferInfo.offset = 0
                        bufferInfo.size = extractor.readSampleData(buffer, 0)
                        if (bufferInfo.size < 0) {
                            done = true
                        } else {
                            val pts = extractor.sampleTime
                            bufferInfo.presentationTimeUs = audioOffsetUs + pts
                            bufferInfo.flags = extractor.sampleFlags
                            muxer.writeSampleData(outAudioIndex, buffer, bufferInfo)
                            currentFileLastAudioPts = pts
                            extractor.advance()
                        }
                    }
                    extractor.unselectTrack(fileAudioTrackIndex)
                }

                extractor.release()

                // Increment offsets for sequential concatenation
                videoOffsetUs += currentFileLastVideoPts + 33_000L // 33ms buffer
                audioOffsetUs += currentFileLastAudioPts + 23_000L // 23ms buffer
            }

            true
        } catch (e: Exception) {
            Log.e(TAG, "Failure during media merging", e)
            false
        } finally {
            try {
                muxer?.stop()
                muxer?.release()
            } catch (e: Exception) {
                Log.e(TAG, "Muxer clean up final exception", e)
            }
        }
    }
}
