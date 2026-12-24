package com.spellingpractice.app

import android.speech.tts.TextToSpeech
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelProvider
import com.spellingpractice.core.AppData
import com.spellingpractice.core.Child
import com.spellingpractice.core.KeyboardChoice
import com.spellingpractice.core.Level
import com.spellingpractice.core.Reminder
import com.spellingpractice.core.Word
import com.spellingpractice.core.WordList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowTextToSpeech

/** Keeps the tests from looking for real updates online. */
class OfflineApplication : SpellingApplication() {
    override val updater: AppUpdater? = null
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = OfflineApplication::class, qualifiers = "w1280dp-h800dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppFlowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private val viewModel get() = ViewModelProvider(compose.activity)[AppViewModel::class.java]
    private val tts get() = ShadowTextToSpeech.getLastTextToSpeechInstance()

    /** The view model factory keeps the first test's application, and with it that test's saved data. */
    @Before fun startEmpty() = compose.runOnIdle { viewModel.update { AppData() } }

    private fun startVoice(status: Int = TextToSpeech.SUCCESS) {
        ShadowTextToSpeech.addLanguageAvailability(java.util.Locale.US)
        compose.runOnIdle { shadowOf(tts).onInitListener.onInit(status) }
    }

    private fun setUp(level: Level, keyboard: KeyboardChoice = KeyboardChoice.LARGE_LETTERS, word: String = "don't") {
        val child = Child("c", "Sam", startLevel = level, keyboard = keyboard)
        compose.runOnIdle {
            viewModel.update { it.saveChild(child).saveList(WordList("l", "c", "Week 1", 1, listOf(Word("w", word)))) }
        }
        compose.onNodeWithText("Sam").performClick()
        compose.onNodeWithText("Practice").performClick()
    }

    private fun tapKeys(letters: String) = letters.forEach { compose.onNodeWithText(it.toString()).performClick() }

    @Test fun `a parent can add a child and a typed list`() {
        compose.onNodeWithText("Add a child").performClick()
        compose.onNodeWithText("Name").performTextInput("Sam")
        compose.onNodeWithText("Save").performClick()
        compose.onNodeWithText("Add a word list").performClick()
        compose.onNodeWithText("Save").assertIsNotEnabled()
        compose.onNodeWithText("Type a word").performClick()
        compose.onNode(hasSetTextAction() and hasText("Word")).performTextInput("because")
        compose.onNodeWithText("Save").performClick()
        compose.onNodeWithText("0 of 1 words mastered").assertIsDisplayed()
        assertEquals(listOf("because"), viewModel.data.lists.single().words.map { it.text })
    }

    @Test fun `spelling from sound with the app's letters earns a star`() {
        startVoice()
        setUp(Level.AUDIO_ONLY)
        compose.waitForIdle()
        assertEquals("don't", shadowOf(tts).lastSpokenText)
        assertTrue("the word must not be shown", compose.onAllNodesWithText("don't").fetchSemanticsNodes().isEmpty())
        tapKeys("don't")
        compose.onNodeWithText("Check").performClick()
        compose.waitForIdle()
        assertEquals(1, viewModel.data.child("c")!!.stars)
        assertEquals(1, viewModel.data.progress["w"]!!.streak)
    }

    @Test fun `a miss shows the correct spelling and drops a level`() {
        startVoice()
        setUp(Level.FIRST_LETTER)
        tapKeys("not")
        compose.onNodeWithText("Check").performClick()
        compose.onNodeWithText("You spelled it \u201Cdno't\u201D. You'll see it again soon.").assertIsDisplayed()
        compose.onNodeWithContentDescription("don't").assertIsDisplayed()
        assertEquals(Level.SEVERAL_MISSING, viewModel.data.progress["w"]!!.level)
        compose.onNodeWithText("Next").performClick()
        compose.onNodeWithText("Level 2 of 4").assertIsDisplayed()
    }

    @Test fun `asking to be shown the word counts as a miss without a wrong spelling`() {
        startVoice()
        setUp(Level.FIRST_LETTER)
        tapKeys("o")
        compose.onNodeWithText("Show me").performClick()
        compose.onNodeWithText("Look at how it's spelled. You'll see it again soon.").assertIsDisplayed()
        assertEquals(1, viewModel.data.progress["w"]!!.misses)
        assertEquals(null, viewModel.data.progress["w"]!!.lastWrongAnswer)
    }

    @Test fun `finishing a round starts the streak`() {
        startVoice()
        setUp(Level.AUDIO_ONLY, word = "to")
        repeat(2) {
            tapKeys("to")
            compose.onNodeWithText("Check").performClick()
            compose.mainClock.advanceTimeBy(2000)
        }
        compose.onNodeWithText("Day 1 of your streak. Come back tomorrow!").assertIsDisplayed()
        assertEquals(1, viewModel.data.child("c")!!.streak.days)
    }

    @Test fun `the reminder is shown only while someone still has to practice`() {
        val app = compose.activity.application
        val notifications = shadowOf(app.getSystemService(android.app.NotificationManager::class.java))
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val file = com.spellingpractice.core.DataFile((app as SpellingApplication).dataFile)
        val remind = { ReminderReceiver().onReceive(app, android.content.Intent("com.spellingpractice.app.REMIND")) }
        val data = AppData(reminder = Reminder(enabled = true)).saveChild(Child("c", "Sam"))
            .saveList(WordList("l", "c", "Week 1", 1, listOf(Word("w", "cat"))))

        file.save(data.finishRound("c", java.time.LocalDate.now().toEpochDay()))
        remind()
        assertEquals(0, notifications.size())
        file.save(data)
        remind()
        assertEquals(1, notifications.size())
    }

    @Test fun `the tablet keyboard can be used instead`() {
        startVoice()
        setUp(Level.AUDIO_ONLY, KeyboardChoice.DEVICE, "ice cream")
        compose.onNodeWithContentDescription("Type your answer").performTextInput("ice cream")
        compose.onNodeWithText("Check").performClick()
        compose.waitForIdle()
        assertEquals(1, viewModel.data.child("c")!!.stars)
    }

    @Test fun `without a voice the word is never tested by sound alone`() {
        startVoice(TextToSpeech.ERROR)
        setUp(Level.AUDIO_ONLY)
        compose.onNodeWithText("Level 3 of 4").assertIsDisplayed()
        tapKeys("ont")
        compose.onNodeWithText("Check").performClick()
        compose.waitForIdle()
        assertFalse("w" in viewModel.data.progress)
    }
}
