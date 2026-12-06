package dev.abdus.apps.shimmer.ui.settings

import android.app.Application
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.abdus.apps.shimmer.Actions
import dev.abdus.apps.shimmer.ChromaticAberrationSettings
import dev.abdus.apps.shimmer.DuotoneSettings
import dev.abdus.apps.shimmer.GestureAction
import dev.abdus.apps.shimmer.GestureSettings
import dev.abdus.apps.shimmer.GrainSettings
import dev.abdus.apps.shimmer.ImageCycleSettings
import dev.abdus.apps.shimmer.ImageFolderRepository
import dev.abdus.apps.shimmer.TapGesture
import dev.abdus.apps.shimmer.WallpaperPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val selectedTab: SettingsTab,
    val blurAmount: Float,
    val dimAmount: Float,
    val grainSettings: GrainSettings,
    val duotoneSettings: DuotoneSettings,
    val chromaticAberration: ChromaticAberrationSettings,
    val imageCycleSettings: ImageCycleSettings,
    val effectTransitionDurationMillis: Long,
    val blurOnScreenLock: Boolean,
    val blurTimeoutEnabled: Boolean,
    val blurTimeoutMillis: Long,
    val currentWallpaperUri: Uri? = null,
    val currentWallpaperName: String? = null,
    val imageFolders: List<ImageFolderUiModel> = emptyList(),
    val gestureSettings: GestureSettings,
) {
    companion object {
        fun fromPreferences(p: WallpaperPreferences) = SettingsUiState(
            selectedTab = SettingsTab.entries.getOrElse(p.getLastSelectedTab()) { SettingsTab.SOURCES },
            blurAmount = p.getBlurAmount(),
            dimAmount = p.getDimAmount(),
            grainSettings = p.getGrainSettings(),
            duotoneSettings = p.getDuotoneSettings(),
            chromaticAberration = p.getChromaticAberrationSettings(),
            imageCycleSettings = p.getImageCycleSettings(),
            effectTransitionDurationMillis = p.getEffectTransitionDurationMillis(),
            blurOnScreenLock = p.isBlurOnScreenLockEnabled(),
            blurTimeoutEnabled = p.isBlurTimeoutEnabled(),
            blurTimeoutMillis = p.getBlurTimeoutMillis(),
            gestureSettings = p.getGestureSettings(),
        )
    }
}

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ImageFolderRepository.getInstance(application)
    val preferences = WallpaperPreferences.create(application)

    private val _uiState = MutableStateFlow(SettingsUiState.fromPreferences(preferences))
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null) return@OnSharedPreferenceChangeListener
        _uiState.update { current ->
            when (key) {
                WallpaperPreferences.KEY_BLUR_AMOUNT -> current.copy(blurAmount = preferences.getBlurAmount())
                WallpaperPreferences.KEY_DIM_AMOUNT -> current.copy(dimAmount = preferences.getDimAmount())
                WallpaperPreferences.KEY_GRAIN_SETTINGS -> current.copy(grainSettings = preferences.getGrainSettings())
                WallpaperPreferences.KEY_DUOTONE_SETTINGS -> current.copy(duotoneSettings = preferences.getDuotoneSettings())
                WallpaperPreferences.KEY_CHROMATIC_ABERRATION_SETTINGS -> current.copy(chromaticAberration = preferences.getChromaticAberrationSettings())
                WallpaperPreferences.KEY_IMAGE_CYCLE_SETTINGS -> current.copy(imageCycleSettings = preferences.getImageCycleSettings())
                WallpaperPreferences.KEY_EFFECT_TRANSITION_DURATION -> current.copy(effectTransitionDurationMillis = preferences.getEffectTransitionDurationMillis())
                WallpaperPreferences.KEY_BLUR_ON_SCREEN_LOCK -> current.copy(blurOnScreenLock = preferences.isBlurOnScreenLockEnabled())
                WallpaperPreferences.KEY_BLUR_TIMEOUT_ENABLED -> current.copy(blurTimeoutEnabled = preferences.isBlurTimeoutEnabled())
                WallpaperPreferences.KEY_BLUR_TIMEOUT_MILLIS -> current.copy(blurTimeoutMillis = preferences.getBlurTimeoutMillis())
                WallpaperPreferences.KEY_GESTURE_SETTINGS -> current.copy(gestureSettings = preferences.getGestureSettings())
                WallpaperPreferences.KEY_LAST_SELECTED_TAB -> current.copy(
                    selectedTab = SettingsTab.entries.getOrElse(preferences.getLastSelectedTab()) { SettingsTab.SOURCES },
                )
                else -> current
            }
        }
    }

    init {
        preferences.registerListener(prefsListener)
        viewModelScope.launch {
            repository.foldersMetadataFlow.collect { metadata ->
                val folders = metadata.map { (uri, meta) -> meta.toUiModel(uri, repository) }
                _uiState.update { it.copy(imageFolders = folders) }
            }
        }
        viewModelScope.launch {
            repository.currentImageUriFlow.collect { uri ->
                val name = repository.getCurrentImageName(uri)
                _uiState.update { it.copy(currentWallpaperUri = uri, currentWallpaperName = name) }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        preferences.unregisterListener(prefsListener)
    }

    fun selectTab(tab: SettingsTab) = preferences.setLastSelectedTab(tab.ordinal)
    fun setGestureAction(event: TapGesture, action: GestureAction) = preferences.setGestureAction(event, action)

    fun viewCurrentWallpaper() {
        uiState.value.currentWallpaperUri?.let { Actions.viewImage(getApplication(), it) }
    }

    fun requestNextWallpaper() = Actions.requestNextImage(getApplication())
    fun addCurrentToFavorites() = Actions.requestAddToFavorites(getApplication())

    fun navigateToHistory() = startActivity(FolderDetailActivity.createHistoryIntent(getApplication()))
    fun navigateToFolderDetail(folderId: Long, folderName: String) =
        startActivity(FolderDetailActivity.createIntent(getApplication(), folderId, folderName))
    fun navigateToFolderSelection() =
        startActivity(Intent(getApplication(), FolderSelectionActivity::class.java))

    private fun startActivity(intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        getApplication<Application>().startActivity(intent)
    }
}
