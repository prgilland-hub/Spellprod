package com.spellingpractice.app

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.spellingpractice.core.AppData
import com.spellingpractice.core.DataFile
import com.spellingpractice.core.Reminder
import java.time.LocalDate
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as SpellingApplication
    private val dataFile = DataFile(app.dataFile)
    private val saver = Executors.newSingleThreadExecutor()

    var data by mutableStateOf(dataFile.load())
        private set

    /** Whether the home screen is showing, so nothing would be lost if the app closed. */
    var atHome = true

    val speaker = Speaker(app, app.recordings)
    /** Counted in days since 1970, and refreshed whenever the app comes back to the screen. */
    var today by mutableLongStateOf(LocalDate.now().toEpochDay())
        private set

    val sounds = Sounds(app)
    val recorder = Recorder(app, app.recordings)

    init {
        deleteUnusedRecordings()
        scheduleReminder(app, data.reminder)
    }

    fun refreshToday() {
        today = LocalDate.now().toEpochDay()
    }

    fun finishRound(childId: String) {
        refreshToday()
        update { it.finishRound(childId, today) }
        clearReminder(app)
    }

    fun setReminder(reminder: Reminder) {
        update { it.copy(reminder = reminder) }
        scheduleReminder(app, reminder)
    }

    fun update(change: (AppData) -> AppData) {
        val changed = change(data)
        data = changed
        saver.execute { dataFile.save(changed) }
    }

    /** Recordings left by deleted words. Recent ones are kept in case their list isn't saved yet. */
    private fun deleteUnusedRecordings() {
        val used = data.lists.flatMap { it.words }.mapNotNullTo(HashSet()) { it.recording }
        val dayAgo = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1)
        app.recordings.listFiles()?.filter { it.name !in used && it.lastModified() < dayAgo }?.forEach { it.delete() }
    }

    override fun onCleared() {
        recorder.stop()
        speaker.release()
        sounds.release()
        saver.shutdown()
    }
}
