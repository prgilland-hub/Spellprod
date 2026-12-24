package com.spellingpractice.app

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.spellingpractice.core.Candidate
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

/** Runs the real text recognition, so it needs a device or emulator. */
@RunWith(AndroidJUnit4::class)
class PhotoReadingTest {
    @Test fun readsTwoColumnWordList() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val photo = File(instrumentation.targetContext.cacheDir, "word-list.jpg")
        instrumentation.context.assets.open("word-list.jpg").use { input -> photo.outputStream().use(input::copyTo) }

        val result = CompletableFuture<List<Candidate>?>()
        instrumentation.runOnMainSync {
            readWordList(instrumentation.targetContext, Uri.fromFile(photo)) { result.complete(it) }
        }
        val words = result.get(3, TimeUnit.MINUTES).orEmpty().filter { it.likely }.map { it.text }

        assertEquals(
            setOf(
                "because", "friend", "don't", "enough", "favorite",
                "people", "ice cream", "their", "beautiful", "Wednesday",
            ),
            words.toSet(),
        )
    }
}
