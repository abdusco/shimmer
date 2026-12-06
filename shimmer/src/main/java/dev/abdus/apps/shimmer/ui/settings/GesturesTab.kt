package dev.abdus.apps.shimmer.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.abdus.apps.shimmer.GestureAction
import dev.abdus.apps.shimmer.GestureSettings
import dev.abdus.apps.shimmer.R
import dev.abdus.apps.shimmer.TapGesture

private val GESTURE_ACTION_OPTIONS = listOf(
    GestureAction.TOGGLE_BLUR to "Toggle blur",
    GestureAction.ADD_TO_FAVORITES to "Add to favorites",
    GestureAction.RANDOM_DUOTONE to "Random duotone",
    GestureAction.NEXT_IMAGE to "Next image",
    GestureAction.NONE to "None",
)

@Composable
fun GesturesTab(
    contentPadding: PaddingValues,
    settings: GestureSettings,
    onSetGestureAction: (TapGesture, GestureAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = settingsContentPadding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            TabHeader(
                title = "Gestures",
                subtitle = "Multi-touch shortcuts on the wallpaper",
            )
        }
        item {
            SettingsCard(
                title = "Tap Actions",
                description = "Assign quick actions to tap gestures",
                iconVector = Icons.Outlined.TouchApp,
                iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                GestureActionRow(
                    title = "Triple tap (1 finger)",
                    iconPainter = painterResource(R.drawable.icon_one_finger),
                    action = settings.tripleTapAction,
                    onActionChange = { onSetGestureAction(TapGesture.TRIPLE_TAP, it) },
                )
                GestureActionRow(
                    title = "Double tap (2 fingers)",
                    iconPainter = painterResource(R.drawable.icon_two_fingers),
                    action = settings.twoFingerDoubleTapAction,
                    onActionChange = { onSetGestureAction(TapGesture.TWO_FINGER_DOUBLE_TAP, it) },
                )
                GestureActionRow(
                    title = "Double tap (3 fingers)",
                    iconPainter = painterResource(R.drawable.icon_three_fingers),
                    action = settings.threeFingerDoubleTapAction,
                    onActionChange = { onSetGestureAction(TapGesture.THREE_FINGER_DOUBLE_TAP, it) },
                )
            }
        }
    }
}

@Composable
private fun GestureActionRow(
    title: String,
    iconPainter: Painter,
    action: GestureAction,
    onActionChange: (GestureAction) -> Unit,
) {
    val actionLabel = remember(action) { GESTURE_ACTION_OPTIONS.firstOrNull { it.first == action }?.second ?: "None" }
    var expanded by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Icon(iconPainter, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.size(10.dp))
                Text(text = title, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.size(8.dp))
            Box {
                FilledTonalButton(
                    onClick = { expanded = true },
                    shape = CircleShape,
                    contentPadding = PaddingValues(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                ) {
                    Text(actionLabel, style = MaterialTheme.typography.labelMedium)
                    Icon(
                        if (expanded) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
                SelectionDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    options = GESTURE_ACTION_OPTIONS,
                    selected = action,
                    onSelect = onActionChange,
                )
            }
        }
    }
}
