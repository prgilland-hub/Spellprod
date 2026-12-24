package com.spellingpractice.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZonedDateTime

class StreakTest {
    private fun practice(vararg days: Long) = days.fold(Streak()) { s, d -> s.afterPractice(d) }
    private val week = practice(1, 2, 3, 4, 5, 6, 7)

    @Test fun `days in a row add up and a second round the same day doesn't`() {
        assertEquals(3, practice(1, 2, 2, 3).days)
        assertEquals(0, Streak().current(5))
    }

    @Test fun `a streak lasts through today and ends after a missed day`() {
        assertEquals(3, practice(1, 2, 3).current(4))
        assertEquals(0, practice(1, 2, 3).current(5))
        val restarted = practice(1, 2, 3, 5)
        assertEquals(1, restarted.days)
        assertEquals(3, restarted.best)
    }

    @Test fun `a week earns a saver that covers one missed day`() {
        assertEquals(1, week.savers)
        assertEquals(7, week.current(9))
        assertEquals(0, week.current(10))
        val saved = week.afterPractice(9)
        assertEquals(8, saved.days)
        assertEquals(0, saved.savers)
        assertEquals(1, week.afterPractice(10).days)
    }

    @Test fun `savers are capped and an earlier date changes nothing`() {
        assertEquals(MAX_SAVERS, practice(*(1L..28L).toList().toLongArray()).savers)
        assertEquals(week, week.afterPractice(3))
    }

    @Test fun `the reminder comes later today or tomorrow`() {
        val reminder = Reminder(true, 17, 30)
        val before = ZonedDateTime.parse("2026-12-24T17:29:00-05:00[America/New_York]")
        assertEquals(24, nextReminder(before, reminder).dayOfMonth)
        assertEquals(25, nextReminder(before.plusMinutes(1), reminder).dayOfMonth)
        // Clocks go forward on this night, and the reminder still comes at 17:30.
        val spring = ZonedDateTime.parse("2027-03-13T18:00:00-05:00[America/New_York]")
        assertEquals("2027-03-14T17:30-04:00[America/New_York]", nextReminder(spring, reminder).toString())
    }

    @Test fun `the reminder names only children who still need to practice`() {
        fun child(id: String, streak: Streak = Streak()) = Child(id, id, streak = streak)
        fun data(vararg children: Child) =
            AppData(children.toList(), children.map { WordList("l" + it.id, it.id, "x", 1, listOf(Word("w", "cat"))) })
        val sam = child("Sam", practice(1, 2, 3))
        assertEquals("Keep Sam's 3-day streak going.", reminderText(data(sam), 4))
        assertEquals("Sam hasn't practiced yet today.", reminderText(data(sam), 9))
        assertEquals("Sam (3-day streak) and Riley haven't practiced yet today.", reminderText(data(child("Riley"), sam), 4))
        assertNull(reminderText(data(sam), 3))
        assertNull(reminderText(AppData(listOf(sam)), 4))
    }
}
