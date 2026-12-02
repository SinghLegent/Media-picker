package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VaultDao {
    @Query("SELECT * FROM downloaded_files ORDER BY createdAtMillis DESC")
    fun observeAllFiles(): Flow<List<DownloadedFileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFile(file: DownloadedFileEntity): Long

    @Query("UPDATE downloaded_files SET mediaStoreUri = :uri WHERE id = :id")
    suspend fun updateFileMediaStoreUri(id: Long, uri: String)

    @Query("DELETE FROM downloaded_files WHERE id = :id")
    suspend fun deleteFileById(id: Long)

    @Query("DELETE FROM downloaded_files")
    suspend fun deleteAllFiles()

    @Query("SELECT * FROM download_history ORDER BY createdAtMillis DESC")
    fun observeHistory(): Flow<List<HistoryEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entry: HistoryEntryEntity): Long

    @Query("DELETE FROM download_history WHERE id = :id")
    suspend fun deleteHistoryById(id: Long)

    @Query("DELETE FROM download_history")
    suspend fun clearAllHistory()
}
