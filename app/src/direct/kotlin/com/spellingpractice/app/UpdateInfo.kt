package com.spellingpractice.app

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest

/** The newest published version, written by scripts/publish-update.sh. */
@Serializable
data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val url: String,
    val sha256: String,
    val notes: String = "",
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }
        fun parse(text: String): UpdateInfo = json.decodeFromString(serializer(), text)
    }
}

fun sha256(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

/**
 * Keeps the download for [info] in [folder] and returns it, reusing one that is already complete.
 * A file only gets its final name after its checksum matches.
 */
fun fetchUpdate(info: UpdateInfo, folder: File, open: (String) -> InputStream): File {
    folder.mkdirs()
    val target = File(folder, "${info.versionCode}.apk")
    folder.listFiles()?.filter { it != target }?.forEach { it.delete() }
    if (target.exists() && sha256(target).equals(info.sha256, ignoreCase = true)) return target
    val partial = File(folder, "${info.versionCode}.partial")
    open(info.url).use { input -> partial.outputStream().use { input.copyTo(it) } }
    if (!sha256(partial).equals(info.sha256, ignoreCase = true)) {
        partial.delete()
        throw IOException("The downloaded update doesn't match its checksum")
    }
    if (!partial.renameTo(target)) throw IOException("Could not store the update")
    return target
}
