package com.spellingpractice.app

import android.content.Context
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.spellingpractice.core.Word
import java.io.File
import java.io.IOException
import java.util.Locale

enum class VoiceState { STARTING, READY, UNAVAILABLE }

/** Says words aloud, using a parent's recording when there is one. */
class Speaker(context: Context, private val recordings: File) {
    var voice by mutableStateOf(VoiceState.STARTING)
        private set

    private var player: MediaPlayer? = null
    private val tts: TextToSpeech = TextToSpeech(context) { status -> onVoiceStarted(status) }

    private fun onVoiceStarted(status: Int) {
        val deviceLanguage = Locale.getDefault().takeIf { it.language == "en" }
        val ready = status == TextToSpeech.SUCCESS &&
            listOfNotNull(deviceLanguage, Locale.US).any { tts.setLanguage(it) >= TextToSpeech.LANG_AVAILABLE }
        if (ready) tts.setSpeechRate(0.8f)
        voice = if (ready) VoiceState.READY else VoiceState.UNAVAILABLE
    }

    private fun recordingOf(word: Word): File? =
        word.recording?.let { File(recordings, it) }?.takeIf { it.exists() }

    fun canSay(word: Word): Boolean = recordingOf(word) != null || voice == VoiceState.READY

    /** Says the word, then its sentence if it has one, then the word again. */
    fun say(word: Word) {
        stop()
        val recording = recordingOf(word)
        if (recording != null) {
            val played = play(recording) { if (word.sentence.isNotBlank()) speak(word.sentence) }
            if (played) return
        }
        speak(word.text)
        if (word.sentence.isNotBlank()) {
            pause()
            speak(word.sentence)
            pause()
            speak(word.text)
        }
    }

    private fun play(file: File, onDone: () -> Unit): Boolean {
        val newPlayer = MediaPlayer()
        return try {
            newPlayer.setDataSource(file.path)
            newPlayer.setOnCompletionListener { onDone() }
            newPlayer.prepare()
            newPlayer.start()
            player = newPlayer
            true
        } catch (e: IOException) {
            // Fall back to the device voice when a recording is damaged.
            newPlayer.release()
            false
        }
    }

    private fun speak(text: String) {
        if (voice == VoiceState.READY) tts.speak(text, TextToSpeech.QUEUE_ADD, null, text)
    }

    private fun pause() {
        tts.playSilentUtterance(500, TextToSpeech.QUEUE_ADD, null)
    }

    fun stop() {
        player?.release()
        player = null
        if (voice == VoiceState.READY) tts.stop()
    }

    fun release() {
        stop()
        tts.shutdown()
    }
}
