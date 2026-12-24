package com.spellingpractice.app.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.spellingpractice.app.AppUpdater
import com.spellingpractice.app.BuildConfig
import com.spellingpractice.app.UpdateStatus

/** Shows only once a new version is downloaded and can be installed. */
@Composable
fun UpdateReadyCard(updater: AppUpdater?) {
    val ready = updater?.status as? UpdateStatus.Ready ?: return
    val activity = LocalActivity.current ?: return
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Version ${ready.version} is ready", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (ready.notes.isNotBlank()) Text(ready.notes)
                Text("Words, stars and progress are kept.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(onClick = { updater.install(activity) }) { Text("Update") }
        }
    }
}

@Composable
fun VersionAndUpdates(updater: AppUpdater?) {
    val status = updater?.status
    Text(
        "Version ${BuildConfig.VERSION_NAME}. " + when (status) {
            null -> "Updates come from the app store."
            UpdateStatus.Idle -> "Updates are checked for when the app opens."
            UpdateStatus.Checking -> "Checking for updates."
            UpdateStatus.UpToDate -> "This is the newest version."
            is UpdateStatus.Downloading -> "Downloading version ${status.version}."
            is UpdateStatus.Ready -> ""
            UpdateStatus.Installing -> "Installing the update."
            is UpdateStatus.Failed -> status.message
        },
        style = MaterialTheme.typography.bodyLarge,
    )
    when (status) {
        is UpdateStatus.Ready -> UpdateReadyCard(updater)
        UpdateStatus.Idle, UpdateStatus.UpToDate, is UpdateStatus.Failed ->
            OutlinedButton(onClick = { updater.check(force = true) }) { Text("Check for updates") }
        else -> Unit
    }
}
