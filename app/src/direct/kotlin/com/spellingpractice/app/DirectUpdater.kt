package com.spellingpractice.app

import android.app.Activity
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.IntentCompat
import kotlinx.serialization.SerializationException
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

fun createUpdater(context: Context): AppUpdater? = DirectUpdater(context.applicationContext)

/**
 * Updates the app from the project's repository. Android itself checks that an update is signed with
 * the same key as the installed app, so a file from anyone else can't be installed over it.
 */
class DirectUpdater(private val context: Context) : AppUpdater {
    override var status by mutableStateOf<UpdateStatus>(UpdateStatus.Idle)
        private set

    private class Download(val info: UpdateInfo, val file: File)

    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var download: Download? = null
    private var lastCheck: Long? = null
    private var needsConfirmation = Build.VERSION.SDK_INT < 31
    private var background = false

    override fun check(force: Boolean) {
        val now = SystemClock.elapsedRealtime()
        val recent = lastCheck?.let { now - it < TimeUnit.HOURS.toMillis(1) } ?: false
        if (recent && !force) return
        if (status is UpdateStatus.Checking || status is UpdateStatus.Downloading || status is UpdateStatus.Installing) return
        lastCheck = now
        status = UpdateStatus.Checking
        worker.execute {
            try {
                val info = UpdateInfo.parse(open(BuildConfig.UPDATE_URL).bufferedReader().use { it.readText() })
                if (info.versionCode <= BuildConfig.VERSION_CODE) {
                    main.post { status = UpdateStatus.UpToDate }
                    return@execute
                }
                main.post { status = UpdateStatus.Downloading(info.versionName) }
                val file = fetchUpdate(info, File(context.cacheDir, "updates"), ::open)
                main.post {
                    download = Download(info, file)
                    status = UpdateStatus.Ready(info.versionName, info.notes)
                }
            } catch (e: IOException) {
                checkFailed(e)
            } catch (e: SerializationException) {
                checkFailed(e)
            }
        }
    }

    private fun checkFailed(e: Exception) {
        Log.w(TAG, "Update check failed", e)
        main.post {
            // Try again the next time the app opens instead of waiting out the hour.
            lastCheck = null
            status = UpdateStatus.Failed("Couldn't check for updates. Make sure the tablet is online, then try again.")
        }
    }

    private fun open(address: String): InputStream {
        val connection = URL(address).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000
        if (connection.responseCode != HttpURLConnection.HTTP_OK) {
            val code = connection.responseCode
            connection.disconnect()
            throw IOException("HTTP $code from $address")
        }
        return connection.inputStream
    }

    override fun install(activity: Activity) {
        if (!context.packageManager.canRequestPackageInstalls()) {
            // Android's own switch for letting this app install updates. The person comes back and taps Update again.
            val settings = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            try {
                activity.startActivity(settings)
                return
            } catch (e: ActivityNotFoundException) {
                Log.w(TAG, "No screen for allowing installs", e)
            }
        }
        startInstall(inBackground = false)
    }

    override fun installInBackground() {
        if (!needsConfirmation && context.packageManager.canRequestPackageInstalls()) startInstall(inBackground = true)
    }

    private fun startInstall(inBackground: Boolean) {
        val ready = download ?: return
        if (status !is UpdateStatus.Ready) return
        status = UpdateStatus.Installing
        background = inBackground
        worker.execute {
            try {
                commit(ready.file)
            } catch (e: IOException) {
                Log.w(TAG, "Install failed", e)
                main.post { installFailed(null) }
            }
        }
    }

    private fun commit(file: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        params.setSize(file.length())
        if (Build.VERSION.SDK_INT >= 31) {
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("update", 0, file.length()).use { out ->
                file.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            // The installer fills in the result, so this has to be mutable.
            val mutable = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
            val result = PendingIntent.getBroadcast(
                context, id, Intent(context, InstallResultReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or mutable,
            )
            session.commit(result.intentSender)
        }
    }

    /** Called with Android's answer. After a successful install the app has already been closed. */
    fun onInstallResult(intent: Intent) {
        when (val code = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_SUCCESS -> Unit
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                needsConfirmation = true
                showReady()
                val session = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, 0)
                val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                if (background || confirm == null) {
                    // Nobody is looking at the app now, so offer the update on the home screen instead.
                    context.packageManager.packageInstaller.abandonSession(session)
                } else {
                    context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
            PackageInstaller.STATUS_FAILURE_ABORTED -> showReady()
            else -> {
                Log.w(TAG, "Install failed: $code ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)}")
                installFailed(code)
            }
        }
    }

    private fun showReady() {
        status = download?.let { UpdateStatus.Ready(it.info.versionName, it.info.notes) } ?: UpdateStatus.Idle
    }

    private fun installFailed(code: Int?) {
        status = UpdateStatus.Failed(
            when (code) {
                PackageInstaller.STATUS_FAILURE_STORAGE -> "The update didn't fit. Free up some space on the tablet, then try again."
                PackageInstaller.STATUS_FAILURE_BLOCKED ->
                    "The tablet blocked the update. On a Samsung tablet, turn off Auto Blocker in the security settings, then try again."
                else -> "The update couldn't be installed. Try again later."
            },
        )
    }

    private companion object {
        const val TAG = "DirectUpdater"
    }
}

class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val updater = (context.applicationContext as SpellingApplication).updater
        (updater as? DirectUpdater)?.onInstallResult(intent)
    }
}
