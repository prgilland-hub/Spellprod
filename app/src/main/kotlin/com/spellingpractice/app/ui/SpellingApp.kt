package com.spellingpractice.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.spellingpractice.app.AppViewModel
import com.spellingpractice.app.SpellingApplication
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

@Serializable
sealed interface Screen {
    @Serializable data object Home : Screen
    @Serializable data class ChildHome(val childId: String) : Screen
    @Serializable data class Practice(val listId: String) : Screen
    @Serializable data object GrownUps : Screen
    @Serializable data class ChildOverview(val childId: String) : Screen
    @Serializable data class ChildSettings(val childId: String?) : Screen
    @Serializable data class ListEditor(val childId: String, val listId: String?) : Screen
}

/** Keeps a value through the app being closed in the background, such as while the camera is open. */
fun <T> jsonSaver(serializer: KSerializer<T>): Saver<T, String> = Saver(
    save = { Json.encodeToString(serializer, it) },
    restore = { Json.decodeFromString(serializer, it) },
)

private val StackSaver = jsonSaver(ListSerializer(Screen.serializer()))

@Composable
fun SpellingApp(viewModel: AppViewModel) {
    var stack by rememberSaveable(stateSaver = StackSaver) { mutableStateOf(listOf<Screen>(Screen.Home)) }
    val saved = rememberSaveableStateHolder()
    val open = { screen: Screen -> stack = stack + screen }
    fun back(levels: Int = 1) {
        stack.takeLast(levels).forEachIndexed { i, _ -> saved.removeState(stack.size - levels + i) }
        stack = stack.dropLast(levels)
    }

    BackHandler(enabled = stack.size > 1) { back() }

    SideEffect { viewModel.atHome = stack.size == 1 }
    val updater = (LocalContext.current.applicationContext as SpellingApplication).updater

    val rainbow = LocalLook.current.rainbow
    val decoration = when {
        !rainbow -> Modifier
        stack.size == 1 -> Modifier.rainbowStripe(8.dp).rainbowArc()
        else -> Modifier.rainbowStripe(8.dp)
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize().then(decoration))
        val data = viewModel.data
        saved.SaveableStateProvider(stack.lastIndex) {
            when (val screen = stack.last()) {
                Screen.Home -> HomeScreen(
                    data,
                    viewModel.today,
                    updater,
                    onChild = { open(Screen.ChildHome(it)) },
                    onGrownUps = { open(Screen.GrownUps) },
                    onAddChild = { open(Screen.ChildSettings(null)) },
                )
                is Screen.ChildHome -> data.child(screen.childId)?.let { child ->
                    ChildHomeScreen(data, child, viewModel.today, onBack = { back() }, onPractice = { open(Screen.Practice(it)) })
                } ?: GoBack { back() }
                is Screen.Practice -> data.list(screen.listId)?.let { list ->
                    data.child(list.childId)?.let { child -> PracticeScreen(viewModel, child, list, onBack = { back() }) }
                } ?: GoBack { back() }
                Screen.GrownUps -> GrownUpsScreen(
                    data,
                    updater,
                    onTheme = { theme -> viewModel.update { it.copy(theme = theme) } },
                    onSounds = { on -> viewModel.update { it.copy(sounds = on) } },
                    onReminder = viewModel::setReminder,
                    onBack = { back() },
                    onChild = { open(Screen.ChildOverview(it)) },
                    onAddChild = { open(Screen.ChildSettings(null)) },
                )
                is Screen.ChildOverview -> data.child(screen.childId)?.let { child ->
                    ChildOverviewScreen(
                        data, child,
                        onBack = { back() },
                        onSettings = { open(Screen.ChildSettings(child.id)) },
                        onList = { open(Screen.ListEditor(child.id, it)) },
                    )
                } ?: GoBack { back() }
                is Screen.ChildSettings -> ChildSettingsScreen(
                    child = screen.childId?.let(data::child),
                    nextColor = data.children.size,
                    onBack = { back() },
                    onSave = { child ->
                        viewModel.update { it.saveChild(child) }
                        back()
                        // A new child needs words next.
                        if (screen.childId == null) open(Screen.ChildOverview(child.id))
                    },
                    onDelete = { id ->
                        back(levels = 2)
                        viewModel.update { it.deleteChild(id) }
                    },
                )
                is Screen.ListEditor -> ListEditorScreen(viewModel, screen.childId, screen.listId, onClose = { back() })
            }
        }
    }
}

/** For a screen restored after the thing it shows was deleted. */
@Composable
private fun GoBack(back: () -> Unit) {
    LaunchedEffect(Unit) { back() }
}
