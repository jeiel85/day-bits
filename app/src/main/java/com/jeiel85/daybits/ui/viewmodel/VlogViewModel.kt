package com.jeiel85.daybits.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jeiel85.daybits.data.database.AppDatabase
import com.jeiel85.daybits.data.model.Clip
import com.jeiel85.daybits.data.model.DailyStory
import com.jeiel85.daybits.data.repository.ClipRepository
import com.jeiel85.daybits.data.repository.DailyStoryRepository
import com.jeiel85.daybits.data.repository.UserSettingsRepository
import com.jeiel85.daybits.data.storage.LocalFileManager
import com.jeiel85.daybits.domain.usecase.CreateDailyStoryUseCase
import com.jeiel85.daybits.domain.usecase.VideoMergeUseCase
import com.jeiel85.daybits.util.NotificationScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class VlogViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val clipRepository = ClipRepository(db.clipDao())
    private val dailyStoryRepository = DailyStoryRepository(db.dailyStoryDao())
    private val userSettingsRepository = UserSettingsRepository(application)
    private val fileManager = LocalFileManager(application)
    private val videoMergeUseCase = VideoMergeUseCase()
    private val createDailyStoryUseCase = CreateDailyStoryUseCase(
        clipRepository,
        dailyStoryRepository,
        fileManager,
        videoMergeUseCase
    )
    private val notificationScheduler = NotificationScheduler(application).apply {
        setupNotificationChannel()
    }

    private val _selectedDate = MutableStateFlow(getTodayDateString())
    val selectedDate: StateFlow<String> = _selectedDate.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val clipsForSelectedDate: StateFlow<List<Clip>> = _selectedDate
        .flatMapLatest { date -> clipRepository.getClipsForDate(date) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val storyForSelectedDate: StateFlow<DailyStory?> = _selectedDate
        .flatMapLatest { date -> dailyStoryRepository.getStoryForDate(date) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val allStories: StateFlow<List<DailyStory>> = dailyStoryRepository.allStories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recordedDates: StateFlow<List<String>> = clipRepository.recordedDates
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recordingDuration: StateFlow<Int> = userSettingsRepository.recordingDuration
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 3)

    val reminderHour: StateFlow<Int> = userSettingsRepository.reminderHour
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 18)

    val reminderMinute: StateFlow<Int> = userSettingsRepository.reminderMinute
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val autoGenHour: StateFlow<Int> = userSettingsRepository.autoGenHour
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 22)

    val autoGenMinute: StateFlow<Int> = userSettingsRepository.autoGenMinute
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _mergeStatus = MutableStateFlow<MergeState>(MergeState.Idle)
    val mergeStatus: StateFlow<MergeState> = _mergeStatus.asStateFlow()

    private val _exportStatus = MutableStateFlow<String?>(null)
    val exportStatus: StateFlow<String?> = _exportStatus.asStateFlow()

    fun selectDate(date: String) {
        _selectedDate.value = date
    }

    fun getTodayDateString(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    }

    /**
     * [dateStr] must be the day the clip is actually shot (see [getTodayDateString] at record
     * start), not the date currently selected in the timeline: a clip recorded now must not be
     * filed under a past day the user happened to be browsing, nor under "yesterday" when the
     * app stayed open past midnight.
     */
    fun generateNewClipFile(dateStr: String): File {
        return fileManager.generateClipFile(dateStr)
    }

    fun deleteOrphanClipFile(filePath: String) {
        viewModelScope.launch(Dispatchers.IO) {
            fileManager.deleteFile(filePath)
        }
    }

    fun saveClip(dateStr: String, filePath: String, durationMs: Long, title: String? = null) {
        _selectedDate.value = dateStr
        viewModelScope.launch {
            val date = dateStr
            val currentClips = clipRepository.getClipsForDateSync(date)
            val order = currentClips.size
            val clip = Clip(
                dateStr = date,
                filePath = filePath,
                durationMs = durationMs,
                displayOrder = order,
                title = title
            )
            clipRepository.insertClip(clip)
        }
    }

    fun deleteClip(clip: Clip) {
        viewModelScope.launch {
            clipRepository.deleteClipById(clip.id)
            fileManager.deleteFile(clip.filePath)
            
            val remaining = clipRepository.getClipsForDateSync(clip.dateStr)
            val updated = remaining.mapIndexed { index, item ->
                item.copy(displayOrder = index)
            }
            clipRepository.updateClips(updated)
        }
    }

    fun moveClipUp(index: Int) {
        if (index <= 0) return
        viewModelScope.launch {
            val date = _selectedDate.value
            val currentList = clipRepository.getClipsForDateSync(date).toMutableList()
            if (index < currentList.size) {
                val temp = currentList[index]
                currentList[index] = currentList[index - 1]
                currentList[index - 1] = temp

                val updated = currentList.mapIndexed { idx, item ->
                    item.copy(displayOrder = idx)
                }
                clipRepository.updateClips(updated)
            }
        }
    }

    fun moveClipDown(index: Int) {
        viewModelScope.launch {
            val date = _selectedDate.value
            val currentList = clipRepository.getClipsForDateSync(date).toMutableList()
            if (index >= 0 && index < currentList.size - 1) {
                val temp = currentList[index]
                currentList[index] = currentList[index + 1]
                currentList[index + 1] = temp

                val updated = currentList.mapIndexed { idx, item ->
                    item.copy(displayOrder = idx)
                }
                clipRepository.updateClips(updated)
            }
        }
    }

    fun compileDailyVlog() {
        viewModelScope.launch {
            _mergeStatus.value = MergeState.Merging
            val date = _selectedDate.value
            val result = createDailyStoryUseCase.execute(date)
            if (result.isSuccess) {
                _mergeStatus.value = MergeState.Success(result.getOrThrow())
            } else {
                _mergeStatus.value = MergeState.Error(result.exceptionOrNull()?.message ?: "Splicing failed")
            }
        }
    }

    fun clearMergeStatus() {
        _mergeStatus.value = MergeState.Idle
    }

    fun exportVlogToGallery(filePath: String) {
        viewModelScope.launch {
            val date = _selectedDate.value
            val result = withContext(Dispatchers.IO) { fileManager.exportToGallery(filePath, date) }
            if (result != null) {
                _exportStatus.value = "Saved vlog of $date to local Movie library! ?Ž‰"
            } else {
                _exportStatus.value = "Failed saving vlog to system gallery."
            }
        }
    }

    fun clearExportStatus() {
        _exportStatus.value = null
    }

    fun updateRecordingDuration(seconds: Int) {
        viewModelScope.launch {
            userSettingsRepository.setRecordingDuration(seconds)
        }
    }

    fun updateReminderTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            userSettingsRepository.setReminderTime(hour, minute)
            notificationScheduler.scheduleDailyReminder(hour, minute)
        }
    }

    fun updateAutoGenerateTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            userSettingsRepository.setAutoGenerateTime(hour, minute)
            notificationScheduler.scheduleAutoMerge(hour, minute)
        }
    }

    fun testReminderImmediately() {
        notificationScheduler.triggerImmediateReminder()
    }
}

sealed class MergeState {
    object Idle : MergeState()
    object Merging : MergeState()
    data class Success(val story: DailyStory) : MergeState()
    data class Error(val message: String) : MergeState()
}
