package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "downloaded_files")
data class DownloadedFileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val fileName: String,
    val filePath: String,
    val mediaStoreUri: String? = null,
    val platformName: String,
    val category: String,
    val formatExt: String,
    val resolutionOrBitrate: String,
    val fileSizeBytes: Long,
    val durationMs: Long? = null,
    val sourceUrl: String,
    val thumbnailUrl: String? = null,
    val watermarkClean: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "download_history")
data class HistoryEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val title: String,
    val platformName: String,
    val category: String,
    val formatLabel: String,
    val resolutionOrBitrate: String,
    val fileSizeBytes: Long? = null,
    val thumbnailUrl: String? = null,
    val status: String,
    val errorMessage: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)
