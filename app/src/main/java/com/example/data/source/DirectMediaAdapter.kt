package com.example.data.source

import android.media.MediaMetadataRetriever
import com.example.domain.model.AudioBitrate
import com.example.domain.model.AudioFormatOption
import com.example.domain.model.DownloadCapability
import com.example.domain.model.DownloadFormatOption
import com.example.domain.model.ImageQualityOption
import com.example.domain.model.MediaAnalysisError
import com.example.domain.model.MediaCategory
import com.example.domain.model.MediaMetadataResult
import com.example.domain.model.PlatformType
import com.example.domain.model.UserSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URI
import java.util.Locale

class DirectMediaAdapter(
    private val httpClient: OkHttpClient
) : MediaSourceAdapter {

    companion object {
        const val MAX_SAFE_PROCESSING_BYTES = 2L * 1024L * 1024L * 1024L // 2 GB
    }

    override fun canHandle(platform: PlatformType): Boolean {
        return platform == PlatformType.DIRECT_MEDIA
    }

    override suspend fun inspect(
        rawUrl: String,
        normalizedUrl: String,
        platform: PlatformType,
        settings: UserSettings
    ): AdapterResult = withContext(Dispatchers.IO) {
        try {
            val probe = probeRemoteHeaders(normalizedUrl)
            if (probe.httpCode != null) {
                when (probe.httpCode) {
                    401, 403 -> return@withContext AdapterResult.Failure(MediaAnalysisError.PrivateOrInaccessible())
                    404, 410 -> return@withContext AdapterResult.Failure(MediaAnalysisError.ExpiredLink())
                    415 -> return@withContext AdapterResult.Failure(MediaAnalysisError.UnsupportedFormat())
                    !in 200..299 -> return@withContext AdapterResult.Failure(
                        MediaAnalysisError.NetworkError(
                            message = "Remote server returned HTTP ${probe.httpCode}."
                        )
                    )
                }
            }

            if (probe.contentLength != null && probe.contentLength > MAX_SAFE_PROCESSING_BYTES) {
                return@withContext AdapterResult.Failure(MediaAnalysisError.FileTooLarge())
            }

            val extFromUrl = extractExtension(probe.finalUrl)
            val contentType = probe.contentType?.lowercase(Locale.US).orEmpty()

            val category = detectCategory(contentType, extFromUrl)
                ?: return@withContext AdapterResult.Failure(
                    MediaAnalysisError.UnsupportedFormat(
                        message = if (contentType.startsWith("text/html")) {
                            "This URL points to a webpage rather than a direct video, audio, or image file."
                        } else {
                            "Unrecognized media type (${contentType.ifBlank { extFromUrl.ifBlank { "unknown" } }})."
                        }
                    )
                )

            val fileName = probe.dispositionFileName ?: extractFileName(probe.finalUrl, category, extFromUrl)
            val resolvedExt = extFromUrl.ifBlank { extensionFromMime(contentType, category) }

            var durationMs: Long? = null
            var resolutionLabel: String? = null
            var heightPx: Int? = null

            if (category == MediaCategory.VIDEO || category == MediaCategory.AUDIO) {
                val retrieverInfo = probeMediaRetriever(probe.finalUrl)
                durationMs = retrieverInfo.durationMs
                if (retrieverInfo.heightPx != null && retrieverInfo.widthPx != null) {
                    heightPx = retrieverInfo.heightPx
                    resolutionLabel = formatResolutionLabel(retrieverInfo.widthPx, retrieverInfo.heightPx)
                }
            }

            val formats = buildAvailableFormats(
                directUrl = probe.finalUrl,
                category = category,
                ext = resolvedExt,
                resolutionLabel = resolutionLabel,
                heightPx = heightPx,
                fileSizeBytes = probe.contentLength,
                settings = settings
            )

            AdapterResult.Success(
                MediaMetadataResult(
                    inputUrl = rawUrl,
                    normalizedUrl = probe.finalUrl,
                    platform = platform,
                    title = fileName,
                    author = URI(probe.finalUrl).host,
                    thumbnailUrl = if (category == MediaCategory.IMAGE) probe.finalUrl else null,
                    durationMs = durationMs,
                    fileSizeBytes = probe.contentLength,
                    resolutionLabel = resolutionLabel,
                    mediaCategory = category,
                    availableFormats = formats,
                    capability = DownloadCapability.DirectDownloadAvailable,
                    previewStreamUrl = probe.finalUrl
                )
            )
        } catch (_: IOException) {
            AdapterResult.Failure(MediaAnalysisError.NetworkError())
        } catch (e: Exception) {
            AdapterResult.Failure(
                MediaAnalysisError.ProcessingFailure(
                    message = e.localizedMessage ?: "Failed to inspect direct media URL."
                )
            )
        }
    }

    private data class HttpProbe(
        val finalUrl: String,
        val httpCode: Int?,
        val contentType: String?,
        val contentLength: Long?,
        val dispositionFileName: String?
    )

    private fun probeRemoteHeaders(url: String): HttpProbe {
        val headReq = Request.Builder()
            .url(url)
            .head()
            .header("User-Agent", "MediaVault/1.0 (Android Personal Media Manager)")
            .build()

        httpClient.newCall(headReq).execute().use { resp ->
            if (resp.code == 405 || resp.code == 501) {
                // Fallback to single-byte Range GET when server forbids HEAD
                val getReq = Request.Builder()
                    .url(url)
                    .get()
                    .header("Range", "bytes=0-0")
                    .header("User-Agent", "MediaVault/1.0 (Android Personal Media Manager)")
                    .build()
                httpClient.newCall(getReq).execute().use { rangeResp ->
                    val contentRangeLen = rangeResp.header("Content-Range")
                        ?.substringAfterLast('/')
                        ?.toLongOrNull()
                    val len = contentRangeLen ?: rangeResp.header("Content-Length")?.toLongOrNull()?.takeIf { it > 1L }
                    return HttpProbe(
                        finalUrl = rangeResp.request.url.toString(),
                        httpCode = rangeResp.code,
                        contentType = rangeResp.header("Content-Type")?.substringBefore(';')?.trim(),
                        contentLength = len,
                        dispositionFileName = parseDispositionFilename(rangeResp.header("Content-Disposition"))
                    )
                }
            }
            return HttpProbe(
                finalUrl = resp.request.url.toString(),
                httpCode = resp.code,
                contentType = resp.header("Content-Type")?.substringBefore(';')?.trim(),
                contentLength = resp.header("Content-Length")?.toLongOrNull()?.takeIf { it >= 0L },
                dispositionFileName = parseDispositionFilename(resp.header("Content-Disposition"))
            )
        }
    }

    private data class RetrieverMetadata(
        val durationMs: Long? = null,
        val widthPx: Int? = null,
        val heightPx: Int? = null
    )

    private fun probeMediaRetriever(url: String): RetrieverMetadata {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(url, hashMapOf("User-Agent" to "MediaVault/1.0"))
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
            RetrieverMetadata(durationMs = duration, widthPx = width, heightPx = height)
        } catch (_: Exception) {
            RetrieverMetadata()
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun buildAvailableFormats(
        directUrl: String,
        category: MediaCategory,
        ext: String,
        resolutionLabel: String?,
        heightPx: Int?,
        fileSizeBytes: Long?,
        settings: UserSettings
    ): List<DownloadFormatOption> {
        return when (category) {
            MediaCategory.VIDEO -> {
                val resTag = resolutionLabel ?: "Original Source"
                buildList {
                    add(
                        DownloadFormatOption(
                            id = "video_original",
                            label = "$resTag (${ext.uppercase(Locale.US)})",
                            containerExt = ext,
                            mediaCategory = MediaCategory.VIDEO,
                            resolutionLabel = resTag,
                            heightPx = heightPx,
                            fileSizeBytes = fileSizeBytes,
                            downloadUrl = directUrl,
                            requiresAudioExtraction = false
                        )
                    )
                    // Real on-device audio extraction options via MediaExtractor/MediaCodec/MediaMuxer
                    listOf(
                        AudioBitrate.KBPS_320,
                        AudioBitrate.KBPS_256,
                        AudioBitrate.KBPS_192,
                        AudioBitrate.KBPS_128
                    ).forEach { bitrate ->
                        add(
                            DownloadFormatOption(
                                id = "extract_m4a_${bitrate.kbps}",
                                label = "Extract Audio • M4A (AAC) ${bitrate.label}",
                                containerExt = "m4a",
                                mediaCategory = MediaCategory.AUDIO,
                                bitrateKbps = bitrate.kbps,
                                downloadUrl = directUrl,
                                requiresAudioExtraction = true,
                                targetAudioFormat = AudioFormatOption.M4A
                            )
                        )
                    }
                    add(
                        DownloadFormatOption(
                            id = "extract_wav",
                            label = "Extract Audio • WAV (Uncompressed PCM)",
                            containerExt = "wav",
                            mediaCategory = MediaCategory.AUDIO,
                            downloadUrl = directUrl,
                            requiresAudioExtraction = true,
                            targetAudioFormat = AudioFormatOption.WAV
                        )
                    )
                    add(
                        DownloadFormatOption(
                            id = "extract_original_audio",
                            label = "Extract Audio • Original Track (Lossless)",
                            containerExt = "m4a",
                            mediaCategory = MediaCategory.AUDIO,
                            downloadUrl = directUrl,
                            requiresAudioExtraction = true,
                            targetAudioFormat = AudioFormatOption.ORIGINAL_AUDIO
                        )
                    )
                }.sortedByDescending {
                    if (it.id.contains(settings.defaultAudioBitrate.kbps.toString())) 1 else 0
                }
            }
            MediaCategory.AUDIO -> {
                listOf(
                    DownloadFormatOption(
                        id = "audio_original",
                        label = "Original Audio (${ext.uppercase(Locale.US)})",
                        containerExt = ext,
                        mediaCategory = MediaCategory.AUDIO,
                        fileSizeBytes = fileSizeBytes,
                        downloadUrl = directUrl
                    ),
                    DownloadFormatOption(
                        id = "audio_convert_wav",
                        label = "Convert to WAV (PCM)",
                        containerExt = "wav",
                        mediaCategory = MediaCategory.AUDIO,
                        downloadUrl = directUrl,
                        requiresAudioExtraction = true,
                        targetAudioFormat = AudioFormatOption.WAV
                    )
                )
            }
            MediaCategory.IMAGE -> {
                listOf(
                    DownloadFormatOption(
                        id = "img_original",
                        label = "Original Resolution (${ext.uppercase(Locale.US)})",
                        containerExt = ext,
                        mediaCategory = MediaCategory.IMAGE,
                        resolutionLabel = "Original",
                        fileSizeBytes = fileSizeBytes,
                        downloadUrl = directUrl,
                        imageQualityOption = ImageQualityOption.ORIGINAL
                    ),
                    DownloadFormatOption(
                        id = "img_high",
                        label = "High Quality (92% JPEG)",
                        containerExt = "jpg",
                        mediaCategory = MediaCategory.IMAGE,
                        resolutionLabel = "High Quality",
                        downloadUrl = directUrl,
                        imageQualityOption = ImageQualityOption.HIGH
                    ),
                    DownloadFormatOption(
                        id = "img_standard",
                        label = "Standard Quality (75% JPEG)",
                        containerExt = "jpg",
                        mediaCategory = MediaCategory.IMAGE,
                        resolutionLabel = "Standard Quality",
                        downloadUrl = directUrl,
                        imageQualityOption = ImageQualityOption.STANDARD
                    )
                )
            }
        }
    }

    private fun detectCategory(contentType: String, ext: String): MediaCategory? {
        return when {
            contentType.startsWith("video/") -> MediaCategory.VIDEO
            contentType.startsWith("audio/") -> MediaCategory.AUDIO
            contentType.startsWith("image/") -> MediaCategory.IMAGE
            ext in setOf("mp4", "m4v", "mov", "webm", "mkv", "3gp") -> MediaCategory.VIDEO
            ext in setOf("mp3", "m4a", "wav", "aac", "ogg", "flac", "opus") -> MediaCategory.AUDIO
            ext in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp") -> MediaCategory.IMAGE
            else -> null
        }
    }

    private fun extractExtension(url: String): String {
        val path = runCatching { URI(url).path }.getOrNull().orEmpty()
        val last = path.substringAfterLast('/', "")
        return if (last.contains('.')) last.substringAfterLast('.').lowercase(Locale.US).take(6) else ""
    }

    private fun extractFileName(url: String, category: MediaCategory, ext: String): String {
        val path = runCatching { URI(url).path }.getOrNull().orEmpty()
        val last = path.substringAfterLast('/', "").substringBefore('?')
        if (last.isNotBlank() && last != "/") return last
        val fallbackExt = ext.ifBlank {
            when (category) {
                MediaCategory.VIDEO -> "mp4"
                MediaCategory.AUDIO -> "m4a"
                MediaCategory.IMAGE -> "jpg"
            }
        }
        return "media_vault_${System.currentTimeMillis()}.$fallbackExt"
    }

    private fun extensionFromMime(mime: String, category: MediaCategory): String {
        return when {
            mime.contains("mp4") -> "mp4"
            mime.contains("webm") -> "webm"
            mime.contains("quicktime") -> "mov"
            mime.contains("mpeg") -> "mp3"
            mime.contains("wav") -> "wav"
            mime.contains("aac") -> "aac"
            mime.contains("png") -> "png"
            mime.contains("webp") -> "webp"
            mime.contains("jpeg") || mime.contains("jpg") -> "jpg"
            else -> when (category) {
                MediaCategory.VIDEO -> "mp4"
                MediaCategory.AUDIO -> "m4a"
                MediaCategory.IMAGE -> "jpg"
            }
        }
    }

    private fun parseDispositionFilename(header: String?): String? {
        if (header.isNullOrBlank()) return null
        val regex = Regex("""filename\*?=(?:UTF-8'')?["']?([^"';]+)["']?""", RegexOption.IGNORE_CASE)
        return regex.find(header)?.groupValues?.getOrNull(1)?.trim()
    }

    private fun formatResolutionLabel(width: Int, height: Int): String {
        val minDim = minOf(width, height)
        val tier = when {
            minDim >= 2160 -> "2160p 4K"
            minDim >= 1440 -> "1440p 2K"
            minDim >= 1080 -> "1080p Full HD"
            minDim >= 720 -> "720p HD"
            minDim >= 480 -> "480p"
            minDim >= 360 -> "360p"
            minDim >= 240 -> "240p"
            else -> "${minDim}p"
        }
        return "$tier (${width}×${height})"
    }
}
