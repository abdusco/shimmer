package dev.abdus.apps.shimmer.ui.settings

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.abdus.apps.shimmer.ui.ShimmerTheme

class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ShimmerTheme {
                SettingsScreen()
            }
        }
    }
}

@Composable
private fun SettingsScreen(viewModel: SettingsViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
        bottomBar = {
            NavigationBar {
                SettingsTab.entries.forEach { tab ->
                    val selected = state.selectedTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { viewModel.selectTab(tab) },
                        label = { Text(tab.label) },
                        icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = null) },
                    )
                }
            }
        },
    ) { paddingValues ->
        Crossfade(
            targetState = state.selectedTab,
            animationSpec = tween(180),
            label = "settings_tab_crossfade",
        ) { tab ->
            when (tab) {
                SettingsTab.SOURCES -> SourcesTab(contentPadding = paddingValues, state = state, viewModel = viewModel)
                SettingsTab.EFFECTS -> EffectsTab(contentPadding = paddingValues, state = state, preferences = viewModel.preferences)
                SettingsTab.GESTURES -> GesturesTab(contentPadding = paddingValues, settings = state.gestureSettings, onSetGestureAction = viewModel::setGestureAction)
            }
        }
    }
}

enum class SettingsTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    SOURCES("Sources", Icons.Filled.Folder, Icons.Outlined.Folder),
    EFFECTS("Effects", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    GESTURES("Gestures", Icons.Filled.TouchApp, Icons.Outlined.TouchApp),
}
