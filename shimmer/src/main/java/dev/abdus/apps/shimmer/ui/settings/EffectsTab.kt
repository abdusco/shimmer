package dev.abdus.apps.shimmer.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.outlined.Brightness4
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.RemoveRedEye
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.abdus.apps.shimmer.DUOTONE_PRESETS
import dev.abdus.apps.shimmer.DuotoneBlendMode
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
    modifier: Modifier = Modifier,
    state: SettingsUiState,
    preferences: WallpaperPreferences,
) {
    var localBlurAmount by remember(state.blurAmount) { mutableFloatStateOf(state.blurAmount) }

    DebouncedEffect(localBlurAmount, delayMillis = 300) { newValue ->
        if (newValue != state.blurAmount) preferences.setBlurAmount(newValue)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            SettingsCard(
                title = "Image Effects",
                description = "Adjust blur and dim effects applied to the wallpaper",
                iconVector = Icons.Outlined.Image,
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
                    title = "Effect transition duration",
                    durationMillis = state.effectTransitionDurationMillis,
                    onDurationChange = preferences::setEffectTransitionDurationMillis,
                    durationRange = 0L..3000L,
                    steps = 11,
                    icon = Icons.Outlined.Speed,
                )
            }
        }

        item {
            val grain = state.grainSettings
            SettingsCard(
                title = "Film grain",
                description = "Add a film grain texture effect to give images a vintage film look",
                iconPainter = painterResource(R.drawable.icon_grain),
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
            DuotoneSection(state.duotoneSettings, preferences::setDuotoneSettings)
        }

        item {
            val ca = state.chromaticAberration
            SettingsCard(
                title = "Chromatic aberration",
                description = "Create a colorful distortion effect when touching the wallpaper",
                iconVector = Icons.Outlined.RemoveRedEye,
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

@Composable
private fun DuotoneSection(state: DuotoneSettings, onChange: (DuotoneSettings) -> Unit) {
    SettingsCard(
        title = "Duotone effect",
        description = "Apply a two-color gradient effect that maps image colors to light and dark tones",
        iconPainter = painterResource(R.drawable.icon_filter),
        actionSlot = {
            Switch(checked = state.enabled, onCheckedChange = { onChange(state.copy(enabled = it)) })
        },
    ) {
        AnimatedVisibility(visible = state.enabled) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    var presetsExpanded by remember { mutableStateOf(false) }
                    Box(modifier = Modifier.weight(1f)) {
                        Button(onClick = { presetsExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Filled.Palette, null, tint = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.size(8.dp))
                            Text("Presets", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        DropdownMenu(
                            expanded = presetsExpanded,
                            modifier = Modifier.padding(horizontal = 8.dp),
                            onDismissRequest = { presetsExpanded = false },
                        ) {
                            Column(Modifier.size(280.dp, 400.dp).verticalScroll(rememberScrollState())) {
                                DUOTONE_PRESETS.forEachIndexed { index, preset ->
                                    DropdownMenuItem(
                                        text = {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Row {
                                                    Surface(Modifier.size(24.dp), color = colorIntToComposeColor(preset.darkColor)) {}
                                                    Surface(Modifier.size(24.dp), color = colorIntToComposeColor(preset.lightColor)) {}
                                                }
                                                Text(preset.name)
                                            }
                                        },
                                        onClick = {
                                            presetsExpanded = false
                                            onChange(state.copy(lightColor = preset.lightColor, darkColor = preset.darkColor, presetIndex = index))
                                        },
                                    )
                                }
                            }
                        }
                    }

                    var blendExpanded by remember { mutableStateOf(false) }
                    val blendLabel = BLEND_MODE_OPTIONS.firstOrNull { it.first == state.blendMode }?.second ?: "Normal"
                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedButton(onClick = { blendExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                            Icon(painterResource(R.drawable.icon_blend_mode), null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.size(8.dp))
                            Text("Blend: $blendLabel", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        SelectionDropdownMenu(
                            expanded = blendExpanded,
                            onDismissRequest = { blendExpanded = false },
                            options = BLEND_MODE_OPTIONS,
                            selected = state.blendMode,
                            onSelect = { onChange(state.copy(blendMode = it)) },
                        )
                    }
                }
            }
        }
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
        description = "Configure how the wallpaper responds to screen lock and unlock events",
        iconVector = Icons.Rounded.Bolt,
    ) {
        SwitchRow(
            title = "Blur on screen lock",
            iconVector = Icons.Outlined.Lock,
            checked = state.blurOnScreenLock,
            onCheckedChange = preferences::setBlurOnScreenLock,
        )
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
