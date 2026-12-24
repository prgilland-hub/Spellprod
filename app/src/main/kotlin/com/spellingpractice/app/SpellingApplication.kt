package com.spellingpractice.app

import android.app.Application
import java.io.File

open class SpellingApplication : Application() {
    val dataFile: File by lazy { File(filesDir, "spelling.json") }
    val recordings: File by lazy { File(filesDir, "recordings").apply { mkdirs() } }
    /** Null when the store the app came from handles updates. */
    open val updater: AppUpdater? by lazy { createUpdater(this) }
    val photos: File by lazy { File(cacheDir, "photos").apply { mkdirs() } }
}
