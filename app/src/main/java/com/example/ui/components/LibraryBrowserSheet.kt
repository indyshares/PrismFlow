package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.DownloadEntity
import com.example.data.db.LibraryFolderEntity
import com.example.data.model.DownloadMode
import com.example.data.model.formatDuration
import com.example.ui.lStr
import com.example.ui.theme.LocalLiquidExtras

/**
 * Unified, responsive "From Library" Folder + File browser bottom-sheet content.
 * Matches LibraryScreen hierarchy (subfolders, breadcrumbs, child counts, search filter),
 * ensures buttons never squeeze into vertical capsules, and renders an intentional empty state.
 */
@Composable
fun LibraryBrowserSheetContent(
    title: String,
    items: List<DownloadEntity>,
    folders: List<LibraryFolderEntity>,
    onSelectItem: (DownloadEntity) -> Unit,
    deviceButtonLabel: String? = null,
    onPickFromDevice: (() -> Unit)? = null,
    headerExtras: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val extras = LocalLiquidExtras.current
    var currentFolderId by rememberSaveable { mutableStateOf<Long?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    val folderMap = remember(folders) { folders.associateBy { it.id } }
    val activeFolder = currentFolderId?.let { folderMap[it] }
    if (currentFolderId != null && activeFolder == null) {
        currentFolderId = null
    }

    val breadcrumbs = remember(currentFolderId, folderMap) {
        val trail = mutableListOf<LibraryFolderEntity>()
        var cursor = currentFolderId?.let { folderMap[it] }
        var guard = 0
        while (cursor != null && guard < 16) {
            trail.add(0, cursor)
            cursor = cursor.parentFolderId?.let { folderMap[it] }
            guard++
        }
        trail
    }

    val visibleFolders = remember(folders, currentFolderId, searchQuery) {
        val base = if (searchQuery.isNotBlank()) {
            folders.filter { it.name.contains(searchQuery, ignoreCase = true) }
        } else {
            folders.filter { it.parentFolderId == currentFolderId }
        }
        base.sortedBy { it.name.lowercase() }
    }

    val visibleItems = remember(items, currentFolderId, searchQuery) {
        items.filter { item ->
            val inFolder = if (searchQuery.isNotBlank()) true else item.folderId == currentFolderId
            val matchesQuery = searchQuery.isBlank() ||
                item.title.contains(searchQuery, ignoreCase = true) ||
                item.uploader.contains(searchQuery, ignoreCase = true) ||
                item.displayCodecLabel.contains(searchQuery, ignoreCase = true)
            inFolder && matchesQuery
        }
    }

    val folderChildCounts = remember(items, folders) {
        val map = mutableMapOf<Long, Int>()
        items.forEach { item ->
            item.folderId?.let { fid -> map[fid] = (map[fid] ?: 0) + 1 }
        }
        folders.forEach { f ->
            f.parentFolderId?.let { pid -> map[pid] = (map[pid] ?: 0) + 1 }
        }
        map
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header: Title weighted + full-width or wrap-safe action button so it never crushes text
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (onPickFromDevice != null && !deviceButtonLabel.isNullOrBlank()) {
                FilledTonalButton(
                    onClick = onPickFromDevice,
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = extras.accentPrimary.copy(alpha = 0.20f),
                        contentColor = extras.accentPrimary
                    ),
                    modifier = Modifier.testTag("picker_device_files_btn")
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = deviceButtonLabel,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }

        if (headerExtras != null) {
            headerExtras()
        }

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("picker_search_field"),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = extras.glassContainer,
                unfocusedContainerColor = extras.glassContainer,
                focusedBorderColor = extras.accentPrimary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
            ),
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = extras.accentPrimary)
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
                    text = lStr(R.string.library_search_hint),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        )

        // Breadcrumbs + Back/Up Navigation when inside subfolders or folders exist
        if (folders.isNotEmpty() || currentFolderId != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (currentFolderId != null) {
                    IconButton(
                        onClick = { currentFolderId = activeFolder?.parentFolderId },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = lStr(R.string.picker_up_folder),
                            tint = extras.accentPrimary
                        )
                    }
                }
                BreadcrumbPill(
                    label = lStr(R.string.picker_root_folder),
                    selected = currentFolderId == null,
                    accent = extras.accentPrimary,
                    onClick = { currentFolderId = null }
                )
                breadcrumbs.forEachIndexed { index, folder ->
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    BreadcrumbPill(
                        label = folder.name,
                        selected = index == breadcrumbs.lastIndex,
                        accent = extras.accentSecondary,
                        onClick = { currentFolderId = folder.id }
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f))

        if (visibleFolders.isEmpty() && visibleItems.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = if (extras.isDark) 0.55f else 0.85f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        tint = extras.accentPrimary,
                        modifier = Modifier.size(38.dp)
                    )
                    Text(
                        text = if (currentFolderId != null) {
                            lStr(R.string.picker_empty_folder)
                        } else {
                            lStr(R.string.picker_empty_library)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    if (onPickFromDevice != null && !deviceButtonLabel.isNullOrBlank()) {
                        FilledTonalButton(
                            onClick = onPickFromDevice,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(deviceButtonLabel, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 140.dp, max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(visibleFolders, key = { "folder_${it.id}" }) { folder ->
                    val childCount = folderChildCounts[folder.id] ?: 0
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = extras.accentSecondary.copy(alpha = if (extras.isDark) 0.13f else 0.10f),
                        border = BorderStroke(1.dp, extras.accentSecondary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                searchQuery = ""
                                currentFolderId = folder.id
                            }
                            .testTag("picker_folder_${folder.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Folder,
                                contentDescription = null,
                                tint = extras.accentSecondary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = folder.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = lStr(R.string.picker_folder_items_count, childCount),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = extras.accentSecondary
                            )
                        }
                    }
                }

                items(visibleItems, key = { "media_${it.id}" }) { item ->
                    val isAudio = item.mode == DownloadMode.AUDIO_ONLY
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = if (extras.isDark) 0.72f else 0.92f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectItem(item) }
                            .testTag("picker_media_${item.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (isAudio) Icons.Rounded.AudioFile else Icons.Rounded.VideoFile,
                                contentDescription = null,
                                tint = if (isAudio) extras.accentSecondary else extras.accentPrimary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${formatDuration(item.durationSec)} • ${item.displayCodecLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = extras.accentPrimary
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun BreadcrumbPill(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) accent.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, if (selected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}
