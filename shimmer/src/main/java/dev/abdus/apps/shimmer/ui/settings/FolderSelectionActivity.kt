package dev.abdus.apps.shimmer.ui.settings

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import dev.abdus.apps.shimmer.Actions
import dev.abdus.apps.shimmer.FavoritesFolderResolver
import dev.abdus.apps.shimmer.ImageFolderRepository
import dev.abdus.apps.shimmer.SharedFolderResolver
import dev.abdus.apps.shimmer.WallpaperPreferences
import dev.abdus.apps.shimmer.ui.ShimmerTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ImageFolderUiModel(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val displayPath: String,
    val thumbnailUri: Uri?,
    val imageCount: Int,
    val enabled: Boolean,
    val isLocal: Boolean,
    val isScanning: Boolean,
)

fun ImageFolderRepository.Companion.FolderMetadata.toUiModel(
    uri: Uri,
    repository: ImageFolderRepository,
    displayNameOverride: String? = null,
) = ImageFolderUiModel(
    id = folderId,
    uri = uri,
    displayName = displayNameOverride ?: repository.getFolderDisplayName(uri),
    displayPath = repository.formatTreeUriPath(uri),
    thumbnailUri = thumbnailUri,
    imageCount = imageCount,
    enabled = isEnabled,
    isLocal = isLocal,
    isScanning = isScanning,
)

data class FolderSelectionUiState(
    val folders: List<ImageFolderUiModel> = emptyList(),
    val favoritesFolder: ImageFolderUiModel? = null,
    val sharedFolder: ImageFolderUiModel? = null,
    val isRefreshing: Boolean = false,
    val isLoading: Boolean = true,
)

class FolderSelectionActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = WallpaperPreferences.create(this)
        val repo = ImageFolderRepository.getInstance(this)
        val viewModel = ViewModelProvider(
            this,
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    FolderSelectionViewModel(repo, prefs) as T
            },
        )[FolderSelectionViewModel::class.java]

        setContent {
            ShimmerTheme {
                val uiState by viewModel.uiState.collectAsState()
                val scope = rememberCoroutineScope()
                val folderPicker = rememberFolderPicker()

                FolderSelectionScreen(
                    state = uiState,
                    onBackClick = { finish() },
                    onFolderClick = { id, name -> startActivity(FolderDetailActivity.createIntent(this, id, name)) },
                    onAddFolderClick = { scope.launch { folderPicker.pick()?.let(viewModel::addFolder) } },
                    onPickFavoritesClick = { scope.launch { folderPicker.pick()?.let(prefs::setFavoritesFolderUri) } },
                    onPickSharedClick = { scope.launch { folderPicker.pick()?.let(prefs::setSharedFolderUri) } },
                    onToggleFolder = viewModel::toggleFolderEnabled,
                    onRemoveFolder = viewModel::removeFolder,
                    onRefreshFolder = viewModel::refreshFolder,
                    onRefreshAll = viewModel::refreshAll,
                    onOpenFolderExternally = { Actions.openFolderInFileManager(this, it) },
                )
            }
        }
    }
}

