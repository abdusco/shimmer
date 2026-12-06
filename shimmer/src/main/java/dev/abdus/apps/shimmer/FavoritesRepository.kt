package dev.abdus.apps.shimmer

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.security.MessageDigest

data class FavoriteSaveResult(val uri: Uri, val displayName: String)

class FavoritesRepository(
    private val context: Context,
    private val preferences: WallpaperPreferences,
    private val folderRepository: ImageFolderRepository,
) {
    private val resolver get() = context.contentResolver

    suspend fun saveFavorite(sourceUri: Uri): Result<FavoriteSaveResult> = saveMutex.withLock {
        runCatching {
            val customFolderUri = preferences.getFavoritesFolderUri()
            val favoritesUri = customFolderUri ?: FavoritesFolderResolver.getDefaultFavoritesUri()
            val folderId = folderRepository.getFolderId(favoritesUri)
                ?: run {
                    folderRepository.registerSpecialFolders()
                    folderRepository.getFolderId(favoritesUri)
                }
                ?: throw IOException("Favorites folder is not registered")
            val originalImage = folderRepository.getImageByUri(sourceUri)
            val metadata = MediaFileStorage.extractMetadata(resolver, sourceUri, "shimmer")

            val existing = findExistingFavorite(sourceUri, metadata, folderId, originalImage?.folderId)
            val result = existing ?: run {
                val saved = customFolderUri
                    ?.let { MediaFileStorage.saveToFolder(context, it, sourceUri, metadata) }
                    ?: MediaFileStorage.saveToMediaStore(
                        resolver,
                        FavoritesFolderResolver.getDefaultRelativePath(),
                        sourceUri,
                        metadata,
                    )

                try {
                    folderRepository.addSingleImageToFolder(
                        folderUri = favoritesUri,
                        imageUri = saved.uri,
                        width = originalImage?.width,
                        height = originalImage?.height,
                        fileSize = metadata.size,
                        sourceUri = sourceUri,
                    )
                } catch (e: Exception) {
                    runCatching {
                        if (customFolderUri == null) {
                            resolver.delete(saved.uri, null, null)
                        } else {
                            DocumentFile.fromSingleUri(context, saved.uri)?.delete()
                        }
                    }
                    throw e
                }
                saved
            }

            folderRepository.incrementFavoriteRank(sourceUri)
            result
        }
    }

    private suspend fun findExistingFavorite(
        sourceUri: Uri,
        metadata: FileMetadata,
        folderId: Long,
        sourceFolderId: Long?,
    ): FavoriteSaveResult? {
        if (sourceFolderId == folderId) return FavoriteSaveResult(sourceUri, metadata.name)

        folderRepository.getImageBySource(folderId, sourceUri)?.let { image ->
            if (canRead(image.uri)) return FavoriteSaveResult(image.uri, getDisplayName(image.uri))
            folderRepository.markImageAsInvalid(image.uri)
        }

        // Older favorites have no sourceUri. Match their contents once, then record the source.
        val candidates = folderRepository.getImageUrisAndSizesForFolder(folderId)
            .filter { metadata.size == null || it.fileSize == null || it.fileSize == metadata.size }
        if (candidates.isEmpty()) return null
        val sourceDigest = digest(sourceUri)
        for (candidate in candidates) {
            val candidateDigest = runCatching { digest(candidate.uri) }.getOrNull() ?: continue
            if (sourceDigest.contentEquals(candidateDigest)) {
                folderRepository.linkImageToSource(candidate.uri, sourceUri)
                return FavoriteSaveResult(candidate.uri, getDisplayName(candidate.uri))
            }
        }
        return null
    }

    private fun canRead(uri: Uri): Boolean =
        runCatching { resolver.openInputStream(uri)?.use { true } ?: false }.getOrDefault(false)

    private fun getDisplayName(uri: Uri): String = resolver.query(
        uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null,
    )?.use { if (it.moveToFirst()) it.getString(0) else null } ?: uri.lastPathSegment ?: "favorite"

    private fun digest(uri: Uri): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        resolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                md.update(buffer, 0, count)
            }
        } ?: throw IOException("Cannot read image: $uri")
        return md.digest()
    }

    companion object {
        private val saveMutex = Mutex()
    }
}
