package com.jeiel85.daybits.data.storage

import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import java.io.File
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class LocalFileManager(private val context: Context) {

    companion object {
        private const val TAG = "LocalFileManager"
    }

    private val clipsDir = File(context.filesDir, "clips").apply { if (!exists()) mkdirs() }
    private val vlogsDir = File(context.filesDir, "vlogs").apply { if (!exists()) mkdirs() }

    fun generateClipFile(dateStr: String): File {
        val timestamp = SimpleDateFormat("HHmmss_SSS", Locale.getDefault()).format(Date())
        return File(clipsDir, "CLIP_${dateStr}_${timestamp}.mp4")
    }

    fun generateVlogFile(dateStr: String): File {
        return File(vlogsDir, "VLOG_${dateStr}.mp4")
    }

    fun deleteFile(path: String): Boolean {
        val file = File(path)
        return if (file.exists()) file.delete() else false
    }

    fun exportToGallery(sourcePath: String, dateStr: String): String? {
        val sourceFile = File(sourcePath)
        if (!sourceFile.exists()) return null

        val displayName = "DayBits_${dateStr}_vlog.mp4"
        val resolver = context.contentResolver

        val videoDetails = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/DayBits")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }

        val collection = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val videoUri = resolver.insert(collection, videoDetails) ?: return null

        return try {
            val outStream = resolver.openOutputStream(videoUri)
                ?: throw java.io.IOException("No output stream for $videoUri")
            outStream.use { out ->
                FileInputStream(sourceFile).use { inStream ->
                    inStream.copyTo(out)
                }
            }

            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                videoDetails.clear()
                videoDetails.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(videoUri, videoDetails, null, null)
            }

            videoUri.toString()
        } catch (e: Exception) {
            // Remove the half-written / still-pending MediaStore row so a failed export
            // (e.g. storage full) does not leave a broken or invisible entry in the gallery.
            Log.e(TAG, "Gallery export failed for $sourcePath", e)
            try {
                resolver.delete(videoUri, null, null)
            } catch (cleanup: Exception) {
                Log.e(TAG, "Failed to remove incomplete gallery entry $videoUri", cleanup)
            }
            null
        }
    }
}
