package com.example.merknotas.util

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun downloadNoteToDocuments(
    context: Context,
    title: String,
    content: String,
    onSuccess: (String) -> Unit,
    onError: (String) -> Unit
) {
    try {
        val sanitizedTitle = title.replace(Regex("[^a-zA-Z0-9\\s]"), "_").take(50)
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val fileName = "merknotas_${sanitizedTitle}_$timestamp.txt"
        val fileContent = "$title\n\n$content"

        val resultPath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveViaMediaStore(context, fileName, fileContent)
        } else {
            @Suppress("DEPRECATION")
            saveLegacy(fileName, fileContent)
        }

        resultPath?.let { onSuccess(it) } ?: onError("No se pudo guardar el archivo")
    } catch (e: Exception) {
        onError(e.message ?: "Error al descargar")
    }
}

@Suppress("DEPRECATION")
private fun saveLegacy(fileName: String, content: String): String? {
    val documentsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
    val merknotasDir = File(documentsDir, "Merknotas")
    if (!merknotasDir.exists()) merknotasDir.mkdirs()
    val file = File(merknotasDir, fileName)
    file.writeText(content, Charsets.UTF_8)
    return file.absolutePath
}

private fun saveViaMediaStore(context: Context, fileName: String, content: String): String? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null

    val contentValues = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
        put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
        put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOCUMENTS}/Merknotas")
    }

    val uri = context.contentResolver.insert(
        MediaStore.Files.getContentUri("external"),
        contentValues
    ) ?: return null

    context.contentResolver.openOutputStream(uri)?.use { stream: OutputStream ->
        stream.write(content.toByteArray(Charsets.UTF_8))
    }

    return "Documents/Merknotas/$fileName"
}