class FolderSelectionViewModel(
    private val repository: ImageFolderRepository,
    preferences: WallpaperPreferences,
) : ViewModel() {
    private val _isRefreshing = MutableStateFlow(false)

    val uiState: StateFlow<FolderSelectionUiState> = combine(
        preferences.favoritesFolderUriFlow(),
        preferences.sharedFolderUriFlow(),
        repository.foldersMetadataFlow,
        _isRefreshing,
    ) { favoritesUri, sharedUri, metadata, refreshing ->
        withContext(Dispatchers.Default) {
            val effectiveFavUri = favoritesUri ?: FavoritesFolderResolver.getDefaultFavoritesUri()
            val effectiveSharedUri = sharedUri ?: SharedFolderResolver.getDefaultSharedUri()
            val all = metadata.map { (uri, meta) ->
                val name = when (uri) {
                    effectiveFavUri -> "Favorites"
                    effectiveSharedUri -> "Shared"
                    else -> null
                }
                meta.toUiModel(uri, repository, name)
            }
            FolderSelectionUiState(
                folders = all.filter { it.uri != effectiveFavUri && it.uri != effectiveSharedUri },
                favoritesFolder = all.find { it.uri == effectiveFavUri },
                sharedFolder = all.find { it.uri == effectiveSharedUri },
                isRefreshing = refreshing,
                isLoading = false,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FolderSelectionUiState())

    fun toggleFolderEnabled(uri: Uri, enabled: Boolean) { viewModelScope.launch { repository.toggleFolderEnabled(uri, enabled) } }
    fun removeFolder(uri: Uri) { viewModelScope.launch { repository.removeFolder(uri) } }
    fun refreshFolder(uri: Uri) { viewModelScope.launch { repository.refreshFolder(uri) } }
    fun addFolder(uri: Uri) { viewModelScope.launch { repository.addFolder(uri) } }

    fun refreshAll() {
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                repository.refreshEnabledFolders()
            } finally {
                _isRefreshing.value = false
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderSelectionScreen(
    state: FolderSelectionUiState,
    onBackClick: () -> Unit,
    onFolderClick: (Long, String) -> Unit,
    onAddFolderClick: () -> Unit,
    onPickFavoritesClick: () -> Unit,
    onPickSharedClick: () -> Unit,
    onToggleFolder: (Uri, Boolean) -> Unit,
    onRemoveFolder: (Uri) -> Unit,
    onRefreshFolder: (Uri) -> Unit,
    onOpenFolderExternally: (Uri) -> Unit,
    onRefreshAll: () -> Unit,
) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("Image Folders") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    var menuExpanded by remember { mutableStateOf(false) }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More options")
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            modifier = Modifier.padding(horizontal = 8.dp),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            DropdownMenuItem(
                                text = { Text("Refresh all") },
                                onClick = { onRefreshAll(); menuExpanded = false },
                                leadingIcon = {
                                    if (state.isRefreshing) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                                    else Icon(Icons.Default.Refresh, null)
                                },
                                enabled = !state.isRefreshing,
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                SectionHeader(
                    title = "Collections",
                    description = "Special folders for curated images",
                    iconVector = Icons.Default.Stars,
                )
            }

            listOfNotNull(
                state.favoritesFolder?.let { it to onPickFavoritesClick },
                state.sharedFolder?.let { it to onPickSharedClick },
            ).forEach { (folder, onPickLocation) ->
                item(key = folder.uri) {
                    FolderCard(
                        folder = folder,
                        onCardClick = { onFolderClick(folder.id, folder.displayName) },
                        onToggleEnabled = { onToggleFolder(folder.uri, it) },
                        menuContent = { closeMenu ->
                            FolderCommonMenuItems(folder, onOpenFolderExternally, onRefreshFolder, closeMenu)
                            DropdownMenuItem(
                                text = { Text("Change location") },
                                onClick = { onPickLocation(); closeMenu() },
                                leadingIcon = { Icon(Icons.Default.Edit, null) },
                            )
                        },
                    )
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
            item {
                SectionHeader(
                    title = "Local image folders",
                    description = "Select folders containing images",
                    iconVector = Icons.Default.Folder,
                    actionSlot = {
                        Button(onClick = onAddFolderClick) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Add")
                        }
                    },
                )
            }

            when {
                state.isLoading -> item {
                    Box(Modifier.fillMaxWidth().padding(16.dp), Alignment.Center) { CircularProgressIndicator() }
                }
                state.folders.isEmpty() -> item {
                    ElevatedCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                        Column(
                            Modifier.fillMaxWidth().padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Icon(Icons.Default.Folder, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("No folders selected", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                "Add a folder to display your own images",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
                else -> items(state.folders, key = { it.uri }) { folder ->
                    FolderCard(
                        folder = folder,
                        onCardClick = { onFolderClick(folder.id, folder.displayName) },
                        onToggleEnabled = { onToggleFolder(folder.uri, it) },
                        menuContent = { closeMenu ->
                            FolderCommonMenuItems(folder, onOpenFolderExternally, onRefreshFolder, closeMenu)
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Remove") },
                                onClick = { onRemoveFolder(folder.uri); closeMenu() },
                                leadingIcon = { Icon(Icons.Default.Delete, null) },
                                colors = MenuDefaults.itemColors(
                                    textColor = MaterialTheme.colorScheme.error,
                                    leadingIconColor = MaterialTheme.colorScheme.error,
                                ),
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderCommonMenuItems(
    folder: ImageFolderUiModel,
    onOpenFolderExternally: (Uri) -> Unit,
    onRefreshFolder: (Uri) -> Unit,
    closeMenu: () -> Unit,
) {
    if (folder.isLocal) {
        DropdownMenuItem(
            text = { Text("Open in File Manager") },
            onClick = { onOpenFolderExternally(folder.uri); closeMenu() },
            leadingIcon = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, null) },
        )
    }
    DropdownMenuItem(
        text = { Text("Force rescan") },
        onClick = { onRefreshFolder(folder.uri); closeMenu() },
        leadingIcon = { Icon(Icons.Default.Refresh, null) },
    )
}

@Composable
private fun FolderCard(
    folder: ImageFolderUiModel,
    onCardClick: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    menuContent: @Composable ColumnScope.(() -> Unit) -> Unit,
) {
    val alpha = if (folder.enabled) 1f else 0.6f
    val filter = remember(folder.enabled, folder.isScanning) {
        when {
            folder.isScanning -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.3f) })
            !folder.enabled -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
            else -> null
        }
    }
    var menuExpanded by remember { mutableStateOf(false) }

    ElevatedCard(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { onCardClick() },
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(Modifier.size(96.dp), shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                Box(Modifier.fillMaxSize()) {
                    if (folder.thumbnailUri != null) {
                        AsyncImage(
                            modifier = Modifier.fillMaxSize(),
                            model = folder.thumbnailUri,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            colorFilter = filter,
                            alpha = if (folder.isScanning) 0.5f else 1f,
                        )
                    } else {
                        Box(Modifier.fillMaxSize(), Alignment.Center) {
                            Icon(Icons.Default.Folder, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (folder.isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp).align(Alignment.Center),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(folder.displayName, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface.copy(alpha), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(folder.displayPath, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha), maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(if (folder.imageCount == 1) "1 image" else "${folder.imageCount} images", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary.copy(alpha))
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Switch(checked = folder.enabled, onCheckedChange = onToggleEnabled)
                Box {
                    IconButton(onClick = { menuExpanded = true }) { Icon(Icons.Default.MoreVert, "Options") }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        modifier = Modifier.padding(horizontal = 8.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        menuContent { menuExpanded = false }
                    }
                }
            }
        }
    }
}
