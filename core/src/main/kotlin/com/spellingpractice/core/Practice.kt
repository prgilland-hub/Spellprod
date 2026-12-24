package com.spellingpractice.core

import java.text.Normalizer
import kotlin.random.Random

/** Correct answers in a row needed to move a word up a level. */
const val CORRECT_TO_LEVEL_UP = 2

/** Questions in one practice round, before any retries. */
const val QUESTIONS_PER_ROUND = 10

/** How many times a missed word can come back within one round. */
const val MAX_RETRIES_PER_WORD = 2

fun Progress.afterAnswer(correct: Boolean, answer: String, now: Long): Progress {
    val counted = copy(attempts = attempts + 1, lastPracticedAt = now)
    if (!correct) {
        return counted.copy(
            level = level.previous(),
            streak = 0,
            mastered = false,
            misses = misses + 1,
            lastWrongAnswer = answer.ifBlank { lastWrongAnswer },
        )
    }
    val newStreak = streak + 1
    return when {
        newStreak < CORRECT_TO_LEVEL_UP -> counted.copy(streak = newStreak)
        level == Level.AUDIO_ONLY -> counted.copy(streak = newStreak, mastered = true)
        else -> counted.copy(level = level.next(), streak = 0)
    }
}

/** Ignores capitals and typographic differences that a child can't be expected to type. */
fun normalizeSpelling(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFC)
        .replace(Regex("[\u2018\u2019\u02BC`]"), "'")
        .replace(Regex("[\u2010-\u2014]"), "-")
        .trim()
        .replace(Regex("\\s+"), " ")
        .lowercase()

fun isCorrectSpelling(word: String, answer: String): Boolean =
    normalizeSpelling(word) == normalizeSpelling(answer)

/** Positions the child has to fill in. Apostrophes, hyphens and spaces are always shown. */
fun blanksFor(word: String, level: Level, random: Random = Random.Default): List<Int> {
    val letters = word.indices.filter { word[it].isLetterOrDigit() }
    if (letters.size <= 1) return letters
    val afterFirst = letters.drop(1)
    return when (level) {
        Level.ONE_MISSING -> {
            val tricky = afterFirst.filter { isTricky(word, it) }
            listOf((afterFirst + tricky).random(random))
        }
        Level.SEVERAL_MISSING -> {
            val count = ((letters.size + 1) / 2).coerceIn(minOf(2, afterFirst.size), afterFirst.size)
            afterFirst.shuffled(random).take(count).sorted()
        }
        Level.FIRST_LETTER -> afterFirst
        Level.AUDIO_ONLY -> letters
    }
}

/** Vowels and doubled letters are where most spelling mistakes happen. */
private fun isTricky(word: String, index: Int): Boolean {
    val c = word[index].lowercaseChar()
    return c in "aeiouy" ||
        word.getOrNull(index - 1)?.lowercaseChar() == c ||
        word.getOrNull(index + 1)?.lowercaseChar() == c
}

/** Puts the typed letters into the blanks. Blanks not reached yet are left out. */
fun fillBlanks(word: String, blanks: List<Int>, typed: String): String = buildString {
    word.forEachIndexed { index, c ->
        val blank = blanks.indexOf(index)
        if (blank < 0) append(c) else typed.getOrNull(blank)?.let { append(it) }
    }
}

/** Positions in [word] the child got wrong or left out, for highlighting the correction. */
fun missedPositions(word: String, answer: String): Set<Int> {
    val a = word.lowercase().takeIf { it.length == word.length } ?: word
    val b = normalizeSpelling(answer)
    val lengths = Array(a.length + 1) { IntArray(b.length + 1) }
    for (i in a.indices.reversed()) {
        for (j in b.indices.reversed()) {
            lengths[i][j] = if (a[i] == b[j]) lengths[i + 1][j + 1] + 1 else maxOf(lengths[i + 1][j], lengths[i][j + 1])
        }
    }
    val missed = a.indices.toMutableSet()
    var i = 0
    var j = 0
    while (i < a.length && j < b.length) {
        when {
            a[i] == b[j] -> { missed -= i; i++; j++ }
            lengths[i + 1][j] >= lengths[i][j + 1] -> i++
            else -> j++
        }
    }
    return missed
}

/** Characters beyond a to z that a list needs on the on-screen keyboard. */
fun extraKeys(words: List<Word>): List<Char> =
    words.flatMap { normalizeSpelling(it.text).toList() }.filter { it !in 'a'..'z' }.distinct().sorted()

/** One round of practice. Missed words come back a few questions later. */
class PracticeRound(
    words: List<Word>,
    progressOf: (Word) -> Progress,
    random: Random = Random.Default,
) {
    private val queue = ArrayDeque<Word>()
    private val retries = HashMap<String, Int>()

    var answered = 0
        private set

    val current: Word? get() = queue.firstOrNull()
    val total: Int get() = answered + queue.size

    init {
        val unmastered = words.filterNot { progressOf(it).mastered }
        val pool = unmastered.ifEmpty { words }
            .shuffled(random)
            .sortedBy { progressOf(it).lastPracticedAt }
            .take(QUESTIONS_PER_ROUND)
        if (pool.isNotEmpty()) {
            // Short lists go round more than once, in the same order so a word never repeats back to back.
            val questions = if (pool.size == 1) CORRECT_TO_LEVEL_UP else QUESTIONS_PER_ROUND
            repeat(questions) { queue += pool[it % pool.size] }
        }
    }

    fun answer(correct: Boolean) {
        val word = queue.removeFirst()
        answered++
        if (correct) return
        val used = retries.getOrDefault(word.id, 0)
        if (used < MAX_RETRIES_PER_WORD) {
            retries[word.id] = used + 1
            queue.add(minOf(2, queue.size), word)
        }
    }
}
