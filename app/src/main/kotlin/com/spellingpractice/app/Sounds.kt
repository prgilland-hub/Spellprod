package com.spellingpractice.app

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool

/** Short sounds, played at the same volume control as the spoken words. */
class Sounds(context: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(2)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val chime = pool.load(context, R.raw.chime, 1)
    private val applause = pool.load(context, R.raw.applause, 1)

    fun chime() = play(chime)
    fun applause() = play(applause)

    private fun play(sound: Int) {
        pool.play(sound, 1f, 1f, 1, 0, 1f)
    }

    fun release() = pool.release()
}
