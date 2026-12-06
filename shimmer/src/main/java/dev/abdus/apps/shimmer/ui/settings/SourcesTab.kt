package dev.abdus.apps.shimmer.ui.settings

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import dev.abdus.apps.shimmer.ImageCycleSettings
import kotlin.math.roundToInt

private val CYCLE_INTERVAL_OPTIONS = listOf(
    5_000L to "5s",
    30_000L to "30s",
    60_000L to "1min",
    5 * 60_000L to "5min",
    15 * 60_000L to "15min",
    60 * 60_000L to "1h",
    3 * 60 * 60_000L to "3h",
    6 * 60 * 60_000L to "6h",
    24 * 60 * 60_000L to "24h",
)

@Composable
fun SourcesTab(
    modifier: Modifier = Modifier,
    state: SettingsUiState,
    viewModel: SettingsViewModel,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            CurrentWallpaperCard(
                wallpaperUri = state.currentWallpaperUri,
                wallpaperName = state.currentWallpaperName,
                onViewImage = viewModel::viewCurrentWallpaper,
                onViewHistory = viewModel::navigateToHistory,
            )
        }
        item {
            ImageSourcesSection(
                imageFolders = state.imageFolders,
                onFolderClick = viewModel::navigateToFolderDetail,
                onOpenFolderSelection = viewModel::navigateToFolderSelection,
            )
        }
        item {
            ImageCycleSection(
                settings = state.imageCycleSettings,
                onUpdate = viewModel.preferences::setImageCycleSettings,
            )
        }
    }
}

@Composable
private fun CurrentWallpaperCard(
    wallpaperUri: Uri?,
    wallpaperName: String?,
    onViewImage: () -> Unit,
    onViewHistory: () -> Unit,
) {
    ElevatedCard(shape = RoundedCornerShape(16.dp), onClick = onViewImage) {
        Box(modifier = Modifier.fillMaxWidth().height(360.dp)) {
            AnimatedContent(
                targetState = wallpaperUri,
                transitionSpec = { fadeIn(tween(750)) togetherWith fadeOut(tween(750)) },
                label = "wallpaper_crossfade",
            ) { currentUri ->
                if (currentUri != null) {
                    AsyncImage(
                        modifier = Modifier.fillMaxSize(),
                        model = currentUri,
                        contentDescription = "Current wallpaper",
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceVariant) {
                        Box(Modifier.fillMaxSize(), Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Outlined.Image, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("No wallpaper set", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            IconButton(
                onClick = onViewHistory,
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = Color.Black.copy(alpha = 0.5f),
                    contentColor = Color.White,
                ),
            ) {
                Icon(Icons.Default.History, contentDescription = "Wallpaper history")
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f))))
                    .padding(16.dp),
            ) {
                Text(
                    text = wallpaperName ?: "No wallpaper",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImageSourcesSection(
    imageFolders: List<ImageFolderUiModel>,
    onFolderClick: (Long, String) -> Unit,
    onOpenFolderSelection: () -> Unit,
) {
    SettingsCard(
        title = "Image Sources",
        description = "Manage the folders from which images are sourced for the wallpaper",
        iconVector = Icons.Default.Folder,
        actionSlot = { Button(onClick = onOpenFolderSelection) { Text("Manage") } },
    ) {
        if (imageFolders.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(200.dp), Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Folder, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("No folders selected", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            val carouselState = rememberCarouselState { imageFolders.size }
            HorizontalMultiBrowseCarousel(
                state = carouselState,
                preferredItemWidth = 180.dp,
                itemSpacing = 8.dp,
                modifier = Modifier.fillMaxWidth().height(180.dp),
            ) { index ->
                val folder = imageFolders[index]
                val filter = remember(folder.enabled) {
                    if (folder.enabled) null else ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
                }
                Surface(
                    modifier = Modifier.maskClip(MaterialTheme.shapes.large).clickable { onFolderClick(folder.id, folder.displayName) },
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    if (folder.thumbnailUri != null) {
                        AsyncImage(
                            model = folder.thumbnailUri,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            colorFilter = filter,
                        )
                    } else {
                        Box(Modifier.fillMaxSize(), Alignment.Center) {
                            Icon(Icons.Default.Folder, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImageCycleSection(
    settings: ImageCycleSettings,
    onUpdate: (ImageCycleSettings) -> Unit,
) {
    val sliderIndex = CYCLE_INTERVAL_OPTIONS.indexOfFirst { it.first == settings.intervalMillis }.coerceAtLeast(0)
    val selectedLabel = CYCLE_INTERVAL_OPTIONS[sliderIndex].second

    SettingsCard(
        title = "Image cycling",
        description = "Automatically cycle through images at regular intervals",
        iconVector = Icons.Outlined.SwapHoriz,
        actionSlot = {
            Switch(checked = settings.enabled, onCheckedChange = { onUpdate(settings.copy(enabled = it)) })
        },
    ) {
        AnimatedVisibility(visible = settings.enabled) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Timer, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Cycle every", style = MaterialTheme.typography.bodyMedium)
                }
                Slider(
                    value = sliderIndex.toFloat(),
                    onValueChange = { raw ->
                        val next = raw.roundToInt().coerceIn(0, CYCLE_INTERVAL_OPTIONS.lastIndex)
                        onUpdate(settings.copy(intervalMillis = CYCLE_INTERVAL_OPTIONS[next].first))
                    },
                    valueRange = 0f..CYCLE_INTERVAL_OPTIONS.lastIndex.toFloat(),
                    steps = (CYCLE_INTERVAL_OPTIONS.size - 2).coerceAtLeast(0),
                )
                Text(
                    "Next cycle in $selectedLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        }
        SwitchRow(
            title = "Cycle when screen unlocks",
            iconVector = Icons.Outlined.Lock,
            checked = settings.cycleOnUnlock,
            onCheckedChange = { onUpdate(settings.copy(cycleOnUnlock = it)) },
        )
    }
}
