package com.spellingpractice.core

import org.junit.Assert.assertEquals
import org.junit.Test

class WordListParserTest {
    private fun likely(vararg lines: String) = parseWordList(lines.toList()).filter { it.likely }.map { it.text }
    private fun unsure(vararg lines: String) = parseWordList(lines.toList()).filterNot { it.likely }.map { it.text }

    @Test fun `numbers and bullets are removed`() {
        assertEquals(
            listOf("because", "friend", "said", "they", "don't", "well-known"),
            likely("1. because", "2) friend", "3 said", "• they", "- don\u2019t", "6.well-known"),
        )
    }

    @Test fun `two numbered columns on one line are split`() {
        assertEquals(listOf("cat", "dog", "ice cream"), likely("1. cat  6. dog", "2. ice cream"))
    }

    @Test fun `definitions are dropped`() {
        assertEquals(listOf("enormous", "tiny"), likely("enormous - very big", "2. tiny: very small"))
    }

    @Test fun `headings and sentences are kept but not ticked`() {
        val lines = arrayOf("Name: ______", "Week 12", "Spelling Words", "Please practice these every night", "3. week", "4. name")
        assertEquals(listOf("week", "name"), likely(*lines))
        assertEquals(listOf("Week 12", "Spelling Words", "Please practice these every night"), unsure(*lines))
    }

    @Test fun `misread digits are flagged and repeats and noise removed`() {
        assertEquals(listOf("sch00l"), unsure("sch00l"))
        assertEquals(listOf("Said"), likely("Said", "said", "12", "---"))
    }

    @Test fun `wide gaps split columns but numbers stay with their word`() {
        val tokens = listOf(Token("1.", 0, 20), Token("cat", 80, 130), Token("ice", 300, 340), Token("cream", 350, 420))
        assertEquals(listOf("1. cat", "ice cream"), splitColumns(tokens, 30))
    }
}
