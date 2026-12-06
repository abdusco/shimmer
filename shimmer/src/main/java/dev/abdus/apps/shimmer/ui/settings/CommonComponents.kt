package dev.abdus.apps.shimmer.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun <T> DebouncedEffect(value: T, delayMillis: Long = 500, onDebounced: suspend (T) -> Unit) {
    LaunchedEffect(value) {
        delay(delayMillis)
        onDebounced(value)
    }
}

@Composable
fun SettingsCard(
    title: String,
    description: String,
    iconVector: ImageVector? = null,
    iconPainter: Painter? = null,
    actionSlot: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    ElevatedCard(shape = RoundedCornerShape(16.dp)) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SectionHeader(
                title = title,
                description = description,
                iconVector = iconVector,
                iconPainter = iconPainter,
                actionSlot = actionSlot,
            )
            content()
        }
    }
}

@Composable
fun SectionHeader(
    modifier: Modifier = Modifier,
    title: String,
    description: String,
    actionSlot: (@Composable () -> Unit)? = null,
    iconPainter: Painter? = null,
    iconVector: ImageVector? = null,
) {
    Row(
        verticalAlignment = Alignment.Top,
        modifier = modifier.padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when {
                    iconVector != null -> Icon(iconVector, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    iconPainter != null -> Icon(iconPainter, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    else -> Icon(Icons.Outlined.Settings, null, tint = Color.Transparent)
                }
                Text(text = title, style = MaterialTheme.typography.titleMedium, softWrap = true)
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                softWrap = true,
            )
        }
        actionSlot?.invoke()
    }
}

@Composable
fun SwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
    iconVector: ImageVector? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
            if (iconVector != null) {
                Icon(iconVector, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column {
                Text(text = title, style = MaterialTheme.typography.bodyMedium)
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun <T> SelectionDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = Modifier.padding(horizontal = 8.dp),
        shape = RoundedCornerShape(16.dp),
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            DropdownMenuItem(
                text = {
                    Text(
                        text = label,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                },
                onClick = {
                    onDismissRequest()
                    onSelect(value)
                },
                leadingIcon = if (isSelected) {
                    { Icon(Icons.Default.Check, null, modifier = Modifier.size(18.dp)) }
                } else null,
            )
        }
    }
}

@Composable
fun PercentSlider(
    title: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    icon: (@Composable () -> Unit)? = null,
    iconVector: ImageVector? = null,
    iconPainter: Painter? = null,
    enabled: Boolean = true,
    steps: Int = 19,
    labelFormatter: (Float) -> String = { "${(it * 100).roundToInt()}%" },
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when {
                icon != null -> icon()
                iconVector != null -> Icon(iconVector, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                iconPainter != null -> Icon(iconPainter, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(text = "$title: ${labelFormatter(value)}", style = MaterialTheme.typography.bodyMedium)
        }
        Slider(value = value, onValueChange = onValueChange, enabled = enabled, steps = steps, valueRange = 0f..1f)
    }
}

@Composable
fun DurationSlider(
    title: String,
    durationMillis: Long,
    onDurationChange: (Long) -> Unit,
    durationRange: LongRange,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    steps: Int = 19,
) {
    val min = durationRange.first.toFloat()
    val span = (durationRange.last - durationRange.first).toFloat()
    val sliderValue = ((durationMillis - min) / span).coerceIn(0f, 1f)
    fun toDuration(v: Float) = (v * span + min).roundToInt().toLong().coerceIn(durationRange.first, durationRange.last)

    PercentSlider(
        title = title,
        iconVector = icon,
        value = sliderValue,
        onValueChange = { onDurationChange(toDuration(it)) },
        enabled = enabled,
        steps = steps,
        labelFormatter = { formatDurationMs(toDuration(it)) },
    )
}

fun formatDurationMs(millis: Long): String = when {
    millis == 0L -> "0s"
    millis < 1000L -> "${millis}ms"
    millis % 1000L == 0L -> "${millis / 1000L}s"
    else -> "${millis / 1000.0}s"
}

@Composable
fun ColorHexField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    previewColor: Color,
) {
    var localValue by remember { mutableStateOf(value.uppercase()) }
    var lastValidSent by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(value) {
        val parent = value.uppercase()
        if (isValidHexColor(parent) && parent != lastValidSent) {
            localValue = parent
            lastValidSent = parent
        } else if (parent.isEmpty() && localValue.isNotEmpty()) {
            localValue = ""
            lastValidSent = ""
        }
    }

    val normalized = localValue.uppercase()
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            modifier = Modifier.weight(1f),
            value = normalized,
            onValueChange = { raw ->
                val upper = raw.uppercase()
                localValue = upper
                onValueChange(upper)
                if (isValidHexColor(upper)) lastValidSent = upper
            },
            label = { Text(label) },
            singleLine = true,
            isError = normalized.isNotEmpty() && !isValidHexColor(normalized),
        )
        Spacer(Modifier.width(12.dp))
        Surface(modifier = Modifier.size(40.dp), color = previewColor, shape = RoundedCornerShape(8.dp), shadowElevation = 2.dp) {}
    }
}

fun colorIntToHex(color: Int): String = String.format("#%06X", 0xFFFFFF and color)

fun isValidHexColor(value: String): Boolean =
    HEX_COLOR_REGEX.matches(if (value.startsWith("#")) value else "#$value")

fun parseColorHex(value: String): Int? =
    value.takeIf { it.isNotBlank() }?.let { raw ->
        runCatching { (if (raw.startsWith("#")) raw else "#$raw").toColorInt() }.getOrNull()
    }

private val HEX_COLOR_REGEX = "^#[0-9A-Fa-f]{6}$".toRegex()

fun colorIntToComposeColor(colorInt: Int): Color = Color(colorInt.toLong() and 0xFFFFFFFFL)
