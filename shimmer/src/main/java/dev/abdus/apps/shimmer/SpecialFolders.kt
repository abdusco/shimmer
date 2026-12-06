package dev.abdus.apps.shimmer

import android.net.Uri
import androidx.core.net.toUri

open class SpecialFolderResolver(
    private val defaultRelativePath: String,
    private val defaultDisplayPath: String,
    private val defaultUriString: String,
    private val readCustomUri: (WallpaperPreferences) -> Uri?,
) {
    fun getDefaultRelativePath(): String = defaultRelativePath
    fun getDefaultDisplayPath(): String = defaultDisplayPath
    fun getDefaultUri(): Uri = defaultUriString.toUri()
    fun getEffectiveUri(preferences: WallpaperPreferences): Uri = readCustomUri(preferences) ?: getDefaultUri()
    fun isDefaultUri(uri: Uri): Boolean = uri.toString() == defaultUriString
}

object FavoritesFolderResolver : SpecialFolderResolver(
    defaultRelativePath = "Pictures/Shimmer/Favorites/",
    defaultDisplayPath = "Pictures/Shimmer/Favorites",
    defaultUriString = "shimmer-favorites://pictures/favorites",
    readCustomUri = { it.getFavoritesFolderUri() },
) {
    fun getDefaultFavoritesUri(): Uri = getDefaultUri()
    fun getEffectiveFavoritesUri(preferences: WallpaperPreferences): Uri = getEffectiveUri(preferences)
    fun isDefaultFavoritesUri(uri: Uri): Boolean = isDefaultUri(uri)
}

object SharedFolderResolver : SpecialFolderResolver(
    defaultRelativePath = "Pictures/Shimmer/Shared/",
    defaultDisplayPath = "Pictures/Shimmer/Shared",
    defaultUriString = "shimmer-shared://pictures/shared",
    readCustomUri = { it.getSharedFolderUri() },
) {
    fun getDefaultSharedUri(): Uri = getDefaultUri()
    fun getEffectiveSharedUri(preferences: WallpaperPreferences): Uri = getEffectiveUri(preferences)
    fun isDefaultSharedUri(uri: Uri): Boolean = isDefaultUri(uri)
}
