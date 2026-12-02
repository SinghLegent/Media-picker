package com.example.data.source

import com.example.domain.model.DownloadCapability
import com.example.domain.model.DownloadFormatOption
import com.example.domain.model.MediaAnalysisError
import com.example.domain.model.MediaCategory
import com.example.domain.model.MediaMetadataResult
import com.example.domain.model.PlatformType
import com.example.domain.model.UserSettings
import com.example.domain.platform.PlatformDetector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder

/**
 * Modular adapter for supported social & streaming platforms.
 *
 * Strictly obeys platform Terms of Service and user privacy:
 * - Uses official unauthenticated oEmbed endpoints (YouTube, Vimeo, Dailymotion, TikTok) and
 *   public unauthenticated Reddit JSON when accessible.
 * - Never requests social passwords, cookies, or auth tokens.
 * - Never bypasses DRM, login walls, or private protections.
 * - Optionally queries the user's own local household adapter endpoint if explicitly configured in Settings.
 */
class PlatformMetadataAdapter(
    private val httpClient: OkHttpClient,
    private val directMediaAdapter: DirectMediaAdapter
) : MediaSourceAdapter {

    override fun canHandle(platform: PlatformType): Boolean {
        return platform != PlatformType.DIRECT_MEDIA && platform != PlatformType.UNSUPPORTED
    }

    override suspend fun inspect(
        rawUrl: String,
        normalizedUrl: String,
        platform: PlatformType,
        settings: UserSettings
    ): AdapterResult = withContext(Dispatchers.IO) {
        // 1. If the user configured a private self-hosted household backend adapter, query it first
        if (settings.personalAdapterBaseUrl.isNotBlank()) {
            val customResult = queryPersonalAdapter(settings.personalAdapterBaseUrl, rawUrl, normalizedUrl, platform)
            if (customResult != null) return@withContext customResult
        }

        // 2. Reddit public unauthenticated post JSON / direct media resolution
        if (platform == PlatformType.REDDIT) {
            val redditResult = inspectRedditPublic(rawUrl, normalizedUrl, settings)
            if (redditResult != null) return@withContext redditResult
        }

        // 3. Official oEmbed endpoints (public metadata & thumbnails only)
        val oEmbed = when (platform) {
            PlatformType.YOUTUBE, PlatformType.YOUTUBE_SHORTS ->
                fetchOEmbed("https://www.youtube.com/oembed?format=json&url=${encode(normalizedUrl)}")
            PlatformType.VIMEO ->
                fetchOEmbed("https://vimeo.com/api/oembed.json?url=${encode(normalizedUrl)}")
            PlatformType.DAILYMOTION ->
                fetchOEmbed("https://www.dailymotion.com/services/oembed?format=json&url=${encode(normalizedUrl)}")
            PlatformType.TIKTOK ->
                fetchOEmbed("https://www.tiktok.com/oembed?url=${encode(normalizedUrl)}")
            else -> null
        }

        if (oEmbed?.httpError != null) {
            when (oEmbed.httpError) {
                401, 403 -> return@withContext AdapterResult.Failure(MediaAnalysisError.PrivateOrInaccessible())
                404, 410 -> return@withContext AdapterResult.Failure(MediaAnalysisError.ExpiredLink())
            }
        }

        val guide = PlatformDetector.getPlatformGuide(platform)
        val capability = PlatformDetector.toOfficialCapability(platform)

        val title = oEmbed?.title?.takeIf { it.isNotBlank() } ?: "${guide.title} Media Link"
        val author = oEmbed?.authorName
        val thumbnailUrl = oEmbed?.thumbnailUrl
        val durationMs = oEmbed?.durationSeconds?.let { it * 1000L }
        val resolutionLabel = if (oEmbed?.width != null && oEmbed.height != null) {
            "${minOf(oEmbed.width, oEmbed.height)}p (${oEmbed.width}×${oEmbed.height})"
        } else {
            null
        }

        AdapterResult.Success(
            MediaMetadataResult(
                inputUrl = rawUrl,
                normalizedUrl = normalizedUrl,
                platform = platform,
                title = title,
                author = author,
                thumbnailUrl = thumbnailUrl,
                durationMs = durationMs,
                fileSizeBytes = null,
                resolutionLabel = resolutionLabel,
                mediaCategory = MediaCategory.VIDEO,
                availableFormats = emptyList(),
                capability = capability
            )
        )
    }

    private suspend fun inspectRedditPublic(
        rawUrl: String,
        normalizedUrl: String,
        settings: UserSettings
    ): AdapterResult? {
        // Direct i.redd.it or v.redd.it URL
        val lower = normalizedUrl.lowercase()
        if (lower.contains("i.redd.it/") || lower.contains("v.redd.it/")) {
            return directMediaAdapter.inspect(rawUrl, normalizedUrl, PlatformType.DIRECT_MEDIA, settings)
        }

        return try {
            val cleanBase = normalizedUrl.substringBefore('?').trimEnd('/')
            val jsonUrl = "$cleanBase.json?raw_json=1"
            val req = Request.Builder()
                .url(jsonUrl)
                .header("User-Agent", "android:com.aistudio.mediavault:1.0 (personal household reader)")
                .build()

            httpClient.newCall(req).execute().use { resp ->
                when (resp.code) {
                    401, 403 -> return AdapterResult.Failure(MediaAnalysisError.PrivateOrInaccessible())
                    404, 410 -> return AdapterResult.Failure(MediaAnalysisError.ExpiredLink())
                    !in 200..299 -> return null
                }
                val body = resp.body?.string() ?: return null
                val rootArray = JSONArray(body)
                val postData = rootArray.optJSONObject(0)
                    ?.optJSONObject("data")
                    ?.optJSONArray("children")
                    ?.optJSONObject(0)
                    ?.optJSONObject("data") ?: return null

                val title = postData.optString("title", "Reddit Post")
                val author = postData.optString("author", "").takeIf { it.isNotBlank() }?.let { "u/$it" }
                val destUrl = postData.optString("url_overridden_by_dest", postData.optString("url", ""))
                val redditVideoFallback = postData.optJSONObject("secure_media")
                    ?.optJSONObject("reddit_video")
                    ?.optString("fallback_url")
                    ?.takeIf { it.isNotBlank() }
                    ?: postData.optJSONObject("media")
                        ?.optJSONObject("reddit_video")
                        ?.optString("fallback_url")
                        ?.takeIf { it.isNotBlank() }

                val directStream = when {
                    !redditVideoFallback.isNullOrBlank() -> redditVideoFallback
                    destUrl.contains("i.redd.it") -> destUrl
                    else -> null
                }

                if (directStream != null) {
                    val inspected = directMediaAdapter.inspect(rawUrl, directStream, PlatformType.DIRECT_MEDIA, settings)
                    if (inspected is AdapterResult.Success) {
                        return AdapterResult.Success(
                            inspected.metadata.copy(
                                inputUrl = rawUrl,
                                normalizedUrl = normalizedUrl,
                                platform = PlatformType.REDDIT,
                                title = title,
                                author = author ?: inspected.metadata.author
                            )
                        )
                    }
                }

                // Fallback to official guidance with real post metadata
                val thumb = postData.optString("thumbnail", "").takeIf { it.startsWith("http") }
                AdapterResult.Success(
                    MediaMetadataResult(
                        inputUrl = rawUrl,
                        normalizedUrl = normalizedUrl,
                        platform = PlatformType.REDDIT,
                        title = title,
                        author = author,
                        thumbnailUrl = thumb,
                        mediaCategory = MediaCategory.VIDEO,
                        availableFormats = emptyList(),
                        capability = PlatformDetector.toOfficialCapability(PlatformType.REDDIT)
                    )
                )
            }
        } catch (_: IOException) {
            AdapterResult.Failure(MediaAnalysisError.NetworkError())
        } catch (_: Exception) {
            null
        }
    }

    private fun queryPersonalAdapter(
        baseUrl: String,
        rawUrl: String,
        normalizedUrl: String,
        platform: PlatformType
    ): AdapterResult? {
        return try {
            val endpoint = baseUrl.trimEnd('/') + "/api/inspect"
            val payload = JSONObject().put("url", normalizedUrl).toString()
            val req = Request.Builder()
                .url(endpoint)
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val json = JSONObject(resp.body?.string() ?: return null)
                val title = json.optString("title", "${platform.displayName} Media")
                val author = json.optString("author", "").takeIf { it.isNotBlank() }
                val thumb = json.optString("thumbnailUrl", "").takeIf { it.isNotBlank() }
                val durationMs = json.optLong("durationMs", -1L).takeIf { it > 0L }
                val categoryStr = json.optString("mediaCategory", "VIDEO")
                val category = runCatching { MediaCategory.valueOf(categoryStr) }.getOrDefault(MediaCategory.VIDEO)

                val formatsJson = json.optJSONArray("formats") ?: JSONArray()
                val formats = buildList {
                    for (i in 0 until formatsJson.length()) {
                        val item = formatsJson.optJSONObject(i) ?: continue
                        val dlUrl = item.optString("downloadUrl", "").takeIf { it.isNotBlank() } ?: continue
                        add(
                            DownloadFormatOption(
                                id = item.optString("id", "fmt_$i"),
                                label = item.optString("label", "Source Format"),
                                containerExt = item.optString("ext", "mp4"),
                                mediaCategory = runCatching {
                                    MediaCategory.valueOf(item.optString("category", category.name))
                                }.getOrDefault(category),
                                resolutionLabel = item.optString("resolution", "").takeIf { it.isNotBlank() },
                                heightPx = item.optInt("height", -1).takeIf { it > 0 },
                                bitrateKbps = item.optInt("bitrateKbps", -1).takeIf { it > 0 },
                                fileSizeBytes = item.optLong("fileSizeBytes", -1L).takeIf { it > 0L },
                                downloadUrl = dlUrl
                            )
                        )
                    }
                }

                if (formats.isEmpty()) return null

                AdapterResult.Success(
                    MediaMetadataResult(
                        inputUrl = rawUrl,
                        normalizedUrl = normalizedUrl,
                        platform = platform,
                        title = title,
                        author = author,
                        thumbnailUrl = thumb,
                        durationMs = durationMs,
                        fileSizeBytes = formats.firstOrNull()?.fileSizeBytes,
                        resolutionLabel = formats.firstOrNull()?.resolutionLabel,
                        mediaCategory = category,
                        availableFormats = formats,
                        capability = DownloadCapability.DirectDownloadAvailable,
                        previewStreamUrl = formats.firstOrNull()?.downloadUrl
                    )
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    private data class OEmbedResponse(
        val title: String? = null,
        val authorName: String? = null,
        val thumbnailUrl: String? = null,
        val width: Int? = null,
        val height: Int? = null,
        val durationSeconds: Long? = null,
        val httpError: Int? = null
    )

    private fun fetchOEmbed(oEmbedUrl: String): OEmbedResponse? {
        return try {
            val req = Request.Builder()
                .url(oEmbedUrl)
                .header("User-Agent", "MediaVault/1.0")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return OEmbedResponse(httpError = resp.code)
                }
                val json = JSONObject(resp.body?.string() ?: return null)
                OEmbedResponse(
                    title = json.optString("title", "").takeIf { it.isNotBlank() },
                    authorName = json.optString("author_name", "").takeIf { it.isNotBlank() },
                    thumbnailUrl = json.optString("thumbnail_url", "").takeIf { it.isNotBlank() },
                    width = json.optInt("width", -1).takeIf { it > 0 },
                    height = json.optInt("height", -1).takeIf { it > 0 },
                    durationSeconds = json.optLong("duration", -1L).takeIf { it > 0L }
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
}
