package dev.abdus.apps.shimmer

import android.content.ContentResolver
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log

class ImageLoader(
    private val contentResolver: ContentResolver,
    private val resources: Resources,
) {
    companion object {
        private const val TAG = "ImageLoader"
        private const val DEFAULT_SCREEN_HEIGHT = 1920
        private const val DOWNSAMPLE_THRESHOLD = 0.8f
    }

    @Volatile
    private var screenHeight: Int = 0

    fun setScreenHeight(height: Int) {
        screenHeight = height
    }

    fun loadFromUri(uri: Uri): Bitmap? {
        val targetHeight = if (screenHeight > 0) screenHeight else DEFAULT_SCREEN_HEIGHT
        return try {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            options.inSampleSize = calculateInSampleSize(options.outHeight, targetHeight)
            options.inJustDecodeBounds = false
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load URI: $uri", e)
            null
        }
    }

    fun loadDefault(): Bitmap? {
        val targetHeight = if (screenHeight > 0) screenHeight else DEFAULT_SCREEN_HEIGHT
        return try {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(resources, R.drawable.default_wallpaper, options)
            options.inSampleSize = calculateInSampleSize(options.outHeight, targetHeight)
            options.inJustDecodeBounds = false
            BitmapFactory.decodeResource(resources, R.drawable.default_wallpaper, options)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load default wallpaper", e)
            null
        }
    }

    private fun calculateInSampleSize(height: Int, reqHeight: Int): Int {
        var inSampleSize = 1
        if (height > reqHeight) {
            val halfHeight = height / 2
            while ((halfHeight / inSampleSize) >= (reqHeight * DOWNSAMPLE_THRESHOLD)) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }
}
