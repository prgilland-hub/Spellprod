package com.spellingpractice.app

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.spellingpractice.core.AppData
import com.spellingpractice.core.DataFile
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as SpellingApplication
    private val dataFile = DataFile(File(app.filesDir, "spelling.json"))
    private val saver = Executors.newSingleThreadExecutor()

    var data by mutableStateOf(dataFile.load())
        private set

    val speaker = Speaker(app, app.recordings)
    val recorder = Recorder(app, app.recordings)

    init {
        deleteUnusedRecordings()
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
        saver.shutdown()
    }
}
