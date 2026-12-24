package com.spellingpractice.core

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/** Stores everything in one JSON file, replaced in a single step so a crash can't leave half a file. */
class DataFile(private val file: File) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun load(): AppData {
        if (!file.exists()) return AppData()
        val text = file.readText()
        return try {
            json.decodeFromString(AppData.serializer(), text)
        } catch (e: SerializationException) {
            // Keep the unreadable file so it can be recovered, rather than overwriting it on the next save.
            file.copyTo(File(file.path + ".unreadable"), overwrite = true)
            AppData()
        }
    }

    fun save(data: AppData) {
        val temp = File(file.path + ".tmp")
        FileOutputStream(temp).use { out ->
            out.write(json.encodeToString(AppData.serializer(), data).toByteArray())
            out.fd.sync()
        }
        if (!temp.renameTo(file)) throw IOException("Could not replace ${file.name}")
    }
}
