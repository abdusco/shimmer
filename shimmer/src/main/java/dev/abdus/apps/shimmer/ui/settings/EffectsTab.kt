package dev.abdus.apps.shimmer.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Brightness4
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.RemoveRedEye
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.abdus.apps.shimmer.DUOTONE_PRESETS
import dev.abdus.apps.shimmer.DuotoneBlendMode
import dev.abdus.apps.shimmer.DuotonePreset
import dev.abdus.apps.shimmer.DuotoneSettings
import dev.abdus.apps.shimmer.R
import dev.abdus.apps.shimmer.WallpaperPreferences
import kotlin.math.roundToInt

private val BLEND_MODE_OPTIONS = listOf(
    DuotoneBlendMode.NORMAL to "Normal",
    DuotoneBlendMode.SCREEN to "Screen",
)

@Composable
fun EffectsTab(
    contentPadding: PaddingValues,
    state: SettingsUiState,
    preferences: WallpaperPreferences,
    modifier: Modifier = Modifier,
) {
    var localBlurAmount by remember(state.blurAmount) { mutableFloatStateOf(state.blurAmount) }

    DebouncedEffect(localBlurAmount, delayMillis = 300) { newValue ->
        if (newValue != state.blurAmount) preferences.setBlurAmount(newValue)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = settingsContentPadding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            TabHeader(
                title = "Effects",
                subtitle = "Blur, film grain, duotone & motion",
            )
        }
        item {
            SettingsCard(
                title = "Image Effects",
                description = "Blur, dimming, and transition speed",
                iconVector = Icons.Outlined.Image,
                iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                PercentSlider(
                    title = "Blur amount",
                    iconPainter = painterResource(R.drawable.icon_blur),
                    value = localBlurAmount,
                    onValueChange = { localBlurAmount = it },
                    steps = 19,
                )
                PercentSlider(
                    title = "Dim amount",
                    iconVector = Icons.Outlined.Brightness4,
                    value = state.dimAmount,
                    onValueChange = preferences::setDimAmount,
                    steps = 19,
                )
                DurationSlider(
                    title = "Transition duration",
                    durationMillis = state.effectTransitionDurationMillis,
                    onDurationChange = preferences::setEffectTransitionDurationMillis,
                    durationRange = 0L..3000L,
                    steps = 11,
                    icon = Icons.Outlined.Speed,
                )
            }
        }

        item {
            DuotoneSection(state.duotoneSettings, preferences::setDuotoneSettings)
        }

        item {
            val grain = state.grainSettings
            SettingsCard(
                title = "Film Grain",
                description = "Vintage analog grain texture",
                iconPainter = painterResource(R.drawable.icon_grain),
                iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                actionSlot = {
                    Switch(checked = grain.enabled, onCheckedChange = { preferences.setGrainSettings(grain.copy(enabled = it)) })
                },
            ) {
                AnimatedVisibility(visible = grain.enabled) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        PercentSlider(
                            title = "Grain amount",
                            iconVector = Icons.Outlined.RemoveRedEye,
                            value = grain.amount,
                            onValueChange = { preferences.setGrainSettings(grain.copy(amount = it)) },
                            steps = 9,
                        )
                        PercentSlider(
                            title = "Grain size",
                            iconVector = Icons.Outlined.RemoveRedEye,
                            value = grain.scale,
                            onValueChange = { preferences.setGrainSettings(grain.copy(scale = it)) },
                            steps = 9,
                        )
                    }
                }
            }
        }

        item {
            val ca = state.chromaticAberration
            SettingsCard(
                title = "Chromatic Aberration",
                description = "Colorful RGB split when touching the wallpaper",
                iconVector = Icons.Outlined.RemoveRedEye,
                iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                actionSlot = {
                    Switch(checked = ca.enabled, onCheckedChange = { preferences.setChromaticAberrationSettings(ca.copy(enabled = it)) })
                },
            ) {
                AnimatedVisibility(visible = ca.enabled) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        PercentSlider(
                            title = "Intensity",
                            iconPainter = painterResource(R.drawable.icon_opacity),
                            value = ca.intensity,
                            onValueChange = { preferences.setChromaticAberrationSettings(ca.copy(intensity = it)) },
                            steps = 9,
                        )
                        DurationSlider(
                            title = "Fade duration",
                            durationMillis = ca.fadeDurationMillis,
                            onDurationChange = { preferences.setChromaticAberrationSettings(ca.copy(fadeDurationMillis = it)) },
                            icon = Icons.Outlined.Timer,
                            durationRange = 0L..3000L,
                            steps = 11,
                        )
                    }
                }
            }
        }

        item {
            EventsSection(state, preferences)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DuotoneSection(state: DuotoneSettings, onChange: (DuotoneSettings) -> Unit) {
    SettingsCard(
        title = "Duotone",
        description = "Map image tones to a two-color palette",
        iconPainter = painterResource(R.drawable.icon_filter),
        iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
        iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
        actionSlot = {
            Switch(checked = state.enabled, onCheckedChange = { onChange(state.copy(enabled = it)) })
        },
    ) {
        AnimatedVisibility(visible = state.enabled) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                ) {
                    itemsIndexed(DUOTONE_PRESETS) { index, preset ->
                        val selected = state.lightColor == preset.lightColor && state.darkColor == preset.darkColor
                        DuotoneSwatch(
                            preset = preset,
                            selected = selected,
                            onClick = {
                                onChange(state.copy(lightColor = preset.lightColor, darkColor = preset.darkColor, presetIndex = index))
                            },
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Blend mode",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        BLEND_MODE_OPTIONS.forEachIndexed { index, (mode, label) ->
                            SegmentedButton(
                                selected = state.blendMode == mode,
                                onClick = { onChange(state.copy(blendMode = mode)) },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = BLEND_MODE_OPTIONS.size),
                            ) {
                                Text(label)
                            }
                        }
                    }
                }

                SwitchRow("Always on", state.alwaysOn, { onChange(state.copy(alwaysOn = it)) })

                ColorHexField(
                    label = "Light color (#RRGGBB)",
                    value = colorIntToHex(state.lightColor),
                    onValueChange = { parseColorHex(it)?.let { c -> onChange(state.copy(lightColor = c)) } },
                    previewColor = colorIntToComposeColor(state.lightColor),
                )
                ColorHexField(
                    label = "Dark color (#RRGGBB)",
                    value = colorIntToHex(state.darkColor),
                    onValueChange = { parseColorHex(it)?.let { c -> onChange(state.copy(darkColor = c)) } },
                    previewColor = colorIntToComposeColor(state.darkColor),
                )
            }
        }
    }
}

