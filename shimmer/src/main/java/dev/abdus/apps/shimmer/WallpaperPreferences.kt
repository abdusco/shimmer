package dev.abdus.apps.shimmer

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.core.content.edit
import androidx.core.net.toUri
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encodeToString
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json

object DuotoneBlendModeSerializer : KSerializer<DuotoneBlendMode> {
    override val descriptor = PrimitiveSerialDescriptor("DuotoneBlendMode", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: DuotoneBlendMode) = encoder.encodeString(value.name)
    override fun deserialize(decoder: Decoder): DuotoneBlendMode =
        runCatching { DuotoneBlendMode.valueOf(decoder.decodeString()) }.getOrDefault(DuotoneBlendMode.NORMAL)
}

@Serializable
data class DuotoneSettings(
    val enabled: Boolean = false,
    val alwaysOn: Boolean = false,
    val lightColor: Int = 0xFFFFD000.toInt(),
    val darkColor: Int = 0xFF696969.toInt(),
    val presetIndex: Int = -1,
    @Serializable(with = DuotoneBlendModeSerializer::class)
    val blendMode: DuotoneBlendMode = DuotoneBlendMode.NORMAL,
)

@Serializable
data class ChromaticAberrationSettings(
    val enabled: Boolean = true,
    val intensity: Float = 0.5f,
    val fadeDurationMillis: Long = 500L,
)

@Serializable
data class ImageCycleSettings(
    val enabled: Boolean = true,
    val intervalMillis: Long = 30_000L,
    val cycleOnUnlock: Boolean = false,
)

