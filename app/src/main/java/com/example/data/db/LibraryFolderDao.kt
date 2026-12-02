package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryFolderDao {
    @Query("SELECT * FROM library_folders ORDER BY name COLLATE NOCASE ASC")
    fun observeAllFolders(): Flow<List<LibraryFolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(folder: LibraryFolderEntity): Long

    @Query("SELECT * FROM library_folders WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): LibraryFolderEntity?

    @Query("UPDATE library_folders SET name = :name, updatedAt = :updatedAt WHERE id = :id")
    suspend fun renameFolder(id: Long, name: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE library_folders SET posX = :posX, posY = :posY WHERE id = :id")
    suspend fun updatePosition(id: Long, posX: Float, posY: Float)

    @Query("UPDATE library_folders SET posX = -1, posY = -1")
    suspend fun resetAllPositions()

    @Query("DELETE FROM library_folders WHERE id = :id")
    suspend fun deleteById(id: Long)
}
