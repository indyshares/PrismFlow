package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import java.io.File
import java.io.FileInputStream

data class ExportedMediaResult(
    val localFilePath: String,
    val publicUriString: String?,
    val fileSizeBytes: Long
)

class MediaStoreExporter(private val context: Context) {

    fun exportToDownloads(
        sourceFile: File,
        preferredTitle: String? = null,
        subFolderRelativePath: String? = null
    ): ExportedMediaResult {
        val rawBase = preferredTitle?.takeIf { it.isNotBlank() } ?: sourceFile.nameWithoutExtension
        val safeBase = com.example.data.model.sanitizeMediaFileName(rawBase)
        val ext = sourceFile.extension.lowercase()
        val fileName = if (ext.isNotEmpty()) "$safeBase.$ext" else safeBase
        val sizeBytes = sourceFile.length()
        val mimeType = resolveMimeType(ext)

        val cleanSubFolder = subFolderRelativePath
            ?.split('/', '\\')
            ?.mapNotNull { seg ->
                val trimmed = seg.trim()
                if (trimmed.isBlank()) null
                else com.example.data.model.sanitizeMediaFileName(trimmed, fallback = "Folder")
            }
            ?.joinToString("/")
            .orEmpty()

        // Also keep a private accessible copy in app's external Downloads folder for reliable FileProvider playback
        val rootAppDir = File(
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir,
            "PrismFlow"
        )
        val appDownloadDir = if (cleanSubFolder.isNotEmpty()) {
            File(rootAppDir, cleanSubFolder)
        } else {
            rootAppDir
        }.apply { if (!exists()) mkdirs() }

        val targetAppFile = uniqueFile(appDownloadDir, fileName)
        sourceFile.copyTo(targetAppFile, overwrite = true)

        val publicRelativePath = if (cleanSubFolder.isNotEmpty()) {
            "${Environment.DIRECTORY_DOWNLOADS}/PrismFlow/$cleanSubFolder"
        } else {
            "${Environment.DIRECTORY_DOWNLOADS}/PrismFlow"
        }

        var exportedUri: String? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, targetAppFile.name)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, publicRelativePath)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val itemUri = resolver.insert(collection, values)
                if (itemUri != null) {
                    resolver.openOutputStream(itemUri)?.use { out ->
                        FileInputStream(targetAppFile).use { input ->
                            input.copyTo(out, bufferSize = 64 * 1024)
                        }
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(itemUri, values, null, null)
                    exportedUri = itemUri.toString()
                }
            }
        }

        // Remove staging temp file to keep storage clean
        runCatching { sourceFile.delete() }

        return ExportedMediaResult(
            localFilePath = targetAppFile.absolutePath,
            publicUriString = exportedUri,
            fileSizeBytes = sizeBytes
        )
    }

    fun deleteExportedMedia(localFilePath: String?, publicUriString: String?): Boolean {
        var deletedAny = false
        val localFile = localFilePath?.takeIf { it.isNotBlank() }?.let { File(it) }
        val fileName = localFile?.name

        if (localFile != null && localFile.exists()) {
            runCatching {
                if (localFile.delete()) deletedAny = true
            }
        }

        val resolver = context.contentResolver
        if (!publicUriString.isNullOrBlank()) {
            runCatching {
                val uri = android.net.Uri.parse(publicUriString)
                if (resolver.delete(uri, null, null) > 0) {
                    deletedAny = true
                }
            }
        }

        if (!fileName.isNullOrBlank() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val rows = resolver.delete(
                    collection,
                    "${MediaStore.Downloads.DISPLAY_NAME} = ? AND ${MediaStore.Downloads.RELATIVE_PATH} LIKE ?",
                    arrayOf(fileName, "%PrismFlow%")
                )
                if (rows > 0) deletedAny = true
            }
        }
        return deletedAny
    }

    fun renameExportedMedia(
        localFilePath: String?,
        publicUriString: String?,
        newTitle: String
    ): Pair<String?, String?> {
        val safeBase = com.example.data.model.sanitizeMediaFileName(newTitle)
        var nextLocalPath = localFilePath
        var targetFileName: String? = null

        val oldFile = localFilePath?.takeIf { it.isNotBlank() }?.let { File(it) }
        if (oldFile != null && oldFile.exists()) {
            val ext = oldFile.extension.lowercase()
            val desiredName = if (ext.isNotEmpty()) "$safeBase.$ext" else safeBase
            val parentDir = oldFile.parentFile
            if (parentDir != null && desiredName != oldFile.name) {
                val dest = uniqueFile(parentDir, desiredName)
                val renamed = runCatching { oldFile.renameTo(dest) }.getOrDefault(false)
                if (renamed) {
                    nextLocalPath = dest.absolutePath
                    targetFileName = dest.name
                }
            } else {
                targetFileName = desiredName
            }
        }

        if (!publicUriString.isNullOrBlank() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val displayName = targetFileName ?: safeBase
            runCatching {
                val uri = android.net.Uri.parse(publicUriString)
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                }
                context.contentResolver.update(uri, values, null, null)
            }
        }

        return nextLocalPath to publicUriString
    }

    private fun uniqueFile(dir: File, originalName: String): File {
        var candidate = File(dir, originalName)
        if (!candidate.exists()) return candidate
        val base = originalName.substringBeforeLast(".")
        val ext = originalName.substringAfterLast(".", "")
        var index = 1
        while (candidate.exists() && index < 999) {
            val name = if (ext.isNotEmpty()) "$base ($index).$ext" else "$base ($index)"
            candidate = File(dir, name)
            index++
        }
        return candidate
    }

    private fun resolveMimeType(ext: String): String {
        val lower = ext.lowercase()
        return when (lower) {
            "mp4" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "mov" -> "video/quicktime"
            "m4a" -> "audio/mp4"
            "mp3" -> "audio/mpeg"
            "opus" -> "audio/opus"
            "flac" -> "audio/flac"
            "ogg" -> "audio/ogg"
            "wav" -> "audio/wav"
            "mid", "midi" -> "audio/midi"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(lower) ?: "application/octet-stream"
        }
    }
}
