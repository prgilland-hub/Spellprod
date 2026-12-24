package com.spellingpractice.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spellingpractice.app.AppViewModel
import com.spellingpractice.app.R
import com.spellingpractice.app.VoiceState
import com.spellingpractice.core.Child
import com.spellingpractice.core.KeyboardChoice
import com.spellingpractice.core.Level
import com.spellingpractice.core.PracticeRound
import com.spellingpractice.core.Word
import com.spellingpractice.core.WordList
import com.spellingpractice.core.blanksFor
import com.spellingpractice.core.extraKeys
import com.spellingpractice.core.fillBlanks
import com.spellingpractice.core.isCorrectSpelling
import com.spellingpractice.core.missedPositions
import kotlinx.coroutines.delay

@Composable
fun PracticeScreen(viewModel: AppViewModel, child: Child, list: WordList, onBack: () -> Unit) {
    var roundNumber by remember { mutableIntStateOf(0) }
    val round = remember(roundNumber) {
        PracticeRound(list.words, { viewModel.data.progressOf(it, child) })
    }
    var answered by remember(roundNumber) { mutableIntStateOf(0) }
    val starsBefore = remember(roundNumber) { child.stars }
    val masteredBefore = remember(roundNumber) { viewModel.data.masteredCount(list) }
    val word = remember(round, answered) { round.current }

    DisposableEffect(Unit) { onDispose { viewModel.speaker.stop() } }
    LaunchedEffect(round, word == null) {
        if (word == null) {
            viewModel.finishRound(child.id)
            if (viewModel.data.sounds) viewModel.sounds.applause()
        }
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
        TopBar(list.name, onBack) {
            if (word != null) {
                Text("${answered + 1} of ${round.total}", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.width(20.dp))
            }
            StarCount(child.stars, MaterialTheme.colorScheme.onBackground)
        }
        if (word == null) {
            RoundSummary(
                stars = child.stars - starsBefore,
                mastered = (viewModel.data.masteredCount(list) - masteredBefore).coerceAtLeast(0),
                allMastered = viewModel.data.masteredCount(list) == list.words.size,
                streak = child.streak.current(viewModel.today),
                onAgain = { roundNumber++ },
                onDone = onBack,
            )
        } else {
            key(roundNumber, answered) {
                Question(
                    viewModel, child, word,
                    extraKeys = remember(list) { extraKeys(list.words) },
                    onNext = { correct ->
                        round.answer(correct)
                        answered = round.answered
                    },
                )
            }
        }
    }
}

/** [answer] is empty when the child asked to be shown the word. */
private class Result(val correct: Boolean, val answer: String, val missed: Set<Int>)