@Composable
private fun DuotoneSwatch(
    preset: DuotonePreset,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val light = colorIntToComposeColor(preset.lightColor)
    val dark = colorIntToComposeColor(preset.darkColor)
    val ringColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant

    Column(
        modifier = Modifier
            .width(62.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .border(width = if (selected) 2.5.dp else 1.dp, color = ringColor, shape = CircleShape)
                .padding(if (selected) 4.dp else 2.dp)
                .clip(CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(color = dark)
                drawPath(
                    path = Path().apply {
                        moveTo(0f, 0f)
                        lineTo(size.width, 0f)
                        lineTo(0f, size.height)
                        close()
                    },
                    color = light,
                )
            }
            if (selected) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.45f),
                    contentColor = Color.White,
                    modifier = Modifier.size(22.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
        Text(
            text = preset.name,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun EventsSection(state: SettingsUiState, preferences: WallpaperPreferences) {
    val min = WallpaperPreferences.MIN_BLUR_TIMEOUT_MILLIS
    val max = WallpaperPreferences.MAX_BLUR_TIMEOUT_MILLIS
    val step = 5_000L
    val steps = ((max - min) / step).toInt()
    val sliderValue = ((state.blurTimeoutMillis - min) / step).coerceIn(0, steps.toLong()).toFloat()

    SettingsCard(
        title = "Events",
        description = "How blur responds to screen lock and idle time",
        iconVector = Icons.Rounded.Bolt,
        iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
        iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        SwitchRow(
            title = "Blur on screen lock",
            iconVector = Icons.Outlined.Lock,
            checked = state.blurOnScreenLock,
            onCheckedChange = preferences::setBlurOnScreenLock,
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SwitchRow(
                title = "Blur after timeout",
                subtitle = if (state.blurTimeoutEnabled) "After ${state.blurTimeoutMillis / 1000}s" else "Off",
                iconVector = Icons.Outlined.Timer,
                checked = state.blurTimeoutEnabled,
                onCheckedChange = preferences::setBlurTimeoutEnabled,
            )
            AnimatedVisibility(visible = state.blurTimeoutEnabled) {
                Slider(
                    value = sliderValue,
                    onValueChange = { raw ->
                        val next = min + raw.roundToInt().coerceIn(0, steps) * step
                        if (next != state.blurTimeoutMillis) preferences.setBlurTimeoutMillis(next)
                    },
                    valueRange = 0f..steps.toFloat(),
                    steps = (steps - 1).coerceAtLeast(0),
                )
            }
        }
    }
}
