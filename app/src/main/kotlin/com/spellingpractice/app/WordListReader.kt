package com.spellingpractice.app

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.spellingpractice.core.Candidate
import com.spellingpractice.core.Token
import com.spellingpractice.core.parseWordList
import com.spellingpractice.core.splitColumns
import java.io.IOException

/** Reads the words in a photo, on the device. [onResult] gets null when the photo can't be read. */
fun readWordList(context: Context, photo: Uri, onResult: (List<Candidate>?) -> Unit) {
    val image = try {
        InputImage.fromFilePath(context, photo)
    } catch (e: IOException) {
        onResult(null)
        return
    }
    val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    recognizer.process(image)
        .addOnSuccessListener { text -> onResult(parseWordList(text.textBlocks.flatMap { it.lines }.flatMap(::columns))) }
        .addOnFailureListener { onResult(null) }
        .addOnCompleteListener { recognizer.close() }
}

private fun columns(line: Text.Line): List<String> {
    val tokens = line.elements.mapNotNull { element ->
        element.boundingBox?.let { Token(element.text, it.left, it.right) }
    }
    val height = line.boundingBox?.height()
    return if (height == null || tokens.size != line.elements.size) listOf(line.text) else splitColumns(tokens, height)
}
