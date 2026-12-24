package com.spellingpractice.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.spellingpractice.app.AppUpdater
import com.spellingpractice.core.AppData
import com.spellingpractice.core.Child
import com.spellingpractice.core.KeyboardChoice
import com.spellingpractice.core.Level
import com.spellingpractice.core.Reminder
import com.spellingpractice.core.Theme
import com.spellingpractice.core.newId

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
}

@Composable
fun GrownUpsScreen(
    data: AppData,
    updater: AppUpdater?,
    onTheme: (Theme) -> Unit,
    onSounds: (Boolean) -> Unit,
    onReminder: (Reminder) -> Unit,
    onBack: () -> Unit,
    onChild: (String) -> Unit,
    onAddChild: () -> Unit,
) {
    Page("Grown-ups", onBack) {
        Text("Choose a child to add word lists or see which words they miss.", style = MaterialTheme.typography.bodyLarge)
        for (child in data.children) {
            Card(onClick = { onChild(child.id) }, modifier = Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Surface(color = childColor(child.color), shape = CircleShape, modifier = Modifier.size(28.dp)) {}
                    Text(child.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    val lists = data.listsFor(child.id).size
                    Text(if (lists == 1) "1 list" else "$lists lists", style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        OutlinedButton(onClick = onAddChild) { Text("Add a child") }
        SectionTitle("Theme")
        Choices(Theme.entries, data.theme, {
            when (it) {
                Theme.RAINBOW -> "Rainbow"
                Theme.CLASSIC -> "Classic green"
            }
        }, onTheme)
        SectionTitle("Sounds and reminders")
        SoundAndReminderSettings(data.sounds, data.reminder, onSounds, onReminder)
        SectionTitle("App version")
        VersionAndUpdates(updater)
    }
}

@Composable
fun ChildOverviewScreen(
    data: AppData,
    child: Child,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    onList: (String?) -> Unit,
) {
    Page(child.name, onBack, actions = { TextButton(onClick = onSettings) { Text("Settings") } }) {
        SectionTitle("Word lists")
        for (list in data.listsFor(child.id)) {
            Card(onClick = { onList(list.id) }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(list.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${data.masteredCount(list)} of ${list.words.size} words mastered")
                }
            }
        }
        Button(onClick = { onList(null) }) { Text("Add a word list") }

        SectionTitle("Words to work on")
        val missed = data.missedWords(child.id)
        if (missed.isEmpty()) {
            Text("Words ${child.name} misses will show up here.", style = MaterialTheme.typography.bodyLarge)
        } else {
            Card(Modifier.fillMaxWidth()) {
                missed.forEachIndexed { index, (word, progress) ->
                    if (index > 0) HorizontalDivider()
                    Row(Modifier.padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(word.text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            progress.lastWrongAnswer?.takeIf { it.isNotBlank() }?.let {
                                Text("Last spelled \u201C$it\u201D", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text(
                            when {
                                progress.mastered -> "Mastered now"
                                else -> "Missed ${progress.misses} of ${progress.attempts}"
                            },
                        )
                    }
                }
            }
        }
    }
}

private val LevelNames = mapOf(
    Level.ONE_MISSING to "One letter missing",
    Level.SEVERAL_MISSING to "Several letters missing",
    Level.FIRST_LETTER to "Only the first letter shown",
    Level.AUDIO_ONLY to "Only hears the word",
)

@Composable
fun ChildSettingsScreen(
    child: Child?,
    nextColor: Int,
    onBack: () -> Unit,
    onSave: (Child) -> Unit,
    onDelete: (String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(child?.name.orEmpty()) }
    var startLevel by rememberSaveable { mutableStateOf(child?.startLevel ?: Level.ONE_MISSING) }
    var keyboard by rememberSaveable { mutableStateOf(child?.keyboard ?: KeyboardChoice.LARGE_LETTERS) }
    var confirmDelete by remember { mutableStateOf(false) }

    Page(if (child == null) "Add a child" else "Settings for ${child.name}", onBack, actions = {
        // Up here so the keyboard can't cover it.
        Button(
            onClick = {
                val base = child ?: Child(newId(), "", color = nextColor)
                onSave(base.copy(name = name.trim(), startLevel = startLevel, keyboard = keyboard))
            },
            enabled = name.isNotBlank(),
        ) { Text("Save") }
    }) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(30) },
            label = { Text("Name") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier.fillMaxWidth(),
        )
        SectionTitle("Where new words start")
        Text("Older children can skip the easier steps. A missed word still drops back a step.")
        Choices(Level.entries, startLevel, { LevelNames.getValue(it) }) { startLevel = it }
        SectionTitle("How answers are typed")
        Choices(KeyboardChoice.entries, keyboard, {
            when (it) {
                KeyboardChoice.LARGE_LETTERS -> "Large letters in the app"
                KeyboardChoice.DEVICE -> "The tablet's own keyboard, without suggestions"
            }
        }) { keyboard = it }
        if (child != null) {
            TextButton(onClick = { confirmDelete = true }) {
                Text("Delete ${child.name}", color = MaterialTheme.colorScheme.error)
            }
        }
    }
    if (confirmDelete && child != null) {
        ConfirmDialog(
            title = "Delete ${child.name}?",
            text = "Their word lists, stars and progress will be deleted from this tablet.",
            confirm = "Delete",
            onConfirm = { onDelete(child.id) },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun <T> Choices(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Column(Modifier.selectableGroup()) {
        for (option in options) {
            Row(
                Modifier.fillMaxWidth()
                    .selectable(selected = option == selected, role = Role.RadioButton) { onSelect(option) }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RadioButton(selected = option == selected, onClick = null)
                Text(label(option), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
