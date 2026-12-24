package com.spellingpractice.app

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.spellingpractice.core.newId
import java.io.File
import java.io.IOException

/** Records a parent saying a word. */
class Recorder(private val context: Context, private val recordings: File) {
    /** The word being recorded now. */
    var recordingWordId by mutableStateOf<String?>(null)
        private set

    private var recorder: MediaRecorder? = null
    private var file: File? = null

    fun start(wordId: String): Boolean {
        stop()
        val target = File(recordings, newId() + ".m4a")
        @Suppress("DEPRECATION")
        val started = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()
        try {
            started.setAudioSource(MediaRecorder.AudioSource.MIC)
            started.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            started.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            started.setAudioSamplingRate(44_100)
            started.setAudioEncodingBitRate(96_000)
            started.setOutputFile(target.path)
            started.prepare()
            started.start()
        } catch (e: IOException) {
            started.release()
            return false
        } catch (e: RuntimeException) {
            // MediaRecorder reports a busy or missing microphone this way.
            started.release()
            return false
        }
        recorder = started
        file = target
        recordingWordId = wordId
        return true
    }

    /** Returns the file name, or null if nothing usable was recorded. */
    fun stop(): String? {
        val active = recorder ?: return null
        val target = file
        recorder = null
        file = null
        recordingWordId = null
        return try {
            active.stop()
            target?.name
        } catch (e: RuntimeException) {
            // Thrown when stopped before any sound was captured.
            target?.delete()
            null
        } finally {
            active.release()
        }
    }
}
