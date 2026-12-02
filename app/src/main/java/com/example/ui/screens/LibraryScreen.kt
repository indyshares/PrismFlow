package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.TableRows
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.example.R
import com.example.data.db.DownloadEntity
import com.example.data.db.LibraryFolderEntity
import com.example.data.model.DownloadMode
import com.example.data.model.formatBytes
import com.example.data.model.formatDuration
import com.example.engine.DeckId
import com.example.ui.LibrarySortField
import com.example.ui.LibraryViewMode
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.PlatformBadge
import com.example.ui.lStr
import com.example.ui.theme.LocalLiquidExtras
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private sealed interface DeleteTarget {
    data class MediaItems(val ids: List<Long>) : DeleteTarget
    data class FolderItem(val folder: LibraryFolderEntity) : DeleteTarget
}

private sealed interface RenameTarget {
    data class MediaItem(val entity: DownloadEntity) : RenameTarget
    data class FolderItem(val folder: LibraryFolderEntity) : RenameTarget
}

@Composable
fun LibraryScreen(
    completedItems: List<DownloadEntity>,
    folders: List<LibraryFolderEntity>,
    viewMode: LibraryViewMode,
    sortField: LibrarySortField,
    onViewModeChange: (LibraryViewMode) -> Unit,
    onSortFieldChange: (LibrarySortField) -> Unit,
    onPlayItem: (DownloadEntity) -> Unit,
    onShareItems: (List<DownloadEntity>) -> Unit,
    onDeleteItems: (List<Long>) -> Unit,
    onRenameItem: (DownloadEntity, String) -> Unit,
    onCreateFolder: (String, Long?) -> Unit,
    onRenameFolder: (Long, String) -> Unit,
    onDeleteFolder: (Long) -> Unit,
    onMoveItemsToFolder: (List<Long>, Long?) -> Unit,
    onUpdateItemPosition: (Long, Float, Float) -> Unit,
    onUpdateFolderPosition: (Long, Float, Float) -> Unit,
    onTidyPositions: () -> Unit,
    onSendToAudioLab: (DownloadEntity) -> Unit = {},
    onOpenInBatchCutter: (DownloadEntity) -> Unit = {},
    onLoadToDjDeck: (DeckId, DownloadEntity) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val extras = LocalLiquidExtras.current
    var searchQuery by remember { mutableStateOf("") }
    var filterTab by rememberSaveable { mutableStateOf(0) }
    var currentFolderId by rememberSaveable { mutableStateOf<Long?>(null) }

    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedItemIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    var showSortMenu by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<DeleteTarget?>(null) }
    var renameTarget by remember { mutableStateOf<RenameTarget?>(null) }
    var moveTargetIds by remember { mutableStateOf<List<Long>?>(null) }
    var propertiesItem by remember { mutableStateOf<DownloadEntity?>(null) }

    val folderMap = remember(folders) { folders.associateBy { it.id } }

    // If the currently viewed folder was deleted externally, walk up safely
    val activeFolder = currentFolderId?.let { folderMap[it] }
    if (currentFolderId != null && activeFolder == null) {
        currentFolderId = null
    }

    // Build Breadcrumb trail from Root -> current folder
    val breadcrumbs = remember(currentFolderId, folderMap) {
        val list = mutableListOf<LibraryFolderEntity>()
        var cursor = currentFolderId?.let { folderMap[it] }
        var guard = 0
        while (cursor != null && guard < 16) {
            list.add(0, cursor)
            cursor = cursor.parentFolderId?.let { folderMap[it] }
            guard++
        }
        list
    }

    // Back button behavior: clear selection first, otherwise navigate up folder tree
    BackHandler(enabled = isSelectionMode || currentFolderId != null) {
        when {
            isSelectionMode -> {
                isSelectionMode = false
                selectedItemIds = emptySet()
            }
            currentFolderId != null -> {
                currentFolderId = activeFolder?.parentFolderId
            }
        }
    }

    val visibleFolders = remember(folders, currentFolderId, searchQuery, sortField) {
        val base = if (searchQuery.isNotBlank()) {
            folders.filter { it.name.contains(searchQuery, ignoreCase = true) }
        } else {
            folders.filter { it.parentFolderId == currentFolderId }
        }
        when (sortField) {
            LibrarySortField.NAME_DESC -> base.sortedByDescending { it.name.lowercase() }
            LibrarySortField.DATE_DESC -> base.sortedByDescending { it.updatedAt }
            LibrarySortField.DATE_ASC -> base.sortedBy { it.updatedAt }
            else -> base.sortedBy { it.name.lowercase() }
        }
    }

    val filteredItems = remember(completedItems, currentFolderId, searchQuery, filterTab, sortField) {
        val base = completedItems.filter { item ->
            val matchesFolder = if (searchQuery.isNotBlank()) true else item.folderId == currentFolderId
            val matchesTab = when (filterTab) {
                1 -> item.mode != DownloadMode.AUDIO_ONLY
                2 -> item.mode == DownloadMode.AUDIO_ONLY
                else -> true
            }
            val matchesQuery = searchQuery.isBlank() ||
                item.title.contains(searchQuery, ignoreCase = true) ||
                item.uploader.contains(searchQuery, ignoreCase = true) ||
                item.platform.displayName.contains(searchQuery, ignoreCase = true) ||
                item.displayCodecLabel.contains(searchQuery, ignoreCase = true)
            matchesFolder && matchesTab && matchesQuery
        }
        when (sortField) {
            LibrarySortField.DATE_DESC -> base.sortedByDescending { it.updatedAt }
            LibrarySortField.DATE_ASC -> base.sortedBy { it.updatedAt }
            LibrarySortField.NAME_ASC -> base.sortedBy { it.title.lowercase() }
            LibrarySortField.NAME_DESC -> base.sortedByDescending { it.title.lowercase() }
            LibrarySortField.SIZE_DESC -> base.sortedByDescending { it.fileSizeBytes }
            LibrarySortField.TYPE_ASC -> base.sortedBy { fileExtensionLabel(it) }
        }
    }

    val folderChildCounts = remember(completedItems, folders) {
        val map = mutableMapOf<Long, Int>()
        completedItems.forEach { item ->
            item.folderId?.let { fid -> map[fid] = (map[fid] ?: 0) + 1 }
        }
        folders.forEach { f ->
            f.parentFolderId?.let { pid -> map[pid] = (map[pid] ?: 0) + 1 }
        }
        map
    }

    fun toggleSelect(id: Long) {
        isSelectionMode = true
        selectedItemIds = if (id in selectedItemIds) {
            (selectedItemIds - id).also { if (it.isEmpty()) isSelectionMode = false }
        } else {
            selectedItemIds + id
        }
    }

    fun clearSelection() {
        isSelectionMode = false
        selectedItemIds = emptySet()
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 1. Search Bar + Explorer Quick Action Buttons (+Group, Sort, Select)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("library_search_field"),
                    shape = RoundedCornerShape(999.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = extras.glassContainer,
                        unfocusedContainerColor = extras.glassContainer,
                        focusedBorderColor = extras.accentPrimary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.Search,
                            contentDescription = null,
                            tint = extras.accentPrimary
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    placeholder = {
                        Text(
                            lStr(R.string.library_search_hint),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true
                )

                ExplorerToolbarIconButton(
                    icon = Icons.Rounded.CreateNewFolder,
                    contentDescription = lStr(R.string.lib_new_folder),
                    tint = extras.accentSecondary,
                    testTag = "library_new_folder_button",
                    onClick = { showCreateFolderDialog = true }
                )

                Box {
                    ExplorerToolbarIconButton(
                        icon = Icons.Rounded.SwapVert,
                        contentDescription = lStr(R.string.lib_sort_label),
                        tint = MaterialTheme.colorScheme.onSurface,
                        testTag = "library_sort_button",
                        onClick = { showSortMenu = true }
                    )
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false },
                        containerColor = extras.glassDock
                    ) {
                        listOf(
                            LibrarySortField.DATE_DESC to R.string.lib_sort_date,
                            LibrarySortField.DATE_ASC to R.string.lib_sort_date_asc,
                            LibrarySortField.NAME_ASC to R.string.lib_sort_name,
                            LibrarySortField.NAME_DESC to R.string.lib_sort_name_desc,
                            LibrarySortField.SIZE_DESC to R.string.lib_sort_size,
                            LibrarySortField.TYPE_ASC to R.string.lib_sort_type
                        ).forEach { (field, labelRes) ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = lStr(labelRes),
                                        fontWeight = if (sortField == field) FontWeight.Bold else FontWeight.Normal,
                                        color = if (sortField == field) extras.accentPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = {
                                    onSortFieldChange(field)
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }

                ExplorerToolbarIconButton(
                    icon = if (isSelectionMode) Icons.Rounded.Close else Icons.Rounded.SelectAll,
                    contentDescription = if (isSelectionMode) lStr(R.string.lib_cancel_select) else lStr(R.string.lib_select),
                    tint = if (isSelectionMode) extras.accentPrimary else MaterialTheme.colorScheme.onSurface,
                    highlighted = isSelectionMode,
                    testTag = "library_select_mode_button",
                    onClick = {
                        if (isSelectionMode) {
                            clearSelection()
                        } else {
                            isSelectionMode = true
                        }
                    }
                )
            }

            // 2. Windows Explorer Address / Breadcrumb Bar + View Mode Switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (currentFolderId != null) {
                        IconButton(
                            onClick = { currentFolderId = activeFolder?.parentFolderId },
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("library_up_folder_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Up folder",
                                tint = extras.accentPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    BreadcrumbPill(
                        label = lStr(R.string.lib_root_folder),
                        isCurrent = currentFolderId == null,
                        onClick = { currentFolderId = null }
                    )

                    breadcrumbs.forEachIndexed { idx, folder ->
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        BreadcrumbPill(
                            label = folder.name,
                            isCurrent = idx == breadcrumbs.lastIndex,
                            onClick = { currentFolderId = folder.id }
                        )
                    }
                }
            }

            // 3. Filter Pills + 4 View Modes (Grid Card / List / Table / Free Position)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(
                    0 to lStr(R.string.filter_all_count, filteredItems.size + visibleFolders.size),
                    1 to lStr(R.string.filter_video),
                    2 to lStr(R.string.filter_audio)
                ).forEach { (tabIdx, title) ->
                    val selected = filterTab == tabIdx
                    FilterChip(
                        selected = selected,
                        onClick = { filterTab = tabIdx },
                        shape = RoundedCornerShape(999.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            containerColor = extras.glassContainer,
                            labelColor = MaterialTheme.colorScheme.onSurface
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = MaterialTheme.colorScheme.outline,
                            selectedBorderColor = extras.accentPrimary
                        ),
                        label = { Text(title, maxLines = 1) }
                    )
                }

                Spacer(Modifier.width(4.dp))

                ViewModeChip(
                    selected = viewMode == LibraryViewMode.GRID,
                    icon = Icons.Rounded.GridView,
                    label = lStr(R.string.lib_view_grid),
                    testTag = "lib_view_grid",
                    onClick = { onViewModeChange(LibraryViewMode.GRID) }
                )
                ViewModeChip(
                    selected = viewMode == LibraryViewMode.LIST,
                    icon = Icons.AutoMirrored.Rounded.List,
                    label = lStr(R.string.lib_view_list),
                    testTag = "lib_view_list",
                    onClick = { onViewModeChange(LibraryViewMode.LIST) }
                )
                ViewModeChip(
                    selected = viewMode == LibraryViewMode.TABLE,
                    icon = Icons.Rounded.TableRows,
                    label = lStr(R.string.lib_view_table),
                    testTag = "lib_view_table",
                    onClick = { onViewModeChange(LibraryViewMode.TABLE) }
                )
                ViewModeChip(
                    selected = viewMode == LibraryViewMode.FREE_POSITION,
                    icon = Icons.Rounded.OpenWith,
                    label = lStr(R.string.lib_view_free),
                    testTag = "lib_view_free",
                    onClick = { onViewModeChange(LibraryViewMode.FREE_POSITION) }
                )
            }

            // 4. Multi-Select Explorer Action Bar (replaces old Clear button)
            AnimatedVisibility(visible = isSelectionMode) {
                val allVisibleIds = remember(filteredItems) { filteredItems.map { it.id }.toSet() }
                val allSelected = allVisibleIds.isNotEmpty() && selectedItemIds.containsAll(allVisibleIds)
                val selectedEntities = remember(completedItems, selectedItemIds) {
                    completedItems.filter { it.id in selectedItemIds }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("library_multi_action_bar"),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (extras.isDark) 0.86f else 0.94f),
                    border = BorderStroke(1.2.dp, extras.accentPrimary)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = lStr(R.string.lib_selected_count, selectedItemIds.size),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )

                        TextButton(
                            onClick = {
                                selectedItemIds = if (allSelected) emptySet() else allVisibleIds
                            }
                        ) {
                            Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(lStr(R.string.lib_select_all), fontWeight = FontWeight.Bold)
                        }

                        TextButton(
                            enabled = selectedItemIds.isNotEmpty(),
                            onClick = { moveTargetIds = selectedItemIds.toList() }
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.DriveFileMove, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(lStr(R.string.lib_move_to_folder), fontWeight = FontWeight.SemiBold)
                        }

                        if (selectedEntities.size == 1) {
                            TextButton(
                                onClick = { renameTarget = RenameTarget.MediaItem(selectedEntities.first()) }
                            ) {
                                Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(lStr(R.string.lib_rename), fontWeight = FontWeight.SemiBold)
                            }
                        }

                        TextButton(
                            enabled = selectedEntities.isNotEmpty(),
                            onClick = { onShareItems(selectedEntities) }
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(lStr(R.string.player_share), fontWeight = FontWeight.SemiBold)
                        }

                        TextButton(
                            enabled = selectedItemIds.isNotEmpty(),
                            onClick = { deleteTarget = DeleteTarget.MediaItems(selectedItemIds.toList()) },
                            modifier = Modifier.testTag("library_batch_delete_button")
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = extras.statusError,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                lStr(R.string.lib_delete_device),
                                color = extras.statusError,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 5. Explorer Main Viewport (4 View Modes + Empty State)
            if (visibleFolders.isEmpty() && filteredItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(top = 12.dp, bottom = 92.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LiquidGlassCard(
                        cornerRadius = 26.dp,
                        highlightAccent = extras.accentSecondary,
                        contentPadding = PaddingValues(26.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(extras.accentSecondary.copy(alpha = if (extras.isDark) 0.18f else 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FolderOpen,
                                    contentDescription = null,
                                    tint = extras.accentSecondary,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                            Text(
                                text = lStr(R.string.empty_library_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = lStr(R.string.empty_library_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    when (viewMode) {
                        LibraryViewMode.GRID -> {
                            ExplorerGridView(
                                folders = visibleFolders,
                                items = filteredItems,
                                folderChildCounts = folderChildCounts,
                                isSelectionMode = isSelectionMode,
                                selectedIds = selectedItemIds,
                                onOpenFolder = { currentFolderId = it.id },
                                onRenameFolder = { renameTarget = RenameTarget.FolderItem(it) },
                                onDeleteFolder = { deleteTarget = DeleteTarget.FolderItem(it) },
                                onPlayItem = onPlayItem,
                                onToggleSelect = ::toggleSelect,
                                onShareItem = { onShareItems(listOf(it)) },
                                onRenameItem = { renameTarget = RenameTarget.MediaItem(it) },
                                onMoveItem = { moveTargetIds = listOf(it.id) },
                                onDeleteItem = { deleteTarget = DeleteTarget.MediaItems(listOf(it.id)) },
                                onShowProperties = { propertiesItem = it },
                                onSendToAudioLab = onSendToAudioLab,
                                onOpenInBatchCutter = onOpenInBatchCutter,
                                onLoadToDjDeck = onLoadToDjDeck
                            )
                        }

                        LibraryViewMode.LIST -> {
                            ExplorerListView(
                                folders = visibleFolders,
                                items = filteredItems,
                                folderChildCounts = folderChildCounts,
                                isSelectionMode = isSelectionMode,
                                selectedIds = selectedItemIds,
                                onOpenFolder = { currentFolderId = it.id },
                                onRenameFolder = { renameTarget = RenameTarget.FolderItem(it) },
                                onDeleteFolder = { deleteTarget = DeleteTarget.FolderItem(it) },
                                onPlayItem = onPlayItem,
                                onToggleSelect = ::toggleSelect,
                                onShareItem = { onShareItems(listOf(it)) },
                                onRenameItem = { renameTarget = RenameTarget.MediaItem(it) },
                                onMoveItem = { moveTargetIds = listOf(it.id) },
                                onDeleteItem = { deleteTarget = DeleteTarget.MediaItems(listOf(it.id)) },
                                onShowProperties = { propertiesItem = it },
                                onSendToAudioLab = onSendToAudioLab,
                                onOpenInBatchCutter = onOpenInBatchCutter,
                                onLoadToDjDeck = onLoadToDjDeck
                            )
                        }

                        LibraryViewMode.TABLE -> {
                            ExplorerTableView(
                                folders = visibleFolders,
                                items = filteredItems,
                                folderChildCounts = folderChildCounts,
                                sortField = sortField,
                                isSelectionMode = isSelectionMode,
                                selectedIds = selectedItemIds,
                                onSortChange = onSortFieldChange,
                                onOpenFolder = { currentFolderId = it.id },
                                onRenameFolder = { renameTarget = RenameTarget.FolderItem(it) },
                                onDeleteFolder = { deleteTarget = DeleteTarget.FolderItem(it) },
                                onPlayItem = onPlayItem,
                                onToggleSelect = ::toggleSelect,
                                onShareItem = { onShareItems(listOf(it)) },
                                onRenameItem = { renameTarget = RenameTarget.MediaItem(it) },
                                onMoveItem = { moveTargetIds = listOf(it.id) },
                                onDeleteItem = { deleteTarget = DeleteTarget.MediaItems(listOf(it.id)) },
                                onShowProperties = { propertiesItem = it },
                                onSendToAudioLab = onSendToAudioLab,
                                onOpenInBatchCutter = onOpenInBatchCutter,
                                onLoadToDjDeck = onLoadToDjDeck
                            )
                        }

                        LibraryViewMode.FREE_POSITION -> {
                            ExplorerFreePositionCanvas(
                                folders = visibleFolders,
                                items = filteredItems,
                                folderChildCounts = folderChildCounts,
                                isSelectionMode = isSelectionMode,
                                selectedIds = selectedItemIds,
                                onTidyPositions = onTidyPositions,
                                onOpenFolder = { currentFolderId = it.id },
                                onRenameFolder = { renameTarget = RenameTarget.FolderItem(it) },
                                onDeleteFolder = { deleteTarget = DeleteTarget.FolderItem(it) },
                                onUpdateFolderPos = onUpdateFolderPosition,
                                onPlayItem = onPlayItem,
                                onToggleSelect = ::toggleSelect,
                                onShareItem = { onShareItems(listOf(it)) },
                                onRenameItem = { renameTarget = RenameTarget.MediaItem(it) },
                                onMoveItem = { itemId, folderId ->
                                    onMoveItemsToFolder(listOf(itemId), folderId)
                                },
                                onRequestMoveDialog = { moveTargetIds = listOf(it.id) },
                                onDeleteItem = { deleteTarget = DeleteTarget.MediaItems(listOf(it.id)) },
                                onShowProperties = { propertiesItem = it },
                                onUpdateItemPos = onUpdateItemPosition,
                                onSendToAudioLab = onSendToAudioLab,
                                onOpenInBatchCutter = onOpenInBatchCutter,
                                onLoadToDjDeck = onLoadToDjDeck
                            )
                        }
                    }
                }
            }
        }
    }

    // ---- Dialogs ----

    if (showCreateFolderDialog) {
        var newName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            containerColor = extras.glassDock,
            title = { Text(lStr(R.string.lib_new_folder)) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = { Text(lStr(R.string.lib_folder_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = newName.trim().isNotEmpty(),
                    onClick = {
                        onCreateFolder(newName.trim(), currentFolderId)
                        showCreateFolderDialog = false
                    }
                ) {
                    Text(lStr(R.string.lib_btn_confirm), color = extras.accentPrimary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolderDialog = false }) {
                    Text(lStr(R.string.lib_btn_cancel))
                }
            }
        )
    }

    renameTarget?.let { target ->
        val initial = when (target) {
            is RenameTarget.MediaItem -> target.entity.title
            is RenameTarget.FolderItem -> target.folder.name
        }
        var draft by remember(target) { mutableStateOf(initial) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = extras.glassDock,
            title = {
                Text(
                    if (target is RenameTarget.FolderItem) lStr(R.string.lib_rename_folder)
                    else lStr(R.string.lib_rename)
                )
            },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text(lStr(R.string.lib_rename_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = draft.trim().isNotEmpty(),
                    onClick = {
                        when (target) {
                            is RenameTarget.MediaItem -> onRenameItem(target.entity, draft.trim())
                            is RenameTarget.FolderItem -> onRenameFolder(target.folder.id, draft.trim())
                        }
                        renameTarget = null
                    }
                ) {
                    Text(lStr(R.string.lib_btn_confirm), color = extras.accentPrimary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text(lStr(R.string.lib_btn_cancel))
                }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = extras.glassDock,
            title = {
                Text(
                    text = if (target is DeleteTarget.FolderItem) lStr(R.string.lib_delete_folder)
                    else lStr(R.string.lib_delete_confirm_title)
                )
            },
            text = {
                Text(
                    text = when (target) {
                        is DeleteTarget.MediaItems -> lStr(R.string.lib_delete_confirm_msg, target.ids.size)
                        is DeleteTarget.FolderItem -> lStr(R.string.lib_delete_folder_confirm_msg, target.folder.name)
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        when (target) {
                            is DeleteTarget.MediaItems -> {
                                onDeleteItems(target.ids)
                                selectedItemIds = selectedItemIds - target.ids.toSet()
                                if (selectedItemIds.isEmpty()) isSelectionMode = false
                            }
                            is DeleteTarget.FolderItem -> onDeleteFolder(target.folder.id)
                        }
                        deleteTarget = null
                    },
                    modifier = Modifier.testTag("confirm_delete_device_button")
                ) {
                    Text(
                        text = lStr(R.string.lib_delete_device),
                        color = extras.statusError,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text(lStr(R.string.lib_btn_cancel))
                }
            }
        )
    }

    moveTargetIds?.let { idsToMove ->
        AlertDialog(
            onDismissRequest = { moveTargetIds = null },
            containerColor = extras.glassDock,
            title = { Text(lStr(R.string.lib_move_to_folder)) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = extras.glassContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onMoveItemsToFolder(idsToMove, null)
                                moveTargetIds = null
                                clearSelection()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = extras.accentPrimary)
                            Text(
                                lStr(R.string.lib_root_folder),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    folders.forEach { folder ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = extras.glassContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onMoveItemsToFolder(idsToMove, folder.id)
                                    moveTargetIds = null
                                    clearSelection()
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.Folder, contentDescription = null, tint = extras.accentSecondary)
                                Text(
                                    folder.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        moveTargetIds = null
                        showCreateFolderDialog = true
                    }
                ) {
                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, tint = extras.accentSecondary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(lStr(R.string.lib_new_folder), color = extras.accentSecondary)
                }
            },
            dismissButton = {
                TextButton(onClick = { moveTargetIds = null }) {
                    Text(lStr(R.string.lib_btn_cancel))
                }
            }
        )
    }

    propertiesItem?.let { item ->
        AlertDialog(
            onDismissRequest = { propertiesItem = null },
            containerColor = extras.glassDock,
            title = {
                Text(
                    text = item.title,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PropertyLine(lStr(R.string.lib_prop_codec), item.displayCodecLabel)
                    PropertyLine(
                        lStr(R.string.lib_prop_size),
                        "${formatBytes(item.fileSizeBytes)} (${item.fileSizeBytes} B)"
                    )
                    if (item.durationSec > 0L) {
                        PropertyLine(lStr(R.string.lib_prop_duration), formatDuration(item.durationSec))
                    }
                    PropertyLine(lStr(R.string.lib_prop_modified), formatModifiedDateTime(item.updatedAt))
                    PropertyLine(lStr(R.string.lib_prop_path), item.outputFilePath ?: "Downloads/PrismFlow")
                    PropertyLine(lStr(R.string.lib_prop_source), item.url)
                }
            },
            confirmButton = {
                TextButton(onClick = { propertiesItem = null }) {
                    Text(lStr(R.string.lib_btn_close), color = extras.accentPrimary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ExplorerGridView(
    folders: List<LibraryFolderEntity>,
    items: List<DownloadEntity>,
    folderChildCounts: Map<Long, Int>,
    isSelectionMode: Boolean,
    selectedIds: Set<Long>,
    onOpenFolder: (LibraryFolderEntity) -> Unit,
    onRenameFolder: (LibraryFolderEntity) -> Unit,
    onDeleteFolder: (LibraryFolderEntity) -> Unit,
    onPlayItem: (DownloadEntity) -> Unit,
    onToggleSelect: (Long) -> Unit,
    onShareItem: (DownloadEntity) -> Unit,
    onRenameItem: (DownloadEntity) -> Unit,
    onMoveItem: (DownloadEntity) -> Unit,
    onDeleteItem: (DownloadEntity) -> Unit,
    onShowProperties: (DownloadEntity) -> Unit,
    onSendToAudioLab: (DownloadEntity) -> Unit,
    onOpenInBatchCutter: (DownloadEntity) -> Unit,
    onLoadToDjDeck: (DeckId, DownloadEntity) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(164.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(folders, key = { "folder_${it.id}" }) { folder ->
            ExplorerFolderGridCard(
                folder = folder,
                childCount = folderChildCounts[folder.id] ?: 0,
                onOpen = { onOpenFolder(folder) },
                onRename = { onRenameFolder(folder) },
                onDelete = { onDeleteFolder(folder) }
            )
        }

        items(items, key = { "media_${it.id}" }) { item ->
            val isSelected = item.id in selectedIds
            ExplorerMediaGridCard(
                item = item,
                isSelectionMode = isSelectionMode,
                isSelected = isSelected,
                onClick = { if (isSelectionMode) onToggleSelect(item.id) else onPlayItem(item) },
                onLongClick = { onToggleSelect(item.id) },
                onShare = { onShareItem(item) },
                onRename = { onRenameItem(item) },
                onMove = { onMoveItem(item) },
                onDelete = { onDeleteItem(item) },
                onShowProperties = { onShowProperties(item) },
                onSendToAudioLab = { onSendToAudioLab(item) },
                onOpenInBatchCutter = { onOpenInBatchCutter(item) },
                onLoadToDjDeck = { onLoadToDjDeck(it, item) }
            )
        }
    }
}

@Composable
private fun ExplorerListView(
    folders: List<LibraryFolderEntity>,
    items: List<DownloadEntity>,
    folderChildCounts: Map<Long, Int>,
    isSelectionMode: Boolean,
    selectedIds: Set<Long>,
    onOpenFolder: (LibraryFolderEntity) -> Unit,
    onRenameFolder: (LibraryFolderEntity) -> Unit,
    onDeleteFolder: (LibraryFolderEntity) -> Unit,
    onPlayItem: (DownloadEntity) -> Unit,
    onToggleSelect: (Long) -> Unit,
    onShareItem: (DownloadEntity) -> Unit,
    onRenameItem: (DownloadEntity) -> Unit,
    onMoveItem: (DownloadEntity) -> Unit,
    onDeleteItem: (DownloadEntity) -> Unit,
    onShowProperties: (DownloadEntity) -> Unit,
    onSendToAudioLab: (DownloadEntity) -> Unit,
    onOpenInBatchCutter: (DownloadEntity) -> Unit,
    onLoadToDjDeck: (DeckId, DownloadEntity) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(folders, key = { "folder_${it.id}" }) { folder ->
            ExplorerFolderRow(
                folder = folder,
                childCount = folderChildCounts[folder.id] ?: 0,
                onOpen = { onOpenFolder(folder) },
                onRename = { onRenameFolder(folder) },
                onDelete = { onDeleteFolder(folder) }
            )
        }

        items(items, key = { "media_${it.id}" }) { item ->
            val isSelected = item.id in selectedIds
            ExplorerMediaListCard(
                item = item,
                isSelectionMode = isSelectionMode,
                isSelected = isSelected,
                onClick = { if (isSelectionMode) onToggleSelect(item.id) else onPlayItem(item) },
                onLongClick = { onToggleSelect(item.id) },
                onShare = { onShareItem(item) },
                onRename = { onRenameItem(item) },
                onMove = { onMoveItem(item) },
                onDelete = { onDeleteItem(item) },
                onShowProperties = { onShowProperties(item) },
                onSendToAudioLab = { onSendToAudioLab(item) },
                onOpenInBatchCutter = { onOpenInBatchCutter(item) },
                onLoadToDjDeck = { onLoadToDjDeck(it, item) }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ExplorerTableView(
    folders: List<LibraryFolderEntity>,
    items: List<DownloadEntity>,
    folderChildCounts: Map<Long, Int>,
    sortField: LibrarySortField,
    isSelectionMode: Boolean,
    selectedIds: Set<Long>,
    onSortChange: (LibrarySortField) -> Unit,
    onOpenFolder: (LibraryFolderEntity) -> Unit,
    onRenameFolder: (LibraryFolderEntity) -> Unit,
    onDeleteFolder: (LibraryFolderEntity) -> Unit,
    onPlayItem: (DownloadEntity) -> Unit,
    onToggleSelect: (Long) -> Unit,
    onShareItem: (DownloadEntity) -> Unit,
    onRenameItem: (DownloadEntity) -> Unit,
    onMoveItem: (DownloadEntity) -> Unit,
    onDeleteItem: (DownloadEntity) -> Unit,
    onShowProperties: (DownloadEntity) -> Unit,
    onSendToAudioLab: (DownloadEntity) -> Unit,
    onOpenInBatchCutter: (DownloadEntity) -> Unit,
    onLoadToDjDeck: (DeckId, DownloadEntity) -> Unit
) {
    val extras = LocalLiquidExtras.current
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 92.dp),
        shape = RoundedCornerShape(20.dp),
        color = extras.glassContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Sortable Explorer Details Table Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isSelectionMode) {
                    Spacer(Modifier.width(28.dp))
                }
                TableColumnHeader(
                    text = lStr(R.string.lib_col_name),
                    active = sortField == LibrarySortField.NAME_ASC || sortField == LibrarySortField.NAME_DESC,
                    modifier = Modifier.weight(2.2f),
                    onClick = {
                        onSortChange(
                            if (sortField == LibrarySortField.NAME_ASC) LibrarySortField.NAME_DESC
                            else LibrarySortField.NAME_ASC
                        )
                    }
                )
                TableColumnHeader(
                    text = lStr(R.string.lib_col_type),
                    active = sortField == LibrarySortField.TYPE_ASC,
                    modifier = Modifier.weight(0.95f),
                    onClick = { onSortChange(LibrarySortField.TYPE_ASC) }
                )
                TableColumnHeader(
                    text = lStr(R.string.lib_col_size),
                    active = sortField == LibrarySortField.SIZE_DESC,
                    modifier = Modifier.weight(0.95f),
                    onClick = { onSortChange(LibrarySortField.SIZE_DESC) }
                )
                TableColumnHeader(
                    text = lStr(R.string.lib_col_modified),
                    active = sortField == LibrarySortField.DATE_DESC || sortField == LibrarySortField.DATE_ASC,
                    modifier = Modifier.weight(1.1f),
                    onClick = {
                        onSortChange(
                            if (sortField == LibrarySortField.DATE_DESC) LibrarySortField.DATE_ASC
                            else LibrarySortField.DATE_DESC
                        )
                    }
                )
                Spacer(Modifier.width(34.dp))
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(folders, key = { "tbl_folder_${it.id}" }) { folder ->
                    var menuExpanded by remember { mutableStateOf(false) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenFolder(folder) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isSelectionMode) {
                            Spacer(Modifier.width(28.dp))
                        }
                        Row(
                            modifier = Modifier.weight(2.2f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Folder, contentDescription = null, tint = extras.accentSecondary, modifier = Modifier.size(20.dp))
                            Text(
                                text = folder.name,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "Group",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(0.95f),
                            maxLines = 1
                        )
                        Text(
                            text = lStr(R.string.lib_folder_items_count, folderChildCounts[folder.id] ?: 0),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(0.95f),
                            maxLines = 1
                        )
                        Text(
                            text = formatShortDate(folder.updatedAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1.1f),
                            maxLines = 1
                        )
                        Box {
                            IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "Folder menu", modifier = Modifier.size(18.dp))
                            }
                            FolderContextMenu(
                                expanded = menuExpanded,
                                onDismiss = { menuExpanded = false },
                                onOpen = { onOpenFolder(folder) },
                                onRename = { onRenameFolder(folder) },
                                onDelete = { onDeleteFolder(folder) }
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                }

                items(items, key = { "tbl_media_${it.id}" }) { item ->
                    val isSelected = item.id in selectedIds
                    var menuExpanded by remember { mutableStateOf(false) }
                    val accent = if (item.mode == DownloadMode.AUDIO_ONLY) extras.accentSecondary else extras.accentPrimary
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                else Color.Transparent
                            )
                            .combinedClickable(
                                onClick = { if (isSelectionMode) onToggleSelect(item.id) else onPlayItem(item) },
                                onLongClick = { onToggleSelect(item.id) }
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isSelectionMode) {
                            Icon(
                                imageVector = if (isSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                contentDescription = null,
                                tint = if (isSelected) extras.accentPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(20.dp)
                                    .padding(end = 6.dp)
                            )
                        }
                        Row(
                            modifier = Modifier.weight(2.2f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = mediaTypeIcon(item),
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = fileExtensionLabel(item),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = accent,
                            modifier = Modifier.weight(0.95f),
                            maxLines = 1
                        )
                        Text(
                            text = formatBytes(item.fileSizeBytes),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(0.95f),
                            maxLines = 1
                        )
                        Text(
                            text = formatShortDate(item.updatedAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1.1f),
                            maxLines = 1
                        )
                        Box {
                            IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "File actions", modifier = Modifier.size(18.dp))
                            }
                            MediaItemContextMenu(
                                expanded = menuExpanded,
                                item = item,
                                onDismiss = { menuExpanded = false },
                                onPlay = { onPlayItem(item) },
                                onRename = { onRenameItem(item) },
                                onMove = { onMoveItem(item) },
                                onShare = { onShareItem(item) },
                                onProperties = { onShowProperties(item) },
                                onDelete = { onDeleteItem(item) },
                                onSendToAudioLab = { onSendToAudioLab(item) },
                                onOpenInBatchCutter = { onOpenInBatchCutter(item) },
                                onLoadToDjDeck = { onLoadToDjDeck(it, item) }
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ExplorerFreePositionCanvas(
    folders: List<LibraryFolderEntity>,
    items: List<DownloadEntity>,
    folderChildCounts: Map<Long, Int>,
    isSelectionMode: Boolean,
    selectedIds: Set<Long>,
    onTidyPositions: () -> Unit,
    onOpenFolder: (LibraryFolderEntity) -> Unit,
    onRenameFolder: (LibraryFolderEntity) -> Unit,
    onDeleteFolder: (LibraryFolderEntity) -> Unit,
    onUpdateFolderPos: (Long, Float, Float) -> Unit,
    onPlayItem: (DownloadEntity) -> Unit,
    onToggleSelect: (Long) -> Unit,
    onShareItem: (DownloadEntity) -> Unit,
    onRenameItem: (DownloadEntity) -> Unit,
    onMoveItem: (Long, Long) -> Unit,
    onRequestMoveDialog: (DownloadEntity) -> Unit,
    onDeleteItem: (DownloadEntity) -> Unit,
    onShowProperties: (DownloadEntity) -> Unit,
    onUpdateItemPos: (Long, Float, Float) -> Unit,
    onSendToAudioLab: (DownloadEntity) -> Unit,
    onOpenInBatchCutter: (DownloadEntity) -> Unit,
    onLoadToDjDeck: (DeckId, DownloadEntity) -> Unit
) {
    val extras = LocalLiquidExtras.current
    val density = LocalDensity.current
    val canvasWidthDp = 1080.dp
    val canvasHeightDp = 960.dp
    val canvasWidthPx = with(density) { canvasWidthDp.toPx() }
    val canvasHeightPx = with(density) { canvasHeightDp.toPx() }
    val tileWidthPx = with(density) { 112.dp.toPx() }
    val tileHeightPx = with(density) { 116.dp.toPx() }

    val hScroll = rememberScrollState()
    val vScroll = rememberScrollState()

    var hoveredDropFolderId by remember { mutableStateOf<Long?>(null) }
    val liveFolderPositions = remember { mutableMapOf<Long, Offset>() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 86.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = lStr(R.string.lib_free_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onTidyPositions,
                modifier = Modifier.testTag("library_tidy_positions_button")
            ) {
                Icon(Icons.Rounded.AutoAwesomeMosaic, contentDescription = null, tint = extras.accentPrimary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(lStr(R.string.lib_tidy_grid), color = extras.accentPrimary, fontWeight = FontWeight.Bold)
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(22.dp),
            color = extras.glassContainer.copy(alpha = if (extras.isDark) 0.72f else 0.85f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(hScroll)
                    .verticalScroll(vScroll)
            ) {
                Box(
                    modifier = Modifier
                        .size(canvasWidthDp, canvasHeightDp)
                ) {
                    val dotColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val step = 42.dp.toPx()
                        var x = step * 0.5f
                        while (x < size.width) {
                            var y = step * 0.5f
                            while (y < size.height) {
                                drawCircle(color = dotColor, radius = 1.6.dp.toPx(), center = Offset(x, y))
                                y += step
                            }
                            x += step
                        }
                    }

                    // Render draggable Folders first
                    folders.forEachIndexed { index, folder ->
                        val defaultCol = index % 4
                        val defaultRow = index / 4
                        val defaultX = with(density) { (18.dp + (defaultCol * 130).dp).toPx() }
                        val defaultY = with(density) { (18.dp + (defaultRow * 132).dp).toPx() }

                        var offsetX by remember(folder.id, folder.posX) {
                            mutableFloatStateOf(if (folder.posX >= 0f) folder.posX else defaultX)
                        }
                        var offsetY by remember(folder.id, folder.posY) {
                            mutableFloatStateOf(if (folder.posY >= 0f) folder.posY else defaultY)
                        }
                        var isDragging by remember { mutableStateOf(false) }
                        var menuOpen by remember { mutableStateOf(false) }

                        liveFolderPositions[folder.id] = Offset(offsetX, offsetY)

                        val isDropHover = hoveredDropFolderId == folder.id
                        Surface(
                            modifier = Modifier
                                .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                                .zIndex(if (isDragging) 12f else 1f)
                                .size(112.dp, 110.dp)
                                .pointerInput(folder.id) {
                                    detectDragGestures(
                                        onDragStart = { isDragging = true },
                                        onDragCancel = { isDragging = false },
                                        onDragEnd = {
                                            isDragging = false
                                            onUpdateFolderPos(folder.id, offsetX, offsetY)
                                        }
                                    ) { change, dragAmount ->
                                        change.consume()
                                        offsetX = (offsetX + dragAmount.x).coerceIn(0f, canvasWidthPx - tileWidthPx)
                                        offsetY = (offsetY + dragAmount.y).coerceIn(0f, canvasHeightPx - tileHeightPx)
                                        liveFolderPositions[folder.id] = Offset(offsetX, offsetY)
                                    }
                                }
                                .clip(RoundedCornerShape(18.dp))
                                .combinedClickable(
                                    onClick = { onOpenFolder(folder) },
                                    onLongClick = { menuOpen = true }
                                ),
                            shape = RoundedCornerShape(18.dp),
                            color = if (isDropHover) {
                                extras.accentSecondary.copy(alpha = 0.28f)
                            } else {
                                MaterialTheme.colorScheme.surface.copy(alpha = if (extras.isDark) 0.78f else 0.92f)
                            },
                            border = BorderStroke(
                                width = if (isDropHover || isDragging) 2.dp else 1.dp,
                                color = if (isDropHover || isDragging) extras.accentSecondary else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                            ),
                            shadowElevation = if (isDragging) 10.dp else 2.dp
                        ) {
                            Box(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                                IconButton(
                                    onClick = { menuOpen = true },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(28.dp)
                                ) {
                                    Icon(Icons.Rounded.MoreVert, contentDescription = "Folder menu", modifier = Modifier.size(16.dp))
                                }
                                FolderContextMenu(
                                    expanded = menuOpen,
                                    onDismiss = { menuOpen = false },
                                    onOpen = { onOpenFolder(folder) },
                                    onRename = { onRenameFolder(folder) },
                                    onDelete = { onDeleteFolder(folder) }
                                )

                                Column(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(top = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Folder,
                                        contentDescription = folder.name,
                                        tint = extras.accentSecondary,
                                        modifier = Modifier.size(38.dp)
                                    )
                                    Text(
                                        text = folder.name,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = lStr(R.string.lib_folder_items_count, folderChildCounts[folder.id] ?: 0),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // Render draggable Media items
                    val folderRows = (folders.size + 3) / 4
                    items.forEachIndexed { index, item ->
                        val col = index % 4
                        val row = (index / 4) + folderRows
                        val defaultX = with(density) { (18.dp + (col * 130).dp).toPx() }
                        val defaultY = with(density) { (18.dp + (row * 136).dp).toPx() }

                        var offsetX by remember(item.id, item.posX) {
                            mutableFloatStateOf(if (item.posX >= 0f) item.posX else defaultX)
                        }
                        var offsetY by remember(item.id, item.posY) {
                            mutableFloatStateOf(if (item.posY >= 0f) item.posY else defaultY)
                        }
                        var isDragging by remember { mutableStateOf(false) }
                        var menuOpen by remember { mutableStateOf(false) }

                        val isSelected = item.id in selectedIds
                        val accent = if (item.mode == DownloadMode.AUDIO_ONLY) extras.accentSecondary else extras.accentPrimary

                        fun findHoveredFolder(curX: Float, curY: Float): LibraryFolderEntity? {
                            val cx = curX + tileWidthPx * 0.5f
                            val cy = curY + tileHeightPx * 0.5f
                            return folders.firstOrNull { f ->
                                val fPos = liveFolderPositions[f.id] ?: return@firstOrNull false
                                val rect = Rect(fPos.x, fPos.y, fPos.x + tileWidthPx, fPos.y + tileHeightPx)
                                rect.contains(Offset(cx, cy))
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                                .zIndex(if (isDragging) 14f else 2f)
                                .size(114.dp, 118.dp)
                                .pointerInput(item.id, folders) {
                                    detectDragGestures(
                                        onDragStart = { isDragging = true },
                                        onDragCancel = {
                                            isDragging = false
                                            hoveredDropFolderId = null
                                        },
                                        onDragEnd = {
                                            isDragging = false
                                            val dropTarget = findHoveredFolder(offsetX, offsetY)
                                            hoveredDropFolderId = null
                                            if (dropTarget != null) {
                                                onMoveItem(item.id, dropTarget.id)
                                            } else {
                                                onUpdateItemPos(item.id, offsetX, offsetY)
                                            }
                                        }
                                    ) { change, dragAmount ->
                                        change.consume()
                                        offsetX = (offsetX + dragAmount.x).coerceIn(0f, canvasWidthPx - tileWidthPx)
                                        offsetY = (offsetY + dragAmount.y).coerceIn(0f, canvasHeightPx - tileHeightPx)
                                        hoveredDropFolderId = findHoveredFolder(offsetX, offsetY)?.id
                                    }
                                }
                                .clip(RoundedCornerShape(18.dp))
                                .combinedClickable(
                                    onClick = { if (isSelectionMode) onToggleSelect(item.id) else onPlayItem(item) },
                                    onLongClick = { onToggleSelect(item.id) }
                                ),
                            shape = RoundedCornerShape(18.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f)
                            } else {
                                MaterialTheme.colorScheme.surface.copy(alpha = if (extras.isDark) 0.80f else 0.94f)
                            },
                            border = BorderStroke(
                                width = if (isDragging || isSelected) 2.dp else 1.dp,
                                color = if (isDragging || isSelected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                            ),
                            shadowElevation = if (isDragging) 12.dp else 3.dp
                        ) {
                            Box(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                                IconButton(
                                    onClick = { menuOpen = true },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(28.dp)
                                ) {
                                    Icon(Icons.Rounded.MoreVert, contentDescription = "Item menu", modifier = Modifier.size(16.dp))
                                }
                                MediaItemContextMenu(
                                    expanded = menuOpen,
                                    item = item,
                                    onDismiss = { menuOpen = false },
                                    onPlay = { onPlayItem(item) },
                                    onRename = { onRenameItem(item) },
                                    onMove = { onRequestMoveDialog(item) },
                                    onShare = { onShareItem(item) },
                                    onProperties = { onShowProperties(item) },
                                    onDelete = { onDeleteItem(item) },
                                    onSendToAudioLab = { onSendToAudioLab(item) },
                                    onOpenInBatchCutter = { onOpenInBatchCutter(item) },
                                    onLoadToDjDeck = { onLoadToDjDeck(it, item) }
                                )

                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(top = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp, 44.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (!item.thumbnailUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = item.thumbnailUrl,
                                                contentDescription = item.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Icon(mediaTypeIcon(item), contentDescription = null, tint = accent)
                                        }
                                    }

                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = "${fileExtensionLabel(item)} • ${formatBytes(item.fileSizeBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExplorerFolderGridCard(
    folder: LibraryFolderEntity,
    childCount: Int,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val extras = LocalLiquidExtras.current
    var menuOpen by remember { mutableStateOf(false) }

    LiquidGlassCard(
        cornerRadius = 20.dp,
        highlightAccent = extras.accentSecondary,
        contentPadding = PaddingValues(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onOpen),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(extras.accentSecondary.copy(alpha = if (extras.isDark) 0.22f else 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Folder,
                        contentDescription = folder.name,
                        tint = extras.accentSecondary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Box {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Group options")
                    }
                    FolderContextMenu(
                        expanded = menuOpen,
                        onDismiss = { menuOpen = false },
                        onOpen = onOpen,
                        onRename = onRename,
                        onDelete = onDelete
                    )
                }
            }

            Text(
                text = folder.name,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = lStr(R.string.lib_folder_items_count, childCount),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ExplorerFolderRow(
    folder: LibraryFolderEntity,
    childCount: Int,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val extras = LocalLiquidExtras.current
    var menuOpen by remember { mutableStateOf(false) }

    LiquidGlassCard(
        cornerRadius = 18.dp,
        highlightAccent = extras.accentSecondary,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onOpen),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(extras.accentSecondary.copy(alpha = if (extras.isDark) 0.20f else 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Folder, contentDescription = null, tint = extras.accentSecondary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = lStr(R.string.lib_folder_items_count, childCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Group options")
                }
                FolderContextMenu(
                    expanded = menuOpen,
                    onDismiss = { menuOpen = false },
                    onOpen = onOpen,
                    onRename = onRename,
                    onDelete = onDelete
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ExplorerMediaGridCard(
    item: DownloadEntity,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit,
    onShowProperties: () -> Unit,
    onSendToAudioLab: () -> Unit,
    onOpenInBatchCutter: () -> Unit,
    onLoadToDjDeck: (DeckId) -> Unit
) {
    val extras = LocalLiquidExtras.current
    val isAudio = item.mode == DownloadMode.AUDIO_ONLY
    val accent = if (isAudio) extras.accentSecondary else extras.accentPrimary
    var menuOpen by remember { mutableStateOf(false) }

    LiquidGlassCard(
        cornerRadius = 20.dp,
        highlightAccent = if (isSelected) extras.accentPrimary else accent,
        contentPadding = PaddingValues(10.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .combinedClickable(onClick = onClick, onLongClick = onLongClick),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                if (!item.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = item.thumbnailUrl,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = mediaTypeIcon(item),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(32.dp)
                    )
                }

                if (isSelectionMode) {
                    Surface(
                        shape = CircleShape,
                        color = extras.glassDock.copy(alpha = 0.85f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (isSelected) extras.accentPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(3.dp).size(18.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = extras.glassDock.copy(alpha = 0.88f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                ) {
                    Text(
                        text = fileExtensionLabel(item),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }

            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = buildString {
                    append(formatBytes(item.fileSizeBytes))
                    if (item.durationSec > 0L) append(" • ${formatDuration(item.durationSec)}")
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = lStr(R.string.btn_play_now),
                        tint = accent
                    )
                }
                Row {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("delete_item_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = lStr(R.string.lib_delete_device),
                            tint = extras.statusError
                        )
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Item actions")
                        }
                        MediaItemContextMenu(
                            expanded = menuOpen,
                            item = item,
                            onDismiss = { menuOpen = false },
                            onPlay = onClick,
                            onRename = onRename,
                            onMove = onMove,
                            onShare = onShare,
                            onProperties = onShowProperties,
                            onDelete = onDelete,
                            onSendToAudioLab = onSendToAudioLab,
                            onOpenInBatchCutter = onOpenInBatchCutter,
                            onLoadToDjDeck = onLoadToDjDeck
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ExplorerMediaListCard(
    item: DownloadEntity,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit,
    onShowProperties: () -> Unit,
    onSendToAudioLab: () -> Unit,
    onOpenInBatchCutter: () -> Unit,
    onLoadToDjDeck: (DeckId) -> Unit
) {
    val extras = LocalLiquidExtras.current
    val isAudio = item.mode == DownloadMode.AUDIO_ONLY
    val accent = if (isAudio) extras.accentSecondary else extras.accentPrimary
    var menuOpen by remember { mutableStateOf(false) }

    LiquidGlassCard(
        cornerRadius = 22.dp,
        highlightAccent = if (isSelected) extras.accentPrimary else accent,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = onClick, onLongClick = onLongClick),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isSelectionMode) {
                    Icon(
                        imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (isSelected) extras.accentPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(76.dp, 56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    if (!item.thumbnailUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = item.thumbnailUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = mediaTypeIcon(item),
                            contentDescription = null,
                            tint = accent
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlatformBadge(platform = item.platform)
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = accent.copy(alpha = if (extras.isDark) 0.18f else 0.12f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = item.displayCodecLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = buildString {
                            append(formatBytes(item.fileSizeBytes))
                            if (item.durationSec > 0) append(" • ${formatDuration(item.durationSec)}")
                            append(" • ${formatShortDate(item.updatedAt)}")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = onClick,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = accent.copy(alpha = if (extras.isDark) 0.22f else 0.14f),
                        contentColor = accent
                    ),
                    modifier = Modifier.height(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(lStr(R.string.btn_play_now), fontWeight = FontWeight.Bold)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onShare, modifier = Modifier.size(44.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = lStr(R.string.player_share),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("delete_item_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = lStr(R.string.lib_delete_device),
                            tint = extras.statusError
                        )
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "More options")
                        }
                        MediaItemContextMenu(
                            expanded = menuOpen,
                            item = item,
                            onDismiss = { menuOpen = false },
                            onPlay = onClick,
                            onRename = onRename,
                            onMove = onMove,
                            onShare = onShare,
                            onProperties = onShowProperties,
                            onDelete = onDelete,
                            onSendToAudioLab = onSendToAudioLab,
                            onOpenInBatchCutter = onOpenInBatchCutter,
                            onLoadToDjDeck = onLoadToDjDeck
                        )
                    }
                }
            }

            val ext = item.outputFilePath?.substringAfterLast('.', "")?.lowercase().orEmpty()
            if (ext != "mid" && ext != "midi") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(DeckId.A to R.string.dj_send_deck_a, DeckId.B to R.string.dj_send_deck_b).forEach { (deckId, labelRes) ->
                        val deckAccent = if (deckId == DeckId.A) extras.accentPrimary else extras.accentTertiary
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = deckAccent.copy(alpha = if (extras.isDark) 0.14f else 0.10f),
                            border = BorderStroke(1.dp, deckAccent.copy(alpha = 0.42f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { onLoadToDjDeck(deckId) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Album, contentDescription = null, tint = deckAccent, modifier = Modifier.size(14.dp))
                                Text(
                                    text = lStr(labelRes),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = deckAccent
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderContextMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val extras = LocalLiquidExtras.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = extras.glassDock
    ) {
        DropdownMenuItem(
            leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null) },
            text = { Text(lStr(R.string.lib_open_folder)) },
            onClick = { onDismiss(); onOpen() }
        )
        DropdownMenuItem(
            leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null) },
            text = { Text(lStr(R.string.lib_rename_folder)) },
            onClick = { onDismiss(); onRename() }
        )
        DropdownMenuItem(
            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = extras.statusError) },
            text = { Text(lStr(R.string.lib_delete_folder), color = extras.statusError) },
            onClick = { onDismiss(); onDelete() }
        )
    }
}

@Composable
private fun MediaItemContextMenu(
    expanded: Boolean,
    item: DownloadEntity,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onShare: () -> Unit,
    onProperties: () -> Unit,
    onDelete: () -> Unit,
    onSendToAudioLab: () -> Unit,
    onOpenInBatchCutter: () -> Unit,
    onLoadToDjDeck: (DeckId) -> Unit
) {
    val extras = LocalLiquidExtras.current
    val ext = item.outputFilePath?.substringAfterLast('.', "")?.lowercase().orEmpty()
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = extras.glassDock
    ) {
        DropdownMenuItem(
            leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null) },
            text = { Text(lStr(R.string.btn_play_now)) },
            onClick = { onDismiss(); onPlay() }
        )
        DropdownMenuItem(
            leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null) },
            text = { Text(lStr(R.string.lib_rename)) },
            onClick = { onDismiss(); onRename() }
        )
        DropdownMenuItem(
            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.DriveFileMove, contentDescription = null) },
            text = { Text(lStr(R.string.lib_move_to_folder)) },
            onClick = { onDismiss(); onMove() }
        )
        DropdownMenuItem(
            leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
            text = { Text(lStr(R.string.player_share)) },
            onClick = { onDismiss(); onShare() }
        )
        if (ext != "mid" && ext != "midi") {
            DropdownMenuItem(
                leadingIcon = { Icon(Icons.Rounded.MovieCreation, contentDescription = null, tint = extras.accentPrimary) },
                text = { Text(lStr(R.string.lib_open_editor)) },
                onClick = { onDismiss(); onSendToAudioLab() }
            )
            DropdownMenuItem(
                leadingIcon = { Icon(Icons.Rounded.ContentCut, contentDescription = null, tint = extras.accentSecondary) },
                text = { Text(lStr(R.string.lib_open_cutter)) },
                onClick = { onDismiss(); onOpenInBatchCutter() }
            )
            DropdownMenuItem(
                leadingIcon = { Icon(Icons.Rounded.Album, contentDescription = null) },
                text = { Text(lStr(R.string.dj_send_deck_a)) },
                onClick = { onDismiss(); onLoadToDjDeck(DeckId.A) }
            )
            DropdownMenuItem(
                leadingIcon = { Icon(Icons.Rounded.Album, contentDescription = null) },
                text = { Text(lStr(R.string.dj_send_deck_b)) },
                onClick = { onDismiss(); onLoadToDjDeck(DeckId.B) }
            )
        }
        DropdownMenuItem(
            leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
            text = { Text(lStr(R.string.lib_properties)) },
            onClick = { onDismiss(); onProperties() }
        )
        DropdownMenuItem(
            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = extras.statusError) },
            text = { Text(lStr(R.string.lib_delete_device), color = extras.statusError, fontWeight = FontWeight.Bold) },
            onClick = { onDismiss(); onDelete() }
        )
    }
}

@Composable
private fun ExplorerToolbarIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    highlighted: Boolean = false,
    testTag: String,
    onClick: () -> Unit
) {
    val extras = LocalLiquidExtras.current
    Surface(
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = CircleShape,
        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer else extras.glassContainer,
        border = BorderStroke(1.dp, if (highlighted) extras.accentPrimary else MaterialTheme.colorScheme.outline)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun BreadcrumbPill(
    label: String,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    val extras = LocalLiquidExtras.current
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = if (isCurrent) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            extras.glassContainer
        },
        border = BorderStroke(
            1.dp,
            if (isCurrent) extras.accentPrimary else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
        )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            maxLines = 1
        )
    }
}

@Composable
private fun ViewModeChip(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    val extras = LocalLiquidExtras.current
    FilterChip(
        selected = selected,
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = if (selected) extras.accentPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            containerColor = extras.glassContainer,
            labelColor = MaterialTheme.colorScheme.onSurface
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
            selectedBorderColor = extras.accentPrimary
        ),
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                maxLines = 1
            )
        },
        modifier = Modifier.testTag(testTag)
    )
}

@Composable
private fun TableColumnHeader(
    text: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val extras = LocalLiquidExtras.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Bold
        ),
        color = if (active) extras.accentPrimary else MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp)
    )
}

@Composable
private fun PropertyLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun mediaTypeIcon(item: DownloadEntity): ImageVector {
    val ext = item.outputFilePath?.substringAfterLast('.', "")?.lowercase().orEmpty()
    return when {
        ext == "mid" || ext == "midi" -> Icons.Rounded.Piano
        item.mode == DownloadMode.AUDIO_ONLY -> Icons.Rounded.AudioFile
        else -> Icons.Rounded.VideoFile
    }
}

private fun fileExtensionLabel(item: DownloadEntity): String {
    val ext = item.outputFilePath?.substringAfterLast('.', "")?.uppercase().orEmpty()
    if (ext.isNotBlank()) return ext
    return if (item.mode == DownloadMode.AUDIO_ONLY) item.audioContainer.label else item.videoContainer.label
}

private fun formatShortDate(epochMs: Long): String {
    return runCatching {
        SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(epochMs))
    }.getOrDefault("")
}

private fun formatModifiedDateTime(epochMs: Long): String {
    return runCatching {
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(epochMs))
    }.getOrDefault("")
}
