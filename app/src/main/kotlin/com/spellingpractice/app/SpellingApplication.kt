package com.spellingpractice.app

import android.app.Application
import java.io.File

class SpellingApplication : Application() {
    val recordings: File by lazy { File(filesDir, "recordings").apply { mkdirs() } }
    val photos: File by lazy { File(cacheDir, "photos").apply { mkdirs() } }
}
