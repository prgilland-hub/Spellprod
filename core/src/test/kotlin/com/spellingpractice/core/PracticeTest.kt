package com.spellingpractice.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PracticeTest {
    private val start = Progress(Level.ONE_MISSING)
    private fun Progress.right() = afterAnswer(true, "", 1)
    private fun Progress.wrong() = afterAnswer(false, "x", 1)
    private fun words(n: Int) = (1..n).map { Word("w$it", "word$it") }

    @Test fun `a word climbs a level every two correct answers until mastered`() {
        var p = start
        val seen = (1..8).map { p = p.right(); p.level to p.mastered }
        assertEquals(
            listOf(
                Level.ONE_MISSING, Level.SEVERAL_MISSING, Level.SEVERAL_MISSING, Level.FIRST_LETTER,
                Level.FIRST_LETTER, Level.AUDIO_ONLY, Level.AUDIO_ONLY, Level.AUDIO_ONLY,
            ),
            seen.map { it.first },
        )
        assertEquals(List(7) { false } + true, seen.map { it.second })
    }

    @Test fun `a miss drops one level, clears the streak and mastery, and stops at the easiest`() {
        val mastered = Progress(Level.AUDIO_ONLY, streak = 2, mastered = true).wrong()
        assertEquals(Level.FIRST_LETTER, mastered.level)
        assertFalse(mastered.mastered)
        assertEquals(1, mastered.misses)
        assertEquals("x", mastered.lastWrongAnswer)
        assertEquals(Level.ONE_MISSING, start.right().wrong().level)
        assertEquals(0, start.right().wrong().streak)
    }

    @Test fun `each level hides more of the word`() {
        repeat(200) { seed ->
            val r = Random(seed)
            assertEquals(1, blanksFor("because", Level.ONE_MISSING, r).size)
            val several = blanksFor("because", Level.SEVERAL_MISSING, r)
            assertEquals(4, several.size)
            assertEquals(several.sorted(), several)
            assertFalse(0 in several)
            assertEquals((1..6).toList(), blanksFor("because", Level.FIRST_LETTER, r))
        }
    }

    @Test fun `short words and punctuation are handled`() {
        for (level in Level.entries) {
            assertEquals(listOf(0), blanksFor("I", level))
            assertTrue(blanksFor("to", level).isNotEmpty())
            assertFalse(3 in blanksFor("don't", level))
            assertFalse(3 in blanksFor("ice cream", level))
        }
    }

    @Test fun `typed letters go into the blanks`() {
        assertEquals("because", fillBlanks("because", listOf(1, 4), "eu"))
        assertEquals("don't", fillBlanks("don't", listOf(1, 2, 4), "ont"))
    }

    @Test fun `grading ignores capitals and curly apostrophes but not spelling`() {
        assertTrue(isCorrectSpelling("Monday", "monday"))
        assertTrue(isCorrectSpelling("don\u2019t", "don't"))
        assertTrue(isCorrectSpelling("ice cream", " ice  cream "))
        assertFalse(isCorrectSpelling("don't", "dont"))
        assertFalse(isCorrectSpelling("because", "becuase"))
    }

    @Test fun `correction points at the letters that were missed`() {
        assertEquals(setOf(2), missedPositions("friend", "frend"))
        assertEquals(1, missedPositions("happy", "hapy").size)
        assertTrue(missedPositions("because", "because").isEmpty())
        assertEquals(setOf(0, 1, 2), missedPositions("cat", ""))
    }

    @Test fun `a round asks ten questions without back to back repeats`() {
        for (n in 2..25) {
            val round = PracticeRound(words(n), { start }, Random(n))
            var last: Word? = null
            while (true) {
                val word = round.current ?: break
                assertNotEquals(last, word)
                last = word
                round.answer(true)
            }
            assertEquals(QUESTIONS_PER_ROUND, round.answered)
        }
    }

    @Test fun `a missed word comes back, but not forever`() {
        val round = PracticeRound(words(12), { start }, Random(1))
        val missed = round.current!!
        round.answer(false)
        round.answer(true)
        round.answer(true)
        assertEquals(missed, round.current)
        val hopeless = PracticeRound(words(1), { start })
        while (hopeless.current != null) hopeless.answer(false)
        assertEquals(2 + MAX_RETRIES_PER_WORD, hopeless.answered)
        assertNull(PracticeRound(emptyList(), { start }).current)
    }

    @Test fun `mastered words are only asked when nothing else is left`() {
        val all = words(12)
        val mastered = Progress(Level.AUDIO_ONLY, mastered = true)
        val round = PracticeRound(all, { if (it.id == "w1") start else mastered })
        assertEquals("w1", round.current!!.id)
        assertEquals(2, round.total)
        assertEquals(QUESTIONS_PER_ROUND, PracticeRound(all, { mastered }).total)
    }

    @Test fun `extra keys cover punctuation and accents in the list`() {
        val list = listOf(Word("1", "don\u2019t"), Word("2", "ice cream"), Word("3", "Caf\u00e9"))
        assertEquals(listOf(' ', '\'', '\u00e9'), extraKeys(list))
    }
}
