package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY priorityOrder ASC, createdAt ASC")
    fun observeAllDownloads(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE statusName = 'COMPLETED' ORDER BY updatedAt DESC")
    fun observeCompletedDownloads(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE statusName != 'COMPLETED' ORDER BY priorityOrder ASC, createdAt ASC")
    fun observeQueueDownloads(): Flow<List<DownloadEntity>>

    @Query("SELECT COUNT(*) FROM downloads WHERE statusName IN ('QUEUED', 'ANALYZING', 'DOWNLOADING', 'REMUXING', 'PAUSED')")
    suspend fun getActiveQueueCount(): Int

    @Query("SELECT * FROM downloads WHERE statusName = 'QUEUED' ORDER BY priorityOrder ASC, createdAt ASC LIMIT :limit")
    suspend fun getNextQueuedItems(limit: Int): List<DownloadEntity>

    @Query("SELECT * FROM downloads WHERE statusName IN ('ANALYZING', 'DOWNLOADING', 'REMUXING')")
    suspend fun getRunningItems(): List<DownloadEntity>

    @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DownloadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: DownloadEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<DownloadEntity>): List<Long>

    @Update
    suspend fun update(item: DownloadEntity)

    @Query("UPDATE downloads SET statusName = :statusName, statusLine = :statusLine, errorMessage = :errorMessage, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateStatus(
        id: Long,
        statusName: String,
        statusLine: String,
        errorMessage: String? = null,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE downloads SET progressPercent = :progress, etaSeconds = :etaSeconds, statusLine = :statusLine, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateProgress(
        id: Long,
        progress: Float,
        etaSeconds: Long,
        statusLine: String,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE downloads SET statusName = 'PAUSED', statusLine = 'Paused' WHERE statusName IN ('QUEUED', 'ANALYZING', 'DOWNLOADING', 'REMUXING')")
    suspend fun pauseAllActiveAndQueued()

    @Query("UPDATE downloads SET statusName = 'QUEUED', statusLine = 'Queued', errorMessage = NULL WHERE statusName IN ('PAUSED', 'FAILED', 'CANCELLED')")
    suspend fun resumeAllPausedAndRetryable()

    @Query("UPDATE downloads SET statusName = 'QUEUED', statusLine = 'Recovered after restart' WHERE statusName IN ('ANALYZING', 'DOWNLOADING', 'REMUXING')")
    suspend fun recoverInterruptedDownloads()

    @Query("UPDATE downloads SET priorityOrder = :newPriority WHERE id = :id")
    suspend fun updatePriority(id: Long, newPriority: Long)

    @Query("SELECT * FROM downloads WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<Long>): List<DownloadEntity>

    @Query("UPDATE downloads SET title = :title, outputFilePath = :outputFilePath, publicUriString = :publicUriString, updatedAt = :updatedAt WHERE id = :id")
    suspend fun renameLibraryItem(
        id: Long,
        title: String,
        outputFilePath: String?,
        publicUriString: String?,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE downloads SET folderId = :folderId, posX = -1, posY = -1, updatedAt = :updatedAt WHERE id IN (:ids)")
    suspend fun moveItemsToFolder(
        ids: List<Long>,
        folderId: Long?,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE downloads SET folderId = NULL WHERE folderId = :folderId")
    suspend fun clearFolderReference(folderId: Long)

    @Query("UPDATE downloads SET posX = :posX, posY = :posY WHERE id = :id")
    suspend fun updatePosition(id: Long, posX: Float, posY: Float)

    @Query("UPDATE downloads SET posX = -1, posY = -1")
    suspend fun resetAllLibraryPositions()

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM downloads WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM downloads WHERE statusName IN ('FAILED', 'CANCELLED')")
    suspend fun clearFailedAndCancelled()

    @Query("DELETE FROM downloads WHERE statusName = 'COMPLETED'")
    suspend fun clearCompleted()
}
