package com.example.domain.model

enum class PlatformType(
    val displayName: String,
    val shortCode: String,
    val supportsPublicMetadata: Boolean,
    val allowsDirectUnauthenticatedDownload: Boolean
) {
    YOUTUBE("YouTube", "YT", true, false),
    YOUTUBE_SHORTS("YouTube Shorts", "Shorts", true, false),
    INSTAGRAM("Instagram", "IG", false, false),
    INSTAGRAM_REELS("Instagram Reels", "Reels", false, false),
    INSTAGRAM_STORIES("Instagram Stories", "Stories", false, false),
    TIKTOK("TikTok", "TT", true, false),
    SNAPCHAT("Snapchat", "Snap", false, false),
    FACEBOOK("Facebook", "FB", false, false),
    FACEBOOK_REELS("Facebook Reels", "FB Reels", false, false),
    X_TWITTER("X (Twitter)", "X", false, false),
    REDDIT("Reddit", "Reddit", true, true),
    PINTEREST("Pinterest", "Pin", false, false),
    VIMEO("Vimeo", "Vimeo", true, false),
    DAILYMOTION("Dailymotion", "DM", true, false),
    DIRECT_MEDIA("Direct Media URL", "Direct", true, true),
    UNSUPPORTED("Unsupported Source", "Other", false, false)
}

enum class MediaCategory(val label: String) {
    VIDEO("Video"),
    AUDIO("Audio"),
    IMAGE("Image")
}

enum class VideoQualityPreference(val label: String, val heightPx: Int?) {
    HIGHEST("Highest Available", null),
    Q_2160P("2160p 4K", 2160),
    Q_1440P("1440p 2K", 1440),
    Q_1080P("1080p Full HD", 1080),
    Q_720P("720p HD", 720),
    Q_480P("480p", 480),
    Q_360P("360p", 360),
    Q_240P("240p", 240),
    Q_144P("144p", 144),
    ORIGINAL("Original Quality", null)
}

enum class AudioFormatOption(val label: String, val extension: String, val mimeType: String) {
    M4A("M4A (AAC)", "m4a", "audio/mp4"),
    WAV("WAV (PCM)", "wav", "audio/wav"),
    ORIGINAL_AUDIO("Original Audio", "m4a", "audio/mp4"),
    MP3("MP3", "mp3", "audio/mpeg")
}

enum class AudioBitrate(val kbps: Int, val label: String) {
    KBPS_128(128, "128 kbps"),
    KBPS_192(192, "192 kbps"),
    KBPS_256(256, "256 kbps"),
    KBPS_320(320, "320 kbps")
}

enum class ImageQualityOption(val label: String, val jpegQuality: Int?) {
    ORIGINAL("Original Resolution", null),
    HIGH("High Quality (92%)", 92),
    STANDARD("Standard Quality (75%)", 75)
}

enum class ThemeMode(val label: String) {
    DARK("Obsidian Dark"),
    LIGHT("Alabaster Light"),
    SYSTEM("System Default")
}

enum class SaveLocationMode(val label: String, val subtitle: String) {
    VAULT_AND_MEDIASTORE("Private Vault + Device Gallery/Downloads", "Best for instant preview and saving to Android Downloads/Movies/Music/Pictures"),
    PRIVATE_VAULT_ONLY("Private App Vault Only", "Keeps media strictly inside Media Vault's encrypted app storage"),
    PUBLIC_MEDIASTORE("Export to Public Device Folders", "Saves directly into Downloads/MediaVault via Android MediaStore")
}

data class UserSettings(
    val defaultVideoQuality: VideoQualityPreference = VideoQualityPreference.HIGHEST,
    val defaultAudioFormat: AudioFormatOption = AudioFormatOption.M4A,
    val defaultAudioBitrate: AudioBitrate = AudioBitrate.KBPS_256,
    val defaultSaveLocation: SaveLocationMode = SaveLocationMode.VAULT_AND_MEDIASTORE,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val personalAdapterBaseUrl: String = ""
)

