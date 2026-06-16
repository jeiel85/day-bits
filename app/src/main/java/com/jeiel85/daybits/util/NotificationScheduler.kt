package com.jeiel85.daybits.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.*
import com.jeiel85.daybits.MainActivity
import com.jeiel85.daybits.data.database.AppDatabase
import com.jeiel85.daybits.data.repository.ClipRepository
import com.jeiel85.daybits.data.repository.DailyStoryRepository
import com.jeiel85.daybits.data.storage.LocalFileManager
import com.jeiel85.daybits.domain.usecase.CreateDailyStoryUseCase
import com.jeiel85.daybits.domain.usecase.VideoMergeUseCase
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class NotificationScheduler(private val context: Context) {

    companion object {
        const val REMINDER_WORK_NAME = "daybits_reminders"
        const val AUTO_MERGE_WORK_NAME = "daybits_auto_merge"
        const val CHANNEL_ID = "daybits_notifications"
        private const val TAG = "NotificationScheduler"
    }

    fun setupNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "DayBits Reminders"
            val descriptionText = "Friendly reminders to record and compile daily vlogs"
            val importance = NotificationManager.IMPORTANCE_DEFAULT
            val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                description = descriptionText
            }
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    fun scheduleDailyReminder(hour: Int, minute: Int) {
        val workManager = WorkManager.getInstance(context)
        
        val calendar = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, hour)
            set(java.util.Calendar.MINUTE, minute)
            set(java.util.Calendar.SECOND, 0)
        }
        val currentTime = System.currentTimeMillis()
        if (calendar.timeInMillis <= currentTime) {
            calendar.add(java.util.Calendar.DAY_OF_YEAR, 1)
        }
        val initialDelay = calendar.timeInMillis - currentTime

        val reminderRequest = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .addTag("reminder_tag")
            .build()

        workManager.enqueueUniquePeriodicWork(
            REMINDER_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            reminderRequest
        )
        Log.d(TAG, "Scheduled daily reminder at $hour:$minute with delay: ${initialDelay / 1000}s")
    }

    fun scheduleAutoMerge(hour: Int, minute: Int) {
        val workManager = WorkManager.getInstance(context)

        val calendar = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, hour)
            set(java.util.Calendar.MINUTE, minute)
            set(java.util.Calendar.SECOND, 0)
        }
        val currentTime = System.currentTimeMillis()
        if (calendar.timeInMillis <= currentTime) {
            calendar.add(java.util.Calendar.DAY_OF_YEAR, 1)
        }
        val initialDelay = calendar.timeInMillis - currentTime

        val mergeRequest = PeriodicWorkRequestBuilder<AutoMergeWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .addTag("auto_merge_tag")
            .build()

        workManager.enqueueUniquePeriodicWork(
            AUTO_MERGE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            mergeRequest
        )
        Log.d(TAG, "Scheduled auto merge vlog at $hour:$minute with delay: ${initialDelay / 1000}s")
    }

    fun triggerImmediateReminder() {
        val reminderRequest = OneTimeWorkRequestBuilder<ReminderWorker>().build()
        WorkManager.getInstance(context).enqueue(reminderRequest)
    }
}

class ReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        sendNotification()
        return Result.success()
    }

    private fun sendNotification() {
        val notificationManager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        
        val intent = android.content.Intent(applicationContext, MainActivity::class.java).apply {
            flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntentFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
        } else {
            android.app.PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pendingIntent = android.app.PendingIntent.getActivity(applicationContext, 0, intent, pendingIntentFlags)

        val builder = NotificationCompat.Builder(applicationContext, NotificationScheduler.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle("DayBits 시간입니다! 🎬")
            .setContentText("오늘 하루의 조각을 비디오로 기록해 보세요.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        notificationManager.notify(1001, builder.build())
    }
}

class AutoMergeWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        Log.d("AutoMergeWorker", "AutoMergeWorker background vlog creation trigger")
        return try {
            val db = AppDatabase.getDatabase(applicationContext)
            val clipRep = ClipRepository(db.clipDao())
            val storyRep = DailyStoryRepository(db.dailyStoryDao())
            val fileMgr = LocalFileManager(applicationContext)
            val mergeUse = VideoMergeUseCase()
            val createStoryUse = CreateDailyStoryUseCase(clipRep, storyRep, fileMgr, mergeUse)

            // Standard format date
            val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            
            val result = createStoryUse.execute(todayStr)
            if (result.isSuccess) {
                Log.d("AutoMergeWorker", "vlog automatically compiled for $todayStr")
                Result.success()
            } else {
                Log.e("AutoMergeWorker", "Auto merge fail: ${result.exceptionOrNull()?.message}")
                Result.retry()
            }
        } catch (e: Exception) {
            Log.e("AutoMergeWorker", "AutoMergeWorker failed with exception", e)
            Result.failure()
        }
    }
}
