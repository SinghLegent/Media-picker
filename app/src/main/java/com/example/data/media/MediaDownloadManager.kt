package com.example.data.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.local.DownloadedFileEntity
import com.example.domain.model.AudioFormatOption
import com.example.domain.model.DownloadFormatOption
import com.example.domain.model.ImageQualityOption
import com.example.domain.model.MediaCategory
import com.example.domain.model.MediaMetadataResult
import com.example.domain.model.SaveLocationMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import kotlin.coroutines.coroutineContext

class MediaDownloadManager(
    private val context: Context,
    private val httpClient: OkHttpClient,
    private val audioExtractor: LocalAudioExtractor
) {

    fun vaultDirectory(): File {
        return File(context.filesDir, "vault").apply { mkdirs() }
    }

    suspend fun downloadAndProcess(
        metadata: MediaMetadataResult,
        format: DownloadFormatOption,
        saveLocationMode: SaveLocationMode,
        onStatusUpdate: (progress: Float, downloadedBytes: Long, totalBytes: Long?, detail: String) -> Unit
    ): DownloadedFileEntity = withContext(Dispatchers.IO) {
        val downloadUrl = format.downloadUrl
            ?: throw IllegalStateException("No downloadable stream URL available for this format.")

        val safeBaseName = sanitizeFileName(metadata.title.substringBeforeLast('.'))
            .ifBlank { "media_vault_${System.currentTimeMillis()}" }
        val uniqueStamp = System.currentTimeMillis() % 100_000L

        if (format.requiresAudioExtraction) {
            // Download temporary source video/audio into cache, then extract audio locally
            val tempSource = File(context.cacheDir, "src_${uniqueStamp}.tmp")
            try {
                streamHttpToFile(downloadUrl, tempSource) { progress, read, total ->
                    onStatusUpdate(progress * 0.55f, read, total, "Fetching source stream…")
                }

                val outExt = format.targetAudioFormat?.extension ?: "m4a"
                val finalFile = File(vaultDirectory(), "${safeBaseName}_${uniqueStamp}.$outExt")
                val targetFmt = format.targetAudioFormat ?: AudioFormatOption.M4A
                val bitrate = format.bitrateKbps ?: 256

                onStatusUpdate(0.58f, tempSource.length(), tempSource.length(), "Extracting ${targetFmt.label} audio…")
                val extracted = audioExtractor.extractAudio(
                    sourceFile = tempSource,
                    sourceUri = null,
                    outputFile = finalFile,
                    format = targetFmt,
                    bitrateKbps = bitrate
                ) { extractProg ->
                    onStatusUpdate(
                        0.58f + extractProg * 0.40f,
                        finalFile.length(),
                        null,
                        "Encoding ${targetFmt.label}…"
                    )
                }

                val exportedUri = maybeExportToMediaStore(
                    file = finalFile,
                    category = MediaCategory.AUDIO,
                    mimeType = targetFmt.mimeType,
                    saveLocationMode = saveLocationMode
                )

                return@withContext DownloadedFileEntity(
                    title = metadata.title,
                    fileName = finalFile.name,
                    filePath = finalFile.absolutePath,
                    mediaStoreUri = exportedUri?.toString(),
                    platformName = metadata.platform.displayName,
                    category = MediaCategory.AUDIO.name,
                    formatExt = outExt,
                    resolutionOrBitrate = extracted.bitrateKbps?.let { "$it kbps" } ?: "PCM / Lossless",
                    fileSizeBytes = extracted.fileSizeBytes,
                    durationMs = extracted.durationMs ?: metadata.durationMs,
                    sourceUrl = metadata.normalizedUrl,
                    thumbnailUrl = metadata.thumbnailUrl,
                    watermarkClean = format.isWatermarkFreeOriginal
                )
            } finally {
                tempSource.delete()
            }
        } else if (format.mediaCategory == MediaCategory.IMAGE &&
            format.imageQualityOption != null &&
            format.imageQualityOption != ImageQualityOption.ORIGINAL
        ) {
            val tempImg = File(context.cacheDir, "img_${uniqueStamp}.tmp")
            try {
                streamHttpToFile(downloadUrl, tempImg) { progress, read, total ->
                    onStatusUpdate(progress * 0.8f, read, total, "Downloading original image…")
                }
                val finalFile = File(vaultDirectory(), "${safeBaseName}_${uniqueStamp}.jpg")
                val bitmap = BitmapFactory.decodeFile(tempImg.absolutePath)
                    ?: throw IllegalStateException("Unable to decode downloaded image.")
                val quality = format.imageQualityOption.jpegQuality ?: 90
                FileOutputStream(finalFile).use { fos ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, quality, fos)
                }
                bitmap.recycle()

                val exportedUri = maybeExportToMediaStore(
                    file = finalFile,
                    category = MediaCategory.IMAGE,
                    mimeType = "image/jpeg",
                    saveLocationMode = saveLocationMode
                )

                return@withContext DownloadedFileEntity(
                    title = metadata.title,
                    fileName = finalFile.name,
                    filePath = finalFile.absolutePath,
                    mediaStoreUri = exportedUri?.toString(),
                    platformName = metadata.platform.displayName,
                    category = MediaCategory.IMAGE.name,
                    formatExt = "jpg",
                    resolutionOrBitrate = format.resolutionLabel ?: "${quality}% JPEG",
                    fileSizeBytes = finalFile.length(),
                    durationMs = null,
                    sourceUrl = metadata.normalizedUrl,
                    thumbnailUrl = metadata.thumbnailUrl,
                    watermarkClean = format.isWatermarkFreeOriginal
                )
            } finally {
                tempImg.delete()
            }
        } else {
            val ext = format.containerExt.lowercase(Locale.US).ifBlank { "mp4" }
            val finalFile = File(vaultDirectory(), "${safeBaseName}_${uniqueStamp}.$ext")
            streamHttpToFile(downloadUrl, finalFile) { progress, read, total ->
                onStatusUpdate(progress, read, total, "Downloading ${ext.uppercase(Locale.US)}…")
            }

            val exportedUri = maybeExportToMediaStore(
                file = finalFile,
                category = format.mediaCategory,
                mimeType = mimeFromExt(ext, format.mediaCategory),
                saveLocationMode = saveLocationMode
            )

            return@withContext DownloadedFileEntity(
                title = metadata.title,
                fileName = finalFile.name,
                filePath = finalFile.absolutePath,
                mediaStoreUri = exportedUri?.toString(),
                platformName = metadata.platform.displayName,
                category = format.mediaCategory.name,
                formatExt = ext,
                resolutionOrBitrate = format.resolutionLabel
                    ?: format.bitrateKbps?.let { "$it kbps" }
                    ?: "Original",
                fileSizeBytes = finalFile.length(),
                durationMs = metadata.durationMs,
                sourceUrl = metadata.normalizedUrl,
                thumbnailUrl = metadata.thumbnailUrl,
                watermarkClean = format.isWatermarkFreeOriginal
            )
        }
    }

    suspend fun exportExistingFileToMediaStore(fileEntity: DownloadedFileEntity): Uri? = withContext(Dispatchers.IO) {
        val file = File(fileEntity.filePath)
        if (!file.exists()) return@withContext null
        val category = runCatching { MediaCategory.valueOf(fileEntity.category) }.getOrDefault(MediaCategory.VIDEO)
        saveToMediaStore(file, category, mimeFromExt(fileEntity.formatExt, category))
    }

    private suspend fun streamHttpToFile(
        url: String,
        targetFile: File,
        onProgress: (progress: Float, read: Long, total: Long?) -> Unit
    ) {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "MediaVault/1.0 (Android Personal Media Manager)")
            .build()

        httpClient.newCall(req).execute().use { resp ->
            when (resp.code) {
                401, 403 -> throw SecurityException("Access denied (HTTP ${resp.code}). Content may be private.")
                404, 410 -> throw IllegalStateException("Media link expired or not found (HTTP ${resp.code}).")
                !in 200..299 -> throw IllegalStateException("Download failed with HTTP ${resp.code}.")
            }

            val body = resp.body ?: throw IllegalStateException("Empty response body from source.")
            val total = body.contentLength().takeIf { it > 0L }
            body.byteStream().use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var bytesRead = 0L
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        bytesRead += read
                        val prog = if (total != null && total > 0L) {
                            (bytesRead.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0.5f
                        }
                        onProgress(prog, bytesRead, total)
                    }
                    output.flush()
                }
            }
        }
    }

    private fun maybeExportToMediaStore(
        file: File,
        category: MediaCategory,
        mimeType: String,
        saveLocationMode: SaveLocationMode
    ): Uri? {
        if (saveLocationMode == SaveLocationMode.PRIVATE_VAULT_ONLY) return null
        return runCatching { saveToMediaStore(file, category, mimeType) }.getOrNull()
    }

    private fun saveToMediaStore(file: File, category: MediaCategory, mimeType: String): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null

        val (collection, relativeDir) = when (category) {
            MediaCategory.VIDEO -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_MOVIES}/MediaVault"
            MediaCategory.AUDIO -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_MUSIC}/MediaVault"
            MediaCategory.IMAGE -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_PICTURES}/MediaVault"
        }

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativeDir)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val resolver = context.contentResolver
        val uri = resolver.insert(collection, values) ?: return null
        return try {
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(file).use { input ->
                    input.copyTo(out)
                }
            }
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
    }

    private fun sanitizeFileName(raw: String): String {
        return raw.replace(Regex("""[^a-zA-Z0-9._-]"""), "_")
            .replace(Regex("""_+"""), "_")
            .trim('_')
            .take(48)
    }

    private fun mimeFromExt(ext: String, category: MediaCategory): String {
        return when (ext.lowercase(Locale.US)) {
            "mp4", "m4v" -> "video/mp4"
            "mov" -> "video/quicktime"
            "webm" -> "video/webm"
            "mkv" -> "video/x-matroska"
            "mp3" -> "audio/mpeg"
            "m4a", "aac" -> "audio/mp4"
            "wav" -> "audio/wav"
            "ogg" -> "audio/ogg"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            else -> when (category) {
                MediaCategory.VIDEO -> "video/mp4"
                MediaCategory.AUDIO -> "audio/mp4"
                MediaCategory.IMAGE -> "image/jpeg"
            }
        }
    }
}
