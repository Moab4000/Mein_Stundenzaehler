package com.example.meinstundenzhler.utils

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import com.example.meinstundenzhler.R
import com.example.meinstundenzhler.data.NoteAttachment
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class CopiedAttachment(
    val displayName: String,
    val fileName: String,
    val mimeType: String
)

data class TempCameraPhoto(
    val file: File,
    val uri: Uri
)

fun createTempCameraPhoto(context: Context): TempCameraPhoto {
    val cameraDir = File(context.cacheDir, "camera_photos").apply {
        if (!exists()) mkdirs()
    }
    val fileName = "photo_${System.currentTimeMillis()}.jpg"
    val file = File(cameraDir, fileName)
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
    )
    return TempCameraPhoto(file = file, uri = uri)
}

fun getFileProviderUri(context: Context, file: File): Uri {
    return FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
    )
}

private fun attachmentsDir(context: Context): File {
    return File(context.filesDir, "note_attachments").apply {
        if (!exists()) mkdirs()
    }
}

fun getAttachmentFile(context: Context, fileName: String): File {
    return File(attachmentsDir(context), fileName)
}

fun copyUriToAttachments(context: Context, uri: Uri): CopiedAttachment? {
    val resolver = context.contentResolver
    val mimeType = resolver.getType(uri) ?: "application/octet-stream"

    var rawName = "attachment"
    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) {
                cursor.getString(idx)?.takeIf { it.isNotBlank() }?.let { rawName = it }
            }
        }
    }

    val sanitized = rawName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
    val uniqueFileName = "${UUID.randomUUID()}_$sanitized"
    val targetFile = getAttachmentFile(context, uniqueFileName)

    return try {
        resolver.openInputStream(uri)?.use { input ->
            FileOutputStream(targetFile).use { output ->
                input.copyTo(output)
            }
        } ?: return null

        CopiedAttachment(
            displayName = rawName,
            fileName = uniqueFileName,
            mimeType = mimeType
        )
    } catch (_: Exception) {
        targetFile.delete()
        null
    }
}

fun deleteAttachmentFile(context: Context, fileName: String) {
    runCatching {
        val file = getAttachmentFile(context, fileName)
        if (file.exists()) file.delete()
    }
}

fun loadImageThumbnail(context: Context, fileName: String, maxSizePx: Int = 320): ImageBitmap? {
    val file = getAttachmentFile(context, fileName)
    if (!file.exists()) return null

    return try {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, boundsOptions)

        var sampleSize = 1
        while (boundsOptions.outWidth / sampleSize > maxSizePx ||
            boundsOptions.outHeight / sampleSize > maxSizePx
        ) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        BitmapFactory.decodeFile(file.absolutePath, decodeOptions)?.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}

fun openAttachment(context: Context, attachment: NoteAttachment) {
    try {
        val file = getAttachmentFile(context, attachment.fileName)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, attachment.mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    } catch (e: Exception) {
        Toast.makeText(
            context,
            context.getString(R.string.note_attachment_open_error, e.message ?: ""),
            Toast.LENGTH_LONG
        ).show()
    }
}
