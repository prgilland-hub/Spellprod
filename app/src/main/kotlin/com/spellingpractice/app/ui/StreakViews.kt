package com.spellingpractice.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.spellingpractice.app.R
import com.spellingpractice.core.Streak
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun FlameIcon(lit: Boolean, modifier: Modifier = Modifier) {
    Surface(color = LocalLook.current.badge, contentColor = if (lit) Flame else LocalLook.current.chalkFaint, shape = CircleShape, modifier = modifier) {
        AppIcon(R.drawable.ic_flame, null, Modifier.padding(4.dp).size(20.dp))
    }
}

@Composable
fun StreakCount(streak: Streak, today: Long, color: Color) {
    val days = streak.current(today)
    if (days == 0) return
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FlameIcon(lit = streak.practicedOn(today))
        Text("$days-day streak", color = color, style = MaterialTheme.typography.titleMedium)
    }
}

/** The streak, the last seven days, and what to do today to keep it. */
@Composable
fun StreakCard(streak: Streak, today: Long) {
    val days = streak.current(today)
    val done = streak.practicedOn(today)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FlameIcon(lit = done)
                Column(Modifier.weight(1f)) {
                    Text(
                        if (days == 0) "Start a streak today" else "$days-day streak",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        when {
                            done -> "You practiced today. Come back tomorrow to keep it going."
                            days == 0 -> "Finish one round every day to build it."
                            else -> "Finish one round today to keep it going."
                        },
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                if (streak.best > days) Text("Best: ${streak.best}", style = MaterialTheme.typography.titleMedium)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                for (day in today - 6..today) Day(day, streak.practicedOn(day), day == today)
            }
            if (days > 0 && streak.savers > 0) {
                Text(
                    if (streak.savers == 1) "You have 1 streak saver. It covers a day you miss."
                    else "You have ${streak.savers} streak savers. Each one covers a day you miss.",
                )
            }
        }
    }
}

@Composable
private fun Day(day: Long, practiced: Boolean, isToday: Boolean) {
    val weekday = LocalDate.ofEpochDay(day).dayOfWeek
    val description = weekday.getDisplayName(TextStyle.FULL, Locale.US) + if (practiced) ", practiced" else ", not practiced"
    Column(
        Modifier.clearAndSetSemantics { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            if (isToday) "Today" else weekday.getDisplayName(TextStyle.SHORT, Locale.US),
            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (practiced) {
            FlameIcon(lit = true)
        } else {
            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = CircleShape) { Box(Modifier.size(28.dp)) }
        }
    }
}
