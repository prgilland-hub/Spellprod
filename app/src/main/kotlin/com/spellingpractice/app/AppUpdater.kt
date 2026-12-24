package com.spellingpractice.app

import android.app.Activity

sealed interface UpdateStatus {
    data object Idle : UpdateStatus
    data object Checking : UpdateStatus
    data object UpToDate : UpdateStatus
    data class Downloading(val version: String) : UpdateStatus
    data class Ready(val version: String, val notes: String) : UpdateStatus
    data object Installing : UpdateStatus
    data class Failed(val message: String) : UpdateStatus
}

/**
 * Finds and installs new versions. Each store flavor supplies its own through `createUpdater`:
 * "direct" downloads from the project's repository, and "play" leaves updates to Google Play.
 */
interface AppUpdater {
    /** Compose state, so screens follow it. */
    val status: UpdateStatus

    /** Looks for a new version and downloads it. Skipped if one was done lately, unless [force] is set. */
    fun check(force: Boolean = false)

    /** Installs the downloaded version, asking the person to confirm if Android requires it. */
    fun install(activity: Activity)

    /** Installs the downloaded version if Android allows that without asking. */
    fun installInBackground()
}
