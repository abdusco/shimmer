package dev.abdus.apps.shimmer

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.documentfile.provider.DocumentFile
import java.io.IOException

internal data class FileMetadata(val name: String, val size: Long?, val mimeType: String)

internal object MediaFileStorage {
    fun extractMetadata(resolver: ContentResolver, uri: Uri, fallbackBaseName: String): FileMetadata {
        val mimeType = resolver.getType(uri) ?: "image/jpeg"
        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType) ?: "jpg"

        return resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val rawName = cursor.getString(0)?.takeIf { it.isNotBlank() } ?: fallbackBaseName
                    val size = cursor.getLong(1).takeIf { it > 0 }
                    FileMetadata(rawName.sanitize().ensureExtension(ext), size, mimeType)
                } else null
            } ?: FileMetadata("$fallbackBaseName.$ext", null, mimeType)
    }

    fun saveToFolder(
        context: Context,
        folderUri: Uri,
        sourceUri: Uri,
        metadata: FileMetadata,
    ): FavoriteSaveResult {
        val tree = DocumentFile.fromTreeUri(context, folderUri) ?: throw IOException("Invalid folder URI")
        if (!tree.canWrite()) throw IOException("Cannot write to folder")

        val target = tree.createFile(metadata.mimeType, metadata.name) ?: throw IOException("Failed to create file")
        try {
            copyFile(context.contentResolver, sourceUri, target.uri)
        } catch (e: Exception) {
            runCatching { target.delete() }
            throw e
        }
        val documentId = DocumentsContract.getDocumentId(target.uri)
        val indexedUri = DocumentsContract.buildDocumentUriUsingTree(folderUri, documentId)
        return FavoriteSaveResult(indexedUri, target.name ?: metadata.name)
    }

    fun saveToMediaStore(
        resolver: ContentResolver,
        relativePath: String,
        sourceUri: Uri,
        metadata: FileMetadata,
    ): FavoriteSaveResult {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, metadata.name)
            put(MediaStore.Images.Media.MIME_TYPE, metadata.mimeType)
            put(MediaStore.Images.Media.RELATIVE_PATH, relativePath)
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val targetUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Failed to create MediaStore entry")

        return try {
            copyFile(resolver, sourceUri, targetUri)
            resolver.update(
                targetUri,
                ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) },
                null,
                null,
            )
            val finalName = resolver.query(
                targetUri,
                arrayOf(MediaStore.Images.Media.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { if (it.moveToFirst()) it.getString(0) else null } ?: metadata.name
            FavoriteSaveResult(targetUri, finalName)
        } catch (e: Exception) {
            resolver.delete(targetUri, null, null)
            throw e
        }
    }

    private fun copyFile(resolver: ContentResolver, source: Uri, target: Uri) {
        resolver.openInputStream(source)?.use { input ->
            resolver.openOutputStream(target, "w")?.use { output ->
                input.copyTo(output)
            } ?: throw IOException("Cannot open output stream")
        } ?: throw IOException("Cannot open input stream")
    }

    private fun String.sanitize() = map { c ->
        if (c.isLetterOrDigit() || c in "._-@# ") c else '_'
    }.joinToString("")

    private fun String.ensureExtension(ext: String) = if (contains('.')) this else "$this.$ext"
}
