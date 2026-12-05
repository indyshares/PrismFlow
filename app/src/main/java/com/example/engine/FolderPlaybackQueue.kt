package com.example.engine

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.example.data.db.DownloadEntity
import com.example.data.db.LibraryFolderEntity
import com.example.data.model.DownloadStatus
import com.example.ui.LibrarySortField
import com.example.ui.components.isMidiDownload
import java.io.File

data class FolderQueueResult(
    val items: List<DownloadEntity>,
    val startIndex: Int,
    val folderName: String
)

/**
 * Builds an ordered playback queue containing all playable media items in the same folder
 * as the selected item, honoring the active Library sort field.
 */
object FolderPlaybackQueue {

    fun build(
        clickedItem: DownloadEntity,
        completedItems: List<DownloadEntity>,
        folders: List<LibraryFolderEntity>,
        sortField: LibrarySortField,
        rootFolderName: String
    ): FolderQueueResult {
        val folderName = if (clickedItem.folderId == null) {
            rootFolderName
        } else {
            folders.firstOrNull { it.id == clickedItem.folderId }?.name ?: rootFolderName
        }

        val clickedIsMidi = isMidiDownload(clickedItem)
        val sameFolderCandidates = completedItems
            .asSequence()
            .filter { item ->
                item.status == DownloadStatus.COMPLETED &&
                    item.folderId == clickedItem.folderId &&
                    (clickedIsMidi || !isMidiDownload(item))
            }
            .toMutableList()

        if (sameFolderCandidates.none { it.id == clickedItem.id }) {
            sameFolderCandidates.add(clickedItem)
        }

        val sorted = when (sortField) {
            LibrarySortField.DATE_DESC -> sameFolderCandidates.sortedByDescending { it.updatedAt }
            LibrarySortField.DATE_ASC -> sameFolderCandidates.sortedBy { it.updatedAt }
            LibrarySortField.NAME_ASC -> sameFolderCandidates.sortedBy { it.title.lowercase() }
            LibrarySortField.NAME_DESC -> sameFolderCandidates.sortedByDescending { it.title.lowercase() }
            LibrarySortField.SIZE_DESC -> sameFolderCandidates.sortedByDescending { it.fileSizeBytes }
            LibrarySortField.TYPE_ASC -> sameFolderCandidates.sortedBy {
                it.outputFilePath?.substringAfterLast('.', "")?.lowercase().orEmpty()
            }
        }

        val startIndex = sorted.indexOfFirst { it.id == clickedItem.id }.coerceAtLeast(0)
        return FolderQueueResult(
            items = sorted,
            startIndex = startIndex,
            folderName = folderName
        )
    }

    fun resolvePlayableUri(item: DownloadEntity): Uri {
        val file = item.outputFilePath?.let { File(it) }
        return when {
            file != null && file.exists() -> Uri.fromFile(file)
            !item.publicUriString.isNullOrBlank() -> Uri.parse(item.publicUriString)
            else -> Uri.parse(item.url)
        }
    }

    fun toMediaItems(
        queue: List<DownloadEntity>,
        folderName: String
    ): List<MediaItem> = queue.map { entity ->
        val playableUri = resolvePlayableUri(entity)
        val artUri = entity.thumbnailUrl
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { raw -> runCatching { Uri.parse(raw) }.getOrNull() }

        val metadata = MediaMetadata.Builder()
            .setTitle(entity.title)
            .setArtist(entity.uploader.ifBlank { entity.platform.displayName })
            .setAlbumTitle(folderName)
            .apply {
                if (artUri != null) setArtworkUri(artUri)
            }
            .build()

        MediaItem.Builder()
            .setMediaId(entity.id.toString())
            .setUri(playableUri)
            .setMediaMetadata(metadata)
            .build()
    }
}
