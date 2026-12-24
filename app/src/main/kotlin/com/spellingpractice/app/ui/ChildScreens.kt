package com.spellingpractice.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spellingpractice.app.AppUpdater
import com.spellingpractice.app.R
import com.spellingpractice.core.AppData
import com.spellingpractice.core.Child

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    data: AppData,
    today: Long,
    updater: AppUpdater?,
    onChild: (String) -> Unit,
    onGrownUps: () -> Unit,
    onAddChild: () -> Unit,
) {
    if (data.children.isEmpty()) {
        Page("Spelling Practice", onBack = null) {
            Text("Set up your first speller", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Add a child, then take a photo of their word list from school.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Button(onClick = onAddChild) { Text("Add a child") }
            UpdateReadyCard(updater)
        }
        return
    }
    Page("Spelling Practice", onBack = null, actions = { TextButton(onClick = onGrownUps) { Text("Grown-ups") } }) {
        Text("Who's practicing?", style = MaterialTheme.typography.headlineMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            for (child in data.children) {
                Surface(
                    onClick = { onChild(child.id) },
                    color = childColor(child.color),
                    contentColor = Color.White,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.width(250.dp).heightIn(min = 150.dp),
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.SpaceBetween) {
                        Text(child.name, fontSize = 32.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            StreakCount(child.streak, today, Color.White)
                            StarCount(child.stars, Color.White)
                        }
                    }
                }
            }
        }
        UpdateReadyCard(updater)
    }
}

@Composable
fun StarCount(stars: Int, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        StarIcon()
        Text(if (stars == 1) "1 star" else "$stars stars", color = color, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun StarIcon(modifier: Modifier = Modifier) {
    // A dark disc keeps the yellow visible on light and colored backgrounds.
    Surface(color = LocalLook.current.badge, contentColor = StarYellow, shape = RoundedCornerShape(50), modifier = modifier) {
        AppIcon(R.drawable.ic_star, null, Modifier.padding(4.dp).size(20.dp))
    }
}

@Composable
fun ChildHomeScreen(data: AppData, child: Child, today: Long, onBack: () -> Unit, onPractice: (String) -> Unit) {
    val lists = data.listsFor(child.id)
    Page("Hi, ${child.name}!", onBack, actions = {
        StarCount(child.stars, MaterialTheme.colorScheme.onBackground)
    }) {
        if (lists.isEmpty()) {
            Text("No words yet. Ask a grown-up to add your word list.", style = MaterialTheme.typography.titleLarge)
        }
        if (lists.isNotEmpty()) StreakCard(child.streak, today)
        for (list in lists) {
            val mastered = data.masteredCount(list)
            Card(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(list.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        LinearProgressIndicator(
                            progress = { mastered.toFloat() / list.words.size },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 10.dp),
                            drawStopIndicator = {},
                        )
                        Text("$mastered of ${list.words.size} words mastered", style = MaterialTheme.typography.bodyLarge)
                    }
                    Button(onClick = { onPractice(list.id) }, modifier = Modifier.heightIn(min = 60.dp)) {
                        Text("Practice", fontSize = 20.sp)
                    }
                }
            }
        }
    }
}