@Composable
private fun Question(viewModel: AppViewModel, child: Child, word: Word, extraKeys: List<Char>, onNext: (Boolean) -> Unit) {
    val speaker = viewModel.speaker
    val wordLevel = remember { viewModel.data.progressOf(word, child).level }
    // Without any way to hear the word, a child can't be asked to spell it from sound alone.
    val silent = speaker.voice == VoiceState.UNAVAILABLE && !speaker.canSay(word)
    val level = if (silent) minOf(wordLevel, Level.FIRST_LETTER) else wordLevel
    val blanks = remember(level) { blanksFor(word.text, level) }
    var typed by remember(level) { mutableStateOf("") }
    var result by remember { mutableStateOf<Result?>(null) }

    val maxLength = if (level == Level.AUDIO_ONLY) 40 else blanks.size
    val complete = if (level == Level.AUDIO_ONLY) typed.isNotBlank() else typed.length == blanks.size

    fun type(text: String) {
        if (result != null) return
        typed = (if (level == Level.AUDIO_ONLY) text else text.filter { it.isLetterOrDigit() }).take(maxLength)
    }

    fun finish(correct: Boolean, answer: String, missed: Set<Int>) {
        if (result != null) return
        result = Result(correct, answer, missed)
        // An easier question than the word's own level can't count toward mastering it.
        if (level == wordLevel || !correct) {
            viewModel.update { it.recordAnswer(child, word, answer, correct, System.currentTimeMillis()) }
        }
        if (!correct) speaker.say(word.copy(sentence = "")) else if (viewModel.data.sounds) viewModel.sounds.chime()
    }

    fun submit() {
        val answer = if (level == Level.AUDIO_ONLY) typed.trim() else fillBlanks(word.text, blanks, typed)
        finish(isCorrectSpelling(word.text, answer), answer, missedPositions(word.text, answer))
    }

    fun showMe() = finish(correct = false, answer = "", missed = blanks.toSet())

    LaunchedEffect(speaker.voice) { if (result == null && speaker.canSay(word)) speaker.say(word) }
    LaunchedEffect(result) {
        if (result?.correct == true) {
            delay(1300)
            onNext(true)
        }
    }

    val shown = result
    val useDeviceKeyboard = child.keyboard == KeyboardChoice.DEVICE
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 960.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (silent) {
                Text(
                    "This tablet has no English voice, so words can't be read aloud. A grown-up can add one in the " +
                        "tablet's text-to-speech settings, or record the words.",
                    color = MaterialTheme.colorScheme.error,
                )
            }
            val board = @Composable {
                BoardPanel(level, onSay = { speaker.say(word) }, canSay = speaker.canSay(word)) {
                    when {
                        shown == null && level == Level.AUDIO_ONLY -> TypedLetters(typed)
                        shown == null -> BlankedWord(word.text, blanks, typed)
                        else -> CorrectWord(word.text, shown.missed)
                    }
                }
            }
            if (useDeviceKeyboard && shown == null) {
                DeviceKeyboardInput(typed, ::type, onDone = { if (complete) submit() }, board)
            } else {
                board()
            }

            when {
                shown == null -> {
                    if (!useDeviceKeyboard) {
                        LetterKeys(
                            extraKeys = if (level == Level.AUDIO_ONLY) extraKeys else extraKeys.filter { it.isLetterOrDigit() },
                            onKey = { type(typed + it) },
                            onBackspace = { type(typed.dropLast(1)) },
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = ::showMe) { Text("Show me", fontSize = 18.sp) }
                        Button(
                            onClick = ::submit,
                            enabled = complete,
                            modifier = Modifier.width(220.dp).height(60.dp),
                        ) { Text("Check", fontSize = 22.sp) }
                    }
                }
                shown.correct -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StarIcon()
                    Text("That's right!", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                }
                else -> {
                    Text(
                        if (shown.answer.isEmpty()) "Look at how it's spelled. You'll see it again soon."
                        else "You spelled it \u201C${shown.answer}\u201D. You'll see it again soon.",
                        fontSize = 20.sp,
                    )
                    Button(onClick = { onNext(false) }, modifier = Modifier.width(220.dp).height(60.dp)) {
                        Text("Next", fontSize = 22.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun BoardPanel(level: Level, onSay: () -> Unit, canSay: Boolean, word: @Composable () -> Unit) {
    Surface(color = LocalLook.current.board, contentColor = Chalk, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Level ${level.ordinal + 1} of ${Level.entries.size}",
                    color = LocalLook.current.chalkFaint,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = onSay,
                    enabled = canSay,
                    colors = ButtonDefaults.buttonColors(containerColor = Chalk, contentColor = LocalLook.current.board),
                    modifier = Modifier.heightIn(min = 52.dp),
                ) {
                    AppIcon(R.drawable.ic_volume, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Hear it", fontSize = 18.sp)
                }
            }
            Box(Modifier.fillMaxWidth().heightIn(min = 96.dp), contentAlignment = Alignment.Center) { word() }
        }
    }
}

/** Letters that shrink to keep a long word on one line. */
@Composable
private fun LetterRow(count: Int, description: String, letter: @Composable (index: Int, width: Dp) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val width = (maxWidth / count.coerceAtLeast(1)).coerceAtMost(60.dp)
        Row(Modifier.clearAndSetSemantics { contentDescription = description }) {
            repeat(count) { letter(it, width) }
        }
    }
}

@Composable
private fun Letter(text: String, width: Dp, color: Color = Chalk, underline: Color? = null) {
    Column(Modifier.width(width).padding(horizontal = width * 0.06f), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text,
            color = color,
            fontSize = (width.value * 0.85f).sp,
            lineHeight = (width.value * 1.15f).sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
        )
        Surface(color = underline ?: Color.Transparent, modifier = Modifier.fillMaxWidth().height(5.dp)) {}
    }
}

@Composable
private fun BlankedWord(word: String, blanks: List<Int>, typed: String) {
    val description = word.indices.joinToString(", ") { i ->
        val blank = blanks.indexOf(i)
        if (blank < 0) word[i].toString() else typed.getOrNull(blank)?.toString() ?: "blank"
    }
    LetterRow(word.length, description) { index, width ->
        when (val blank = blanks.indexOf(index)) {
            -1 -> Letter(word[index].toString(), width)
            else -> Letter(
                typed.getOrNull(blank)?.toString() ?: " ",
                width,
                color = if (LocalLook.current.rainbow) rainbowLetter(index / word.length.toFloat()) else StarYellow,
                underline = if (blank == typed.length) StarYellow else LocalLook.current.chalkFaint,
            )
        }
    }
}

@Composable
private fun TypedLetters(typed: String) {
    if (typed.isEmpty()) {
        Text("Listen, then spell the word", color = LocalLook.current.chalkFaint, fontSize = 24.sp)
        return
    }
    LetterRow(typed.length + 1, typed) { index, width ->
        Letter(typed.getOrNull(index)?.toString() ?: " ", width, underline = if (index == typed.length) StarYellow else null)
    }
}

@Composable
private fun CorrectWord(word: String, missed: Set<Int>) {
    LetterRow(word.length, word) { index, width ->
        val wrong = index in missed
        val color = when {
            wrong -> Correction
            // A word spelled right turns into a rainbow.
            missed.isEmpty() && LocalLook.current.rainbow -> rainbowLetter(index / word.length.toFloat())
            else -> Chalk
        }
        Letter(word[index].toString(), width, color = color, underline = Correction.takeIf { wrong })
    }
}

/**
 * Types with the tablet's own keyboard. The password type is what stops keyboards from offering
 * suggestions, which would show the child the answer. The text itself is still visible.
 */
@Composable
private fun DeviceKeyboardInput(typed: String, onType: (String) -> Unit, onDone: () -> Unit, board: @Composable () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    BasicTextField(
        value = typed,
        onValueChange = onType,
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = "Type your answer" },
        decorationBox = { field ->
            Box {
                board()
                Box(Modifier.size(1.dp).alpha(0f)) { field() }
            }
        },
    )
}

