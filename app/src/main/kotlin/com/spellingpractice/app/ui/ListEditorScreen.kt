package com.spellingpractice.app.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.spellingpractice.app.AppViewModel
import com.spellingpractice.app.R
import com.spellingpractice.app.SpellingApplication
import com.spellingpractice.app.readWordList
import com.spellingpractice.core.Word
import com.spellingpractice.core.WordList
import com.spellingpractice.core.newId
import com.spellingpractice.core.normalizeSpelling
import kotlinx.serialization.Serializable
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Serializable
private data class Draft(val list: WordList, val unsure: List<String> = emptyList()) {
    fun add(text: String): Draft {
        val known = list.words.map { normalizeSpelling(it.text) }
        val words = if (normalizeSpelling(text) in known) list.words else list.words + Word(newId(), text)
        return copy(list = list.copy(words = words), unsure = unsure - text)
    }

    fun change(word: Word): Draft =
        copy(list = list.copy(words = list.words.map { if (it.id == word.id) word else it }))

    fun remove(wordId: String): Draft =
        copy(list = list.copy(words = list.words.filterNot { it.id == wordId }))
}

private val DraftSaver = jsonSaver(Draft.serializer())

private fun newList(childId: String) = WordList(
    id = newId(),
    childId = childId,
    name = "Words for " + LocalDate.now().format(DateTimeFormatter.ofPattern("MMMM d")),
    createdAt = System.currentTimeMillis(),
    words = emptyList(),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ListEditorScreen(viewModel: AppViewModel, childId: String, listId: String?, onClose: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as SpellingApplication
    val recorder = viewModel.recorder

    val original by rememberSaveable(stateSaver = DraftSaver) {
        mutableStateOf(Draft(listId?.let(viewModel.data::list) ?: newList(childId)))
    }
    var draft by rememberSaveable(stateSaver = DraftSaver) { mutableStateOf(original) }
    var photoPath by rememberSaveable { mutableStateOf<String?>(null) }
    var micWordId by rememberSaveable { mutableStateOf<String?>(null) }
    var reading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            recorder.stop()
            viewModel.speaker.stop()
        }
    }

    fun read(photo: Uri, onFinished: () -> Unit = {}) {
        reading = true
        message = null
        readWordList(context, photo) { found ->
            reading = false
            onFinished()
            if (found.isNullOrEmpty()) {
                message = "No words found in that photo. Lay the page flat in good light, fill the picture with the list, and try again."
            } else {
                val withWords = found.filter { it.likely }.fold(draft) { d, c -> d.add(c.text) }
                draft = withWords.copy(unsure = (withWords.unsure + found.filterNot { it.likely }.map { it.text }).distinct())
            }
        }
    }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        val file = photoPath?.let(::File)
        photoPath = null
        if (taken && file != null) read(Uri.fromFile(file), onFinished = { file.delete() }) else file?.delete()
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { photo ->
        if (photo != null) read(photo)
    }

    fun takePhoto() {
        val file = File(app.photos, newId() + ".jpg")
        photoPath = file.path
        try {
            camera.launch(FileProvider.getUriForFile(context, "${context.packageName}.photos", file))
        } catch (e: ActivityNotFoundException) {
            photoPath = null
            message = "No camera app was found. You can choose a photo or type the words instead."
        }
    }

    fun startRecording(wordId: String) {
        viewModel.speaker.stop()
        message = if (recorder.start(wordId)) null else "The microphone couldn't be started. Close other apps that use it and try again."
    }

    fun stopRecording() {
        val wordId = recorder.recordingWordId ?: return
        val file = recorder.stop() ?: return
        draft.list.words.find { it.id == wordId }?.let { draft = draft.change(it.copy(recording = file)) }
    }

    val microphone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        val wordId = micWordId
        micWordId = null
        if (allowed && wordId != null) startRecording(wordId)
        if (!allowed) message = "To record words, allow the microphone for Spelling Practice in the tablet's settings."
    }

    fun toggleRecording(wordId: String) {
        val wasRecording = recorder.recordingWordId
        stopRecording()
        if (wasRecording == wordId) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startRecording(wordId)
        } else {
            micWordId = wordId
            microphone.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun close() {
        if (draft == original) onClose() else confirmDiscard = true
    }

    fun save() {
        stopRecording()
        val words = draft.list.words
            .map { it.copy(text = it.text.trim(), sentence = it.sentence.trim()) }
            .filter { word -> word.text.any { it.isLetterOrDigit() } }
            .distinctBy { normalizeSpelling(it.text) }
        val name = draft.list.name.trim().ifEmpty { original.list.name }
        viewModel.update { it.saveList(draft.list.copy(name = name, words = words)) }
        onClose()
    }

    BackHandler { close() }

    val words = draft.list.words
    Page(if (listId == null) "New word list" else "Edit word list", onBack = ::close, actions = {
        Button(onClick = ::save, enabled = words.any { word -> word.text.any { it.isLetterOrDigit() } }) { Text("Save") }
    }) {
        OutlinedTextField(
            value = draft.list.name,
            onValueChange = { draft = draft.copy(list = draft.list.copy(name = it.take(60))) },
            label = { Text("List name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = ::takePhoto, enabled = !reading) { Text("Take a photo") }
            OutlinedButton(
                onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                enabled = !reading,
            ) { Text("Choose a photo") }
            OutlinedButton(onClick = { draft = draft.copy(list = draft.list.copy(words = words + Word(newId(), ""))) }) {
                Text("Type a word")
            }
        }
        if (reading) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(Modifier.size(24.dp))
                Text("Reading the words")
            }
        }
        message?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        if (words.isNotEmpty()) {
            Text(
                "Check each word before saving. A sentence helps with words that sound alike, such as \u201Ctheir\u201D and " +
                    "\u201Cthere\u201D. Record a word if the tablet says it badly.",
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        for (word in words) {
            key(word.id) {
                WordRow(
                    word = word,
                    recording = recorder.recordingWordId == word.id,
                    canPlay = word.text.isNotBlank() && viewModel.speaker.canSay(word),
                    onChange = { draft = draft.change(it) },
                    onRecord = { toggleRecording(word.id) },
                    onPlay = { viewModel.speaker.say(word) },
                    onRemove = {
                        if (recorder.recordingWordId == word.id) recorder.stop()
                        draft = draft.remove(word.id)
                    },
                )
            }
        }

        if (draft.unsure.isNotEmpty()) {
            Text("Also in the photo", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("These didn't look like spelling words. Add any that are.")
            for (text in draft.unsure) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    TextButton(onClick = { draft = draft.add(text) }) { Text("Add") }
                }
            }
        }
        if (listId != null) {
            TextButton(onClick = { confirmDelete = true }) { Text("Delete this list", color = MaterialTheme.colorScheme.error) }
        }
    }

    if (confirmDiscard) {
        ConfirmDialog("Discard your changes?", "This list hasn't been saved.", "Discard", onClose) { confirmDiscard = false }
    }
    if (confirmDelete && listId != null) {
        ConfirmDialog(
            "Delete this list?", "The words and the progress on them will be deleted.", "Delete",
            onConfirm = {
                onClose()
                viewModel.update { it.deleteList(listId) }
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun WordRow(
    word: Word,
    recording: Boolean,
    canPlay: Boolean,
    onChange: (Word) -> Unit,
    onRecord: () -> Unit,
    onPlay: () -> Unit,
    onRemove: () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = word.text,
                    onValueChange = { onChange(word.copy(text = it.take(40))) },
                    label = { Text("Word") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                IconButton(onClick = onPlay, enabled = canPlay && !recording) {
                    AppIcon(R.drawable.ic_volume, "Hear ${word.text}")
                }
                IconButton(onClick = onRecord) {
                    if (recording) AppIcon(R.drawable.ic_stop, "Stop recording") else AppIcon(R.drawable.ic_mic, "Record ${word.text}")
                }
                IconButton(onClick = onRemove) { AppIcon(R.drawable.ic_close, "Remove ${word.text}") }
            }
            OutlinedTextField(
                value = word.sentence,
                onValueChange = { onChange(word.copy(sentence = it.take(200))) },
                label = { Text("Sentence (optional)") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
            when {
                recording -> Text("Recording. Say the word, then tap the square to stop.", color = MaterialTheme.colorScheme.error)
                word.recording != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Uses your recording", Modifier.weight(1f))
                    TextButton(onClick = { onChange(word.copy(recording = null)) }) { Text("Use tablet voice") }
                }
            }
        }
    }
}