data class DownloadFormatOption(
    val id: String,
    val label: String,
    val containerExt: String,
    val mediaCategory: MediaCategory,
    val resolutionLabel: String? = null,
    val heightPx: Int? = null,
    val bitrateKbps: Int? = null,
    val fileSizeBytes: Long? = null,
    val downloadUrl: String? = null,
    val requiresAudioExtraction: Boolean = false,
    val targetAudioFormat: AudioFormatOption? = null,
    val imageQualityOption: ImageQualityOption? = null,
    val isWatermarkFreeOriginal: Boolean = true
)

sealed interface DownloadCapability {
    data object DirectDownloadAvailable : DownloadCapability
    data class OfficialExportRequired(
        val limitationReason: String,
        val officialMethodTitle: String,
        val officialSteps: List<String>,
        val officialPortalUrl: String
    ) : DownloadCapability
}

data class MediaMetadataResult(
    val inputUrl: String,
    val normalizedUrl: String,
    val platform: PlatformType,
    val title: String,
    val author: String? = null,
    val thumbnailUrl: String? = null,
    val durationMs: Long? = null,
    val fileSizeBytes: Long? = null,
    val resolutionLabel: String? = null,
    val mediaCategory: MediaCategory,
    val availableFormats: List<DownloadFormatOption>,
    val capability: DownloadCapability,
    val previewStreamUrl: String? = null,
    val watermarkNotice: String = "Original watermark-free source preserved when provided. Third-party watermarks are never removed or altered."
)

sealed interface MediaAnalysisError {
    val title: String
    val message: String

    data class InvalidUrl(
        override val title: String = "Invalid URL",
        override val message: String = "Please enter a valid http:// or https:// media link."
    ) : MediaAnalysisError

    data class UnsupportedPlatform(
        override val title: String = "Unsupported Platform",
        override val message: String = "This domain is not recognized as a supported platform or direct media file URL."
    ) : MediaAnalysisError

    data class PrivateOrInaccessible(
        override val title: String = "Private or Protected Content",
        override val message: String = "This content requires login, is private, or is protected by access controls that Media Vault will not bypass."
    ) : MediaAnalysisError

    data class ExpiredLink(
        override val title: String = "Expired or Removed Link",
        override val message: String = "The source returned 404/410. Signed media links expire after a short window."
    ) : MediaAnalysisError

    data class UnsupportedFormat(
        override val title: String = "Unsupported Media Format",
        override val message: String = "The remote server returned an unsupported or non-media content type."
    ) : MediaAnalysisError

    data class UnavailableResolution(
        override val title: String = "Resolution Not Available",
        override val message: String = "The requested resolution is not offered by this source."
    ) : MediaAnalysisError

    data class NetworkError(
        override val title: String = "Network Connection Error",
        override val message: String = "Unable to reach the media source. Check your connection and try again."
    ) : MediaAnalysisError

    data class ProcessingFailure(
        override val title: String = "Processing Failed",
        override val message: String = "Media metadata or audio extraction failed on this file."
    ) : MediaAnalysisError

    data class FileTooLarge(
        override val title: String = "File Exceeds Device Buffer Limit",
        override val message: String = "This media file exceeds safe on-device processing limits (2 GB)."
    ) : MediaAnalysisError
}

data class ActiveDownloadTask(
    val id: String,
    val url: String,
    val title: String,
    val platform: PlatformType,
    val formatLabel: String,
    val category: MediaCategory,
    val progress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long? = null,
    val status: TaskStatus = TaskStatus.QUEUED,
    val statusDetail: String = "Queued",
    val errorMessage: String? = null
)

enum class TaskStatus {
    QUEUED,
    FETCHING_INFO,
    DOWNLOADING,
    EXTRACTING_AUDIO,
    COMPLETED,
    FAILED,
    REQUIRES_OFFICIAL_EXPORT
}

data class BatchItemState(
    val id: String,
    val rawUrl: String,
    val platform: PlatformType,
    val title: String? = null,
    val status: TaskStatus = TaskStatus.QUEUED,
    val progress: Float = 0f,
    val detail: String = "Ready to process",
    val error: MediaAnalysisError? = null,
    val result: MediaMetadataResult? = null
)