private val KeyRows = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")

@Composable
private fun LetterKeys(extraKeys: List<Char>, onKey: (Char) -> Unit, onBackspace: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val keyWidth = (maxWidth / 10).coerceAtMost(84.dp)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            KeyRows.forEachIndexed { index, row ->
                Row {
                    row.forEachIndexed { i, c -> Key(keyWidth, onClick = { onKey(c) }, color = keyColor(i / 9f)) { Text(c.toString(), fontSize = 28.sp) } }
                    if (index == KeyRows.lastIndex) {
                        Key(keyWidth * 1.5f, onBackspace) { AppIcon(R.drawable.ic_backspace, "Delete letter") }
                    }
                }
            }
            if (extraKeys.isNotEmpty()) {
                Row {
                    for (c in extraKeys) {
                        val isSpace = c == ' '
                        Key(if (isSpace) keyWidth * 3 else keyWidth, onClick = { onKey(c) }) {
                            Text(if (isSpace) "space" else c.toString(), fontSize = if (isSpace) 20.sp else 28.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun keyColor(position: Float): Color = if (LocalLook.current.rainbow) rainbowKey(position) else Color.White

@Composable
private fun Key(width: Dp, onClick: () -> Unit, color: Color = Color.White, content: @Composable () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = color,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant),
        shadowElevation = 1.dp,
        modifier = Modifier.width(width).height(60.dp).padding(horizontal = 3.dp),
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
private fun RoundSummary(
    stars: Int,
    mastered: Int,
    allMastered: Boolean,
    streak: Int,
    onAgain: () -> Unit,
    onDone: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
    ) {
        Text(
            if (allMastered) "You know every word!" else "Round finished!",
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
        )
        Text(
            when (stars) {
                0 -> "Keep going. These words get easier with practice."
                1 -> "You earned 1 star."
                else -> "You earned $stars stars."
            },
            style = MaterialTheme.typography.titleLarge,
        )
        if (mastered > 0) {
            Text(
                if (mastered == 1) "You mastered 1 new word." else "You mastered $mastered new words.",
                style = MaterialTheme.typography.titleLarge,
            )
        }
        if (streak > 0) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FlameIcon(lit = true)
                Text(
                    if (streak == 1) "Day 1 of your streak. Come back tomorrow!" else "$streak-day streak. Come back tomorrow!",
                    style = MaterialTheme.typography.titleLarge,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            OutlinedButton(onClick = onDone, modifier = Modifier.height(60.dp)) { Text("Finish", fontSize = 20.sp) }
            Button(onClick = onAgain, modifier = Modifier.height(60.dp)) { Text("Practice again", fontSize = 20.sp) }
        }
    }
}
