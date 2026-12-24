package com.spellingpractice.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class AppDataTest {
    @get:Rule val folder = TemporaryFolder()

    private val child = Child("c", "Sam", startLevel = Level.FIRST_LETTER)
    private val list = WordList("l", "c", "Week 1", 1, listOf(Word("a", "cat"), Word("b", "dog")))
    private val data = AppData().saveChild(child).saveList(list)

    @Test fun `answers update stars, progress and missed words`() {
        val after = data
            .recordAnswer(child, list.words[0], "cat", true, 5)
            .recordAnswer(child, list.words[1], "dgo", false, 6)
        assertEquals(1, after.child("c")!!.stars)
        assertEquals(1, after.progress["a"]!!.streak)
        assertEquals(Level.SEVERAL_MISSING, after.progress["b"]!!.level)
        assertEquals(listOf("dog" to "dgo"), after.missedWords("c").map { it.first.text to it.second.lastWrongAnswer })
    }

    @Test fun `editing a word's spelling restarts it, other edits do not`() {
        val practiced = list.words.fold(data) { d, w -> d.recordAnswer(child, w, w.text, true, 1) }
        val edited = practiced.saveList(
            list.copy(words = listOf(Word("a", "cat", sentence = "The cat sat."), Word("b", "dogs"))),
        )
        assertEquals(setOf("a"), edited.progress.keys)
        assertEquals("dogs", edited.list("l")!!.words[1].text)
    }

    @Test fun `deleting a child removes their lists and progress`() {
        val gone = data.recordAnswer(child, list.words[0], "cat", true, 1).deleteChild("c")
        assertEquals(AppData(), gone)
    }

    @Test fun `data survives a save and load`() {
        val file = DataFile(File(folder.root, "data.json"))
        assertEquals(AppData(), file.load())
        file.save(data)
        file.save(data.recordAnswer(child, list.words[0], "cat", true, 1))
        assertEquals(1, file.load().child("c")!!.stars)
    }

    @Test fun `an unreadable file is set aside`() {
        val raw = File(folder.root, "data.json").apply { writeText("{broken") }
        assertEquals(AppData(), DataFile(raw).load())
        assertTrue(File(folder.root, "data.json.unreadable").exists())
        assertNull(AppData().child("c"))
    }
}
