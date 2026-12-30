package com.sahl.renew.data.attachments

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.File
import java.util.UUID

/**
 * Copies user-selected receipt/proof files from Photo Picker / SAF into app-private storage
 * so attachments never break due to revoked temporary URI grants and require zero storage permissions.
 */
object AttachmentStore {

    private const val ATTACHMENTS_DIR = "attachments"

    private fun dir(context: Context): File {
        return File(context.filesDir, ATTACHMENTS_DIR).apply { mkdirs() }
    }

    fun copyFromUri(context: Context, sourceUri: Uri): String? {
        return runCatching {
            val mime = context.contentResolver.getType(sourceUri)
            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)?.takeIf { it.isNotBlank() } ?: "dat"
            val target = File(dir(context), "receipt_${UUID.randomUUID()}.$ext")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                target.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            target.absolutePath
        }.getOrNull()
    }

    fun deleteIfExists(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val file = File(path)
            if (file.exists()) file.delete()
        }
    }

    fun contentUriForViewing(context: Context, path: String): Uri? {
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrNull()
    }

    fun mimeTypeForPath(path: String): String {
        val ext = File(path).extension.lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
    }

    fun isImagePath(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        return mimeTypeForPath(path).startsWith("image/")
    }
}