class WallpaperPreferences(private val prefs: SharedPreferences) {
    companion object {
        private const val PREFS_NAME = "shimmer_wallpaper_prefs"

        const val KEY_BLUR_AMOUNT = "wallpaper_blur_amount"
        const val KEY_DIM_AMOUNT = "wallpaper_dim_amount"
        const val KEY_DUOTONE_SETTINGS = "wallpaper_duotone_settings"
        const val KEY_IMAGE_CYCLE_SETTINGS = "wallpaper_image_cycle_settings"
        const val KEY_EFFECT_TRANSITION_DURATION = "wallpaper_effect_transition_duration"
        const val KEY_BLUR_ON_SCREEN_LOCK = "wallpaper_blur_on_screen_lock"
        const val KEY_BLUR_TIMEOUT_ENABLED = "wallpaper_blur_timeout_enabled"
        const val KEY_BLUR_TIMEOUT_MILLIS = "wallpaper_blur_timeout_millis"
        const val KEY_UNBLUR_ON_UNLOCK = "wallpaper_unblur_on_unlock"
        const val KEY_LAST_SELECTED_TAB = "settings_last_selected_tab"
        const val KEY_GRAIN_SETTINGS = "wallpaper_grain_settings"
        const val KEY_CHROMATIC_ABERRATION_SETTINGS = "wallpaper_chromatic_aberration_settings"
        const val KEY_FAVORITES_FOLDER_URI = "favorites_folder_uri"
        const val KEY_SHARED_FOLDER_URI = "shared_folder_uri"
        const val KEY_GESTURE_SETTINGS = "wallpaper_gesture_settings"

        const val MIN_BLUR_TIMEOUT_MILLIS = 5_000L
        const val MAX_BLUR_TIMEOUT_MILLIS = 60_000L

        fun create(context: Context): WallpaperPreferences =
            WallpaperPreferences(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))
    }

    private inline fun <reified T> getJson(key: String, default: () -> T): T {
        val raw = prefs.getString(key, null) ?: return default()
        return runCatching { Json.decodeFromString<T>(raw) }.getOrElse { default() }
    }

    private inline fun <reified T> setJson(key: String, value: T) {
        prefs.edit { putString(key, Json.encodeToString(value)) }
    }

    private fun getUri(key: String): Uri? = prefs.getString(key, null)?.toUri()

    private fun setUri(key: String, uri: Uri?) {
        prefs.edit { if (uri == null) remove(key) else putString(key, uri.toString()) }
    }

    private fun uriFlow(key: String): Flow<Uri?> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changed ->
            if (changed == key) trySend(getUri(key))
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        trySend(getUri(key))
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.registerOnSharedPreferenceChangeListener(listener)

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.unregisterOnSharedPreferenceChangeListener(listener)

    fun getFavoritesFolderUri(): Uri? = getUri(KEY_FAVORITES_FOLDER_URI)
    fun setFavoritesFolderUri(uri: Uri?) = setUri(KEY_FAVORITES_FOLDER_URI, uri)
    fun favoritesFolderUriFlow(): Flow<Uri?> = uriFlow(KEY_FAVORITES_FOLDER_URI)

    fun getSharedFolderUri(): Uri? = getUri(KEY_SHARED_FOLDER_URI)
    fun setSharedFolderUri(uri: Uri?) = setUri(KEY_SHARED_FOLDER_URI, uri)
    fun sharedFolderUriFlow(): Flow<Uri?> = uriFlow(KEY_SHARED_FOLDER_URI)

    fun getBlurAmount(): Float = prefs.getFloat(KEY_BLUR_AMOUNT, 0.5f)
    fun setBlurAmount(amount: Float) = prefs.edit { putFloat(KEY_BLUR_AMOUNT, amount.coerceIn(0f, 1f)) }

    fun getDimAmount(): Float = prefs.getFloat(KEY_DIM_AMOUNT, 0.1f)
    fun setDimAmount(amount: Float) = prefs.edit { putFloat(KEY_DIM_AMOUNT, amount.coerceIn(0f, 1f)) }

    fun getGrainSettings(): GrainSettings = getJson(KEY_GRAIN_SETTINGS) { GrainSettings() }
    fun setGrainSettings(settings: GrainSettings) = setJson(KEY_GRAIN_SETTINGS, settings)

    fun getChromaticAberrationSettings(): ChromaticAberrationSettings =
        getJson(KEY_CHROMATIC_ABERRATION_SETTINGS) { ChromaticAberrationSettings() }
    fun setChromaticAberrationSettings(settings: ChromaticAberrationSettings) =
        setJson(KEY_CHROMATIC_ABERRATION_SETTINGS, settings)

    fun getDuotoneSettings(): DuotoneSettings = getJson(KEY_DUOTONE_SETTINGS) { DuotoneSettings() }
    fun setDuotoneSettings(settings: DuotoneSettings) = setJson(KEY_DUOTONE_SETTINGS, settings)
    fun getDuotonePresetIndex(): Int = getDuotoneSettings().presetIndex

    fun applyDuotonePreset(lightColor: Int, darkColor: Int, enabled: Boolean = true, presetIndex: Int = -1) {
        setDuotoneSettings(
            getDuotoneSettings().copy(
                enabled = enabled,
                lightColor = lightColor,
                darkColor = darkColor,
                presetIndex = presetIndex,
            ),
        )
    }

    fun getImageCycleSettings(): ImageCycleSettings =
        getJson(KEY_IMAGE_CYCLE_SETTINGS) { ImageCycleSettings() }
    fun setImageCycleSettings(settings: ImageCycleSettings) = setJson(KEY_IMAGE_CYCLE_SETTINGS, settings)

    fun getEffectTransitionDurationMillis(): Long = prefs.getLong(KEY_EFFECT_TRANSITION_DURATION, 1500L)
    fun setEffectTransitionDurationMillis(durationMillis: Long) =
        prefs.edit { putLong(KEY_EFFECT_TRANSITION_DURATION, durationMillis.coerceIn(0L, 3000L)) }

    fun isBlurOnScreenLockEnabled(): Boolean = prefs.getBoolean(KEY_BLUR_ON_SCREEN_LOCK, false)
    fun setBlurOnScreenLock(enabled: Boolean) = prefs.edit { putBoolean(KEY_BLUR_ON_SCREEN_LOCK, enabled) }

    fun isBlurTimeoutEnabled(): Boolean = prefs.getBoolean(KEY_BLUR_TIMEOUT_ENABLED, false)
    fun setBlurTimeoutEnabled(enabled: Boolean) = prefs.edit { putBoolean(KEY_BLUR_TIMEOUT_ENABLED, enabled) }

    fun isUnblurOnUnlockEnabled(): Boolean = prefs.getBoolean(KEY_UNBLUR_ON_UNLOCK, false)
    fun setUnblurOnUnlockEnabled(enabled: Boolean) = prefs.edit { putBoolean(KEY_UNBLUR_ON_UNLOCK, enabled) }

    fun getBlurTimeoutMillis(): Long =
        prefs.getLong(KEY_BLUR_TIMEOUT_MILLIS, 30_000L).coerceIn(MIN_BLUR_TIMEOUT_MILLIS, MAX_BLUR_TIMEOUT_MILLIS)
    fun setBlurTimeoutMillis(durationMillis: Long) =
        prefs.edit { putLong(KEY_BLUR_TIMEOUT_MILLIS, durationMillis.coerceIn(MIN_BLUR_TIMEOUT_MILLIS, MAX_BLUR_TIMEOUT_MILLIS)) }

    fun getLastSelectedTab(): Int = prefs.getInt(KEY_LAST_SELECTED_TAB, 0)
    fun setLastSelectedTab(tabIndex: Int) = prefs.edit { putInt(KEY_LAST_SELECTED_TAB, tabIndex) }

    fun getGestureSettings(): GestureSettings = getJson(KEY_GESTURE_SETTINGS) { GestureSettings() }
    fun setGestureSettings(settings: GestureSettings) = setJson(KEY_GESTURE_SETTINGS, settings)

    fun setGestureAction(event: TapGesture, action: GestureAction) {
        val current = getGestureSettings()
        val updated = when (event) {
            TapGesture.TRIPLE_TAP -> current.copy(tripleTapAction = action)
            TapGesture.TWO_FINGER_DOUBLE_TAP -> current.copy(twoFingerDoubleTapAction = action)
            TapGesture.THREE_FINGER_DOUBLE_TAP -> current.copy(threeFingerDoubleTapAction = action)
            TapGesture.NONE -> return
        }
        setGestureSettings(updated)
    }
}
