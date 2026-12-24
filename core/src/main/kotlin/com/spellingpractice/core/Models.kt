package com.spellingpractice.core

import kotlinx.serialization.Serializable
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString()

/** How much of the word the child is shown, easiest first. */
@Serializable
enum class Level {
    ONE_MISSING,
    SEVERAL_MISSING,
    FIRST_LETTER,
    AUDIO_ONLY;

    fun next(): Level = entries.getOrElse(ordinal + 1) { this }
    fun previous(): Level = entries.getOrElse(ordinal - 1) { this }
}

@Serializable
data class Word(
    val id: String,
    val text: String,
    /** Optional sentence read after the word, so "their" and "there" can be told apart. */
    val sentence: String = "",
    /** File name of a parent's recording, used instead of the device voice. */
    val recording: String? = null,
)

@Serializable
data class WordList(
    val id: String,
    val childId: String,
    val name: String,
    val createdAt: Long,
    val words: List<Word>,
)

@Serializable
data class Progress(
    val level: Level,
    val streak: Int = 0,
    val mastered: Boolean = false,
    val attempts: Int = 0,
    val misses: Int = 0,
    val lastWrongAnswer: String? = null,
    val lastPracticedAt: Long = 0,
)

@Serializable
enum class KeyboardChoice { LARGE_LETTERS, DEVICE }

@Serializable
data class Child(
    val id: String,
    val name: String,
    val color: Int = 0,
    val startLevel: Level = Level.ONE_MISSING,
    val keyboard: KeyboardChoice = KeyboardChoice.LARGE_LETTERS,
    val stars: Int = 0,
    val streak: Streak = Streak(),
)

@Serializable
enum class Theme { RAINBOW, CLASSIC }

@Serializable
data class AppData(
    val children: List<Child> = emptyList(),
    val lists: List<WordList> = emptyList(),
    /** Keyed by word id. */
    val progress: Map<String, Progress> = emptyMap(),
    val theme: Theme = Theme.RAINBOW,
    val sounds: Boolean = true,
    val reminder: Reminder = Reminder(),
) {
    fun child(id: String): Child? = children.find { it.id == id }

    fun list(id: String): WordList? = lists.find { it.id == id }

    fun listsFor(childId: String): List<WordList> =
        lists.filter { it.childId == childId }.sortedByDescending { it.createdAt }

    fun progressOf(word: Word, child: Child): Progress =
        progress[word.id] ?: Progress(level = child.startLevel)

    fun masteredCount(list: WordList): Int = list.words.count { progress[it.id]?.mastered == true }

    /** Words the child has missed, most-missed first. */
    fun missedWords(childId: String): List<Pair<Word, Progress>> =
        lists.filter { it.childId == childId }
            .flatMap { it.words }
            .mapNotNull { word -> progress[word.id]?.takeIf { it.misses > 0 }?.let { word to it } }
            .sortedWith(compareByDescending<Pair<Word, Progress>> { it.second.misses }.thenBy { it.first.text.lowercase() })

    fun saveChild(child: Child): AppData =
        if (children.any { it.id == child.id }) {
            copy(children = children.map { if (it.id == child.id) child else it })
        } else {
            copy(children = children + child)
        }

    fun deleteChild(childId: String): AppData =
        copy(
            children = children.filterNot { it.id == childId },
            lists = lists.filterNot { it.childId == childId },
        ).withoutOrphanProgress()

    /** Changing a word's spelling makes it a new word, so its old progress is dropped. */
    fun saveList(list: WordList): AppData {
        val before = list(list.id)?.words.orEmpty().associateBy { it.id }
        val words = list.words.map { word ->
            val old = before[word.id]
            if (old != null && normalizeSpelling(old.text) != normalizeSpelling(word.text)) word.copy(id = newId()) else word
        }
        val saved = list.copy(words = words)
        val updated = if (lists.any { it.id == list.id }) {
            lists.map { if (it.id == list.id) saved else it }
        } else {
            lists + saved
        }
        return copy(lists = updated).withoutOrphanProgress()
    }

    fun deleteList(listId: String): AppData =
        copy(lists = lists.filterNot { it.id == listId }).withoutOrphanProgress()

    fun recordAnswer(child: Child, word: Word, answer: String, correct: Boolean, now: Long): AppData {
        val updated = progressOf(word, child).afterAnswer(correct, answer, now)
        return copy(
            progress = progress + (word.id to updated),
            children = if (correct) {
                children.map { if (it.id == child.id) it.copy(stars = it.stars + 1) else it }
            } else {
                children
            },
        )
    }

    fun finishRound(childId: String, today: Long): AppData =
        copy(children = children.map { if (it.id == childId) it.copy(streak = it.streak.afterPractice(today)) else it })

    private fun withoutOrphanProgress(): AppData {
        val ids = lists.flatMapTo(HashSet()) { list -> list.words.map { it.id } }
        return copy(progress = progress.filterKeys { it in ids })
    }
}
