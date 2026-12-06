package dev.abdus.apps.shimmer

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SharedImagesRepository(
    private val context: Context,
    private val folderRepository: ImageFolderRepository,
    private val preferences: WallpaperPreferences,
) {
    suspend fun saveSharedImages(uris: List<Uri>): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val targetFolderUri = SharedFolderResolver.getEffectiveSharedUri(preferences)
            val isDefault = SharedFolderResolver.isDefaultSharedUri(targetFolderUri)
            val resolver = context.contentResolver

            uris.forEach { uri ->
                val metadata = MediaFileStorage.extractMetadata(resolver, uri, "shared")
                if (isDefault) {
                    MediaFileStorage.saveToMediaStore(
                        resolver,
                        SharedFolderResolver.getDefaultRelativePath(),
                        uri,
                        metadata,
                    )
                } else {
                    MediaFileStorage.saveToFolder(context, targetFolderUri, uri, metadata)
                }
            }

            folderRepository.refreshFolder(targetFolderUri)
            uris.size
        }
    }
}
