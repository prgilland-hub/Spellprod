package com.spellingpractice.core

/** A piece of text read from the photo. [likely] is false when it may not be a spelling word. */
data class Candidate(val text: String, val likely: Boolean)

/** One recognised word and where it sits on its line. */
data class Token(val text: String, val left: Int, val right: Int)

/**
 * Splits a recognised line at wide gaps, since side-by-side columns are often read as one line.
 */
fun splitColumns(tokens: List<Token>, lineHeight: Int): List<String> {
    if (tokens.isEmpty()) return emptyList()
    val sorted = tokens.sortedBy { it.left }
    val groups = mutableListOf(mutableListOf(sorted.first()))
    sorted.zipWithNext { previous, next ->
        val wide = next.left - previous.right > lineHeight * 1.2
        // "1." and its word can be set far apart and still belong together.
        if (wide && !NUMBER_ONLY.matches(previous.text)) groups += mutableListOf(next) else groups.last() += next
    }
    return groups.map { group -> group.joinToString(" ") { it.text } }
}

fun parseWordList(lines: List<String>): List<Candidate> {
    val candidates = lines.flatMap { it.split(NEXT_NUMBERED_ITEM) }.mapNotNull(::parseLine)
    val words = candidates.filter { it.likely }.mapTo(HashSet()) { normalizeSpelling(it.text) }
    val seen = HashSet<String>()
    return candidates
        // A heading such as "Name:" must not hide the spelling word "name".
        .filter { it.likely || normalizeSpelling(it.text) !in words }
        .filter { seen.add(normalizeSpelling(it.text)) }
}

private fun parseLine(raw: String): Candidate? {
    val line = raw.replace(LEADING_MARKER, "").trim()
    if (line.none { it.isLetter() }) return null
    if (HEADINGS.any { it.containsMatchIn(line) }) return Candidate(clean(line), likely = false)
    val term = line.split(DEFINITION_SEPARATOR, limit = 2).first()
    val text = clean(term)
    if (text.none { it.isLetter() }) return null
    val likely = text.split(' ').size <= 2 && text.none { it.isDigit() }
    return Candidate(text, likely)
}

private fun clean(text: String): String =
    text.replace(Regex("[\u2018\u2019\u02BC`]"), "'")
        .replace(Regex("[^\\p{L}\\p{M}\\d' -]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim(' ', '-', '\'')

private val NUMBER_ONLY = Regex("[(\\[]?\\d{1,3}[.):\\]]?")
private val NEXT_NUMBERED_ITEM = Regex("\\s+(?=[(\\[]?\\d{1,3}[.):\\]]\\s*\\p{L})")
private val LEADING_MARKER = Regex("^\\s*(?:[(\\[]?\\d{1,3}\\s*[.):\\]]\\s*|\\d{1,3}\\s+|[•●○▪■□☐✓*·_–—-]+\\s*)+")
private val DEFINITION_SEPARATOR = Regex("\\s+[-–—=]\\s+|:\\s+|:$")
private val HEADINGS = listOf(
    Regex("^(name|date|teacher|class|student)\\s*[:_]", RegexOption.IGNORE_CASE),
    Regex("^(week|unit|lesson|grade|list|chapter|test)\\s*(#?\\d+|of\\b)", RegexOption.IGNORE_CASE),
    Regex("\\b(spelling|vocabulary|sight|challenge|bonus|review)\\s+(words?|lists?|test)\\b", RegexOption.IGNORE_CASE),
)
