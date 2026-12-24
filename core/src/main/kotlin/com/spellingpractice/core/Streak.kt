package com.spellingpractice.core

import kotlinx.serialization.Serializable
import java.time.LocalTime
import java.time.ZonedDateTime

/** A streak saver is earned for every this many days in a row. */
const val DAYS_PER_SAVER = 7

/** The most streak savers a child can hold. */
const val MAX_SAVERS = 2

private const val DAYS_REMEMBERED = 14

/** Days in a row with at least one finished round. Days are counted from 1970, as in [java.time.LocalDate.toEpochDay]. */
@Serializable
data class Streak(
    val days: Int = 0,
    val best: Int = 0,
    /** Each one covers a missed day, so one busy evening doesn't end a long streak. */
    val savers: Int = 0,
    /** The most recent days practiced, oldest first. */
    val recentDays: List<Long> = emptyList(),
) {
    private val lastDay: Long? get() = recentDays.lastOrNull()

    fun practicedOn(day: Long): Boolean = day in recentDays

    /** The streak as it stands on [today], which is 0 once more days were missed than savers can cover. */
    fun current(today: Long): Int = if (missedBefore(today) <= savers) days else 0

    fun afterPractice(today: Long): Streak {
        val last = lastDay
        // The second check covers a tablet whose clock was moved back.
        if (last != null && today <= last) return this
        val missed = missedBefore(today)
        val kept = last != null && missed <= savers
        val newDays = if (kept) days + 1 else 1
        val left = if (kept) savers - missed else savers
        val earned = if (newDays % DAYS_PER_SAVER == 0) 1 else 0
        return Streak(
            days = newDays,
            best = maxOf(best, newDays),
            savers = minOf(left + earned, MAX_SAVERS),
            recentDays = (recentDays + today).takeLast(DAYS_REMEMBERED),
        )
    }

    private fun missedBefore(today: Long): Int = lastDay?.let { (today - it - 1).coerceIn(0, 10_000).toInt() } ?: 0
}

@Serializable
data class Reminder(val enabled: Boolean = false, val hour: Int = 17, val minute: Int = 0)

fun nextReminder(now: ZonedDateTime, reminder: Reminder): ZonedDateTime {
    val today = now.with(LocalTime.of(reminder.hour, reminder.minute))
    return if (today.isAfter(now)) today else now.plusDays(1).with(LocalTime.of(reminder.hour, reminder.minute))
}

/** What the daily reminder says, or null when everyone with words has practiced. */
fun reminderText(data: AppData, today: Long): String? {
    val waiting = data.children
        .filter { child -> !child.streak.practicedOn(today) && data.lists.any { it.childId == child.id } }
        .sortedByDescending { it.streak.current(today) }
    if (waiting.isEmpty()) return null
    val first = waiting.first()
    val streak = first.streak.current(today)
    if (waiting.size == 1) {
        return if (streak > 0) "Keep ${first.name}'s $streak-day streak going." else "${first.name} hasn't practiced yet today."
    }
    val names = waiting.map { child ->
        child.streak.current(today).let { if (it > 0) "${child.name} ($it-day streak)" else child.name }
    }
    return names.dropLast(1).joinToString(", ") + " and " + names.last() + " haven't practiced yet today."
}
