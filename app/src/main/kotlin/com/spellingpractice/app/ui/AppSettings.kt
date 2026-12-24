package com.spellingpractice.app.ui

import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import com.spellingpractice.core.Reminder
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun SoundAndReminderSettings(sounds: Boolean, reminder: Reminder, onSounds: (Boolean) -> Unit, onReminder: (Reminder) -> Unit) {
    val context = LocalContext.current
    val use24Hours = DateFormat.is24HourFormat(context)
    val time = LocalTime.of(reminder.hour, reminder.minute)
        .format(DateTimeFormatter.ofPattern(if (use24Hours) "HH:mm" else "h:mm a"))
    var blocked by remember(reminder.enabled) {
        mutableStateOf(reminder.enabled && !NotificationManagerCompat.from(context).areNotificationsEnabled())
    }

    fun turnOn() {
        blocked = !NotificationManagerCompat.from(context).areNotificationsEnabled()
        if (!blocked) onReminder(reminder.copy(enabled = true))
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { turnOn() }

    Column {
        SwitchRow("Play sounds", "A chime for right answers and applause after a round", sounds, onSounds)
        SwitchRow("Remind us to practice every day", "Skipped once everyone has practiced", reminder.enabled) { on ->
            when {
                !on -> onReminder(reminder.copy(enabled = false))
                Build.VERSION.SDK_INT >= 33 -> permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                else -> turnOn()
            }
        }
        if (blocked) {
            Text(
                "Notifications are off for Spelling Practice. Allow them in the tablet's settings to get reminders.",
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (reminder.enabled) {
            OutlinedButton(onClick = {
                TimePickerDialog(
                    context,
                    { _, hour, minute -> onReminder(reminder.copy(hour = hour, minute = minute)) },
                    reminder.hour, reminder.minute, use24Hours,
                ).show()
            }) { Text("Reminder time: $time") }
        }
    }
}

@Composable
private fun SwitchRow(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}
