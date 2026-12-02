package com.example.domain.platform

import com.example.domain.model.DownloadCapability
import com.example.domain.model.PlatformType
import java.net.URI
import java.util.Locale

data class PlatformGuide(
    val platform: PlatformType,
    val title: String,
    val summary: String,
    val limitationReason: String,
    val officialMethodTitle: String,
    val officialSteps: List<String>,
    val officialPortalUrl: String
)

object PlatformDetector {

    private val directMediaExtensions = setOf(
        "mp4", "m4v", "mov", "webm", "mkv", "3gp",
        "mp3", "m4a", "wav", "aac", "ogg", "flac", "opus",
        "jpg", "jpeg", "png", "webp", "gif", "bmp"
    )

    val supportedShowcasePlatforms: List<PlatformType> = listOf(
        PlatformType.YOUTUBE,
        PlatformType.YOUTUBE_SHORTS,
        PlatformType.INSTAGRAM,
        PlatformType.INSTAGRAM_REELS,
        PlatformType.INSTAGRAM_STORIES,
        PlatformType.TIKTOK,
        PlatformType.SNAPCHAT,
        PlatformType.FACEBOOK,
        PlatformType.FACEBOOK_REELS,
        PlatformType.X_TWITTER,
        PlatformType.REDDIT,
        PlatformType.PINTEREST,
        PlatformType.VIMEO,
        PlatformType.DAILYMOTION,
        PlatformType.DIRECT_MEDIA
    )

    fun normalizeAndValidateUrl(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null
        val candidate = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else if (trimmed.contains('.') && !trimmed.contains(' ')) {
            "https://$trimmed"
        } else {
            return null
        }

        return try {
            val uri = URI(candidate)
            val scheme = uri.scheme?.lowercase(Locale.US)
            val host = uri.host?.lowercase(Locale.US)
            if ((scheme == "http" || scheme == "https") && !host.isNullOrBlank() && host.contains('.')) {
                uri.toString()
            } else if ((scheme == "http" || scheme == "https") && (host == "localhost" || host == "127.0.0.1")) {
                uri.toString()
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun detectPlatform(rawUrl: String): PlatformType {
        val normalized = normalizeAndValidateUrl(rawUrl) ?: return PlatformType.UNSUPPORTED
        val uri = try {
            URI(normalized)
        } catch (_: Exception) {
            return PlatformType.UNSUPPORTED
        }

        val host = (uri.host ?: return PlatformType.UNSUPPORTED)
            .lowercase(Locale.US)
            .removePrefix("www.")
            .removePrefix("m.")
        val path = (uri.path ?: "").lowercase(Locale.US)

        // Direct media extension check first when not a known web page wrapper
        val ext = path.substringAfterLast('/', "").substringAfterLast('.', "")
        if (ext in directMediaExtensions) {
            return PlatformType.DIRECT_MEDIA
        }

        return when {
            host == "youtu.be" || host.endsWith("youtube.com") || host.endsWith("youtube-nocookie.com") -> {
                if (path.startsWith("/shorts/")) PlatformType.YOUTUBE_SHORTS else PlatformType.YOUTUBE
            }
            host.endsWith("instagram.com") || host == "instagr.am" -> {
                when {
                    path.startsWith("/reel/") || path.startsWith("/reels/") -> PlatformType.INSTAGRAM_REELS
                    path.startsWith("/stories/") -> PlatformType.INSTAGRAM_STORIES
                    else -> PlatformType.INSTAGRAM
                }
            }
            host.endsWith("tiktok.com") -> PlatformType.TIKTOK
            host.endsWith("snapchat.com") -> PlatformType.SNAPCHAT
            host.endsWith("facebook.com") || host == "fb.watch" || host == "fb.com" -> {
                if (path.startsWith("/reel/") || path.startsWith("/reels/")) {
                    PlatformType.FACEBOOK_REELS
                } else {
                    PlatformType.FACEBOOK
                }
            }
            host == "x.com" || host.endsWith(".x.com") || host == "twitter.com" || host.endsWith(".twitter.com") || host == "t.co" -> {
                PlatformType.X_TWITTER
            }
            host.endsWith("reddit.com") || host == "redd.it" || host == "v.redd.it" || host == "i.redd.it" -> {
                PlatformType.REDDIT
            }
            host.endsWith("pinterest.com") || host.startsWith("pinterest.") || host == "pin.it" -> {
                PlatformType.PINTEREST
            }
            host.endsWith("vimeo.com") -> PlatformType.VIMEO
            host.endsWith("dailymotion.com") || host == "dai.ly" -> PlatformType.DAILYMOTION
            else -> {
                // Unknown host without direct extension: treat as candidate direct media if HEAD returns media/*
                PlatformType.DIRECT_MEDIA
            }
        }
    }

    fun getPlatformGuide(platform: PlatformType): PlatformGuide {
        return when (platform) {
            PlatformType.YOUTUBE, PlatformType.YOUTUBE_SHORTS -> PlatformGuide(
                platform = platform,
                title = platform.displayName,
                summary = "Metadata & thumbnail preview via YouTube oEmbed. Direct stream extraction is restricted by YouTube Terms of Service & DRM.",
                limitationReason = "YouTube prohibits unauthorized third-party stream downloading and protects media streams with encrypted signatures.",
                officialMethodTitle = "Official YouTube Download & Creator Export",
                officialSteps = listOf(
                    "For offline viewing: use the official Download button inside the YouTube app (YouTube Premium or eligible videos).",
                    "For your own uploaded videos: open YouTube Studio > Content > Details menu > Download MP4.",
                    "For full personal archive export: use Google Takeout (YouTube and YouTube Music)."
                ),
                officialPortalUrl = "https://studio.youtube.com/"
            )
            PlatformType.INSTAGRAM, PlatformType.INSTAGRAM_REELS, PlatformType.INSTAGRAM_STORIES -> PlatformGuide(
                platform = platform,
                title = platform.displayName,
                summary = "Authorised creator downloads & Instagram Data Export supported. Private stories and login-walled posts are never bypassed.",
                limitationReason = "Instagram requires authenticated sessions and restricts automated scraping of Posts, Reels, and Stories.",
                officialMethodTitle = "Official Instagram Download & Archive Export",
                officialSteps = listOf(
                    "For eligible Reels: tap Share > Download inside the Instagram app when the creator permits downloads.",
                    "For your own Stories & Posts: open Your Activity > Archive or Account Center > Download Your Information.",
                    "Once saved to your phone, use Media Vault's Local Audio Extractor to extract M4A/WAV audio."
                ),
                officialPortalUrl = "https://accountscenter.instagram.com/"
            )
            PlatformType.TIKTOK -> PlatformGuide(
                platform = platform,
                title = "TikTok",
                summary = "Public oEmbed preview supported when accessible. Official in-app Save Video or TikTok Data Export is required.",
                limitationReason = "TikTok signs media URLs to authenticated requests and enforces creator download permissions and attribution watermarks.",
                officialMethodTitle = "Official TikTok Save & Data Export",
                officialSteps = listOf(
                    "Tap the Share icon on the TikTok video and select 'Save video' if enabled by the creator.",
                    "For your own watermark-free original drafts: export directly from TikTok Studio / Drafts before posting.",
                    "For full personal history: Profile > Menu > Settings and Privacy > Account > Download your data."
                ),
                officialPortalUrl = "https://www.tiktok.com/setting/download-your-data"
            )
            PlatformType.SNAPCHAT -> PlatformGuide(
                platform = platform,
                title = "Snapchat",
                summary = "Snapchat Memories & authorised My Data exports only. Private Snaps and Stories are never bypassed.",
                limitationReason = "Snapchat enforces strict ephemeral encryption and authenticated Memories access.",
                officialMethodTitle = "Official Snapchat Memories & Data Export",
                officialSteps = listOf(
                    "Open Snapchat Memories, press and hold your Snap, and tap Export > Download to Device.",
                    "For bulk personal exports: sign in at accounts.snapchat.com > My Data to request a ZIP archive."
                ),
                officialPortalUrl = "https://accounts.snapchat.com/"
            )
            PlatformType.FACEBOOK, PlatformType.FACEBOOK_REELS -> PlatformGuide(
                platform = platform,
                title = platform.displayName,
                summary = "Authorised Facebook Creator / Your Information exports. Login-walled and private reels are never bypassed.",
                limitationReason = "Facebook restricts unauthenticated media extraction and protects private group/friend media behind session auth.",
                officialMethodTitle = "Official Facebook Video & Data Export",
                officialSteps = listOf(
                    "For your own videos: open the video post menu > Download video, or export from Meta Business Suite.",
                    "For personal archive: Settings & Privacy > Settings > Accounts Center > Download your information."
                ),
                officialPortalUrl = "https://www.facebook.com/dyi/"
            )
            PlatformType.X_TWITTER -> PlatformGuide(
                platform = platform,
                title = "X (Twitter)",
                summary = "Supports official creator downloads and X Archive exports. Authenticated API / X Premium download controls are respected.",
                limitationReason = "X gates media streams behind authenticated API tokens and creator download flags.",
                officialMethodTitle = "Official X Media Download & Archive",
                officialSteps = listOf(
                    "If the post permits downloads (or via X Premium): tap the three-dot menu on the video and select Download video.",
                    "For your own uploads: visit X Media Studio or Settings > Your Account > Download an archive of your data."
                ),
                officialPortalUrl = "https://x.com/settings/download_your_data"
            )
            PlatformType.REDDIT -> PlatformGuide(
                platform = platform,
                title = "Reddit",
                summary = "Public unauthenticated i.redd.it images and v.redd.it MP4 streams are resolved directly when publicly exposed without DRM.",
                limitationReason = "Private subreddits, quarantined posts, or external DRM embeds cannot be downloaded directly.",
                officialMethodTitle = "Official Reddit Save & Data Request",
                officialSteps = listOf(
                    "For public i.redd.it images and v.redd.it videos, Media Vault resolves the direct media stream automatically.",
                    "For private or account-only media: use Reddit's official GDPR/data request portal."
                ),
                officialPortalUrl = "https://www.reddit.com/settings/data-request"
            )
            PlatformType.PINTEREST -> PlatformGuide(
                platform = platform,
                title = "Pinterest",
                summary = "Respects Pinterest creator copyright controls and official in-app Pin image downloads.",
                limitationReason = "Pinterest serves protected board media and video streams behind authenticated endpoints.",
                officialMethodTitle = "Official Pinterest Image Download",
                officialSteps = listOf(
                    "Open the Pin in the Pinterest app or web, tap the three-dot menu (•••), and choose 'Download image'.",
                    "For your own Idea Pins / Uploads: export from Pinterest Business Hub."
                ),
                officialPortalUrl = "https://www.pinterest.com/"
            )
            PlatformType.VIMEO -> PlatformGuide(
                platform = platform,
                title = "Vimeo",
                summary = "Public metadata via official Vimeo oEmbed API. Direct downloads apply only when the creator enables public download links.",
                limitationReason = "Vimeo enforces creator-controlled privacy, domain whitelisting, and HLS DRM for paid/private videos.",
                officialMethodTitle = "Official Vimeo Creator Download",
                officialSteps = listOf(
                    "If the creator enabled downloads: click the 'Download' button directly below the player on Vimeo.com.",
                    "For your own uploads: open Vimeo Library > Video Settings > Distribution > File download."
                ),
                officialPortalUrl = "https://vimeo.com/manage/videos"
            )
            PlatformType.DAILYMOTION -> PlatformGuide(
                platform = platform,
                title = "Dailymotion",
                summary = "Public metadata via official Dailymotion oEmbed API. Studio exports are supported for your own channel.",
                limitationReason = "Dailymotion delivers adaptive DRM/HLS streams that prohibit unauthorized third-party extraction.",
                officialMethodTitle = "Official Dailymotion Studio Export",
                officialSteps = listOf(
                    "For your own channel videos: sign in to Dailymotion Studio > Media > Export original source file.",
                    "Use Dailymotion's official app offline feature where supported."
                ),
                officialPortalUrl = "https://www.dailymotion.com/partner"
            )
            PlatformType.DIRECT_MEDIA -> PlatformGuide(
                platform = platform,
                title = "Direct Media URL",
                summary = "Full direct download, resolution detection, image quality export, and local M4A/WAV audio extraction for authorized MP4, MP3, M4A, WAV, JPG, PNG, and WebP URLs.",
                limitationReason = "Requires a publicly reachable or authorized local-network HTTP/HTTPS direct media endpoint.",
                officialMethodTitle = "Direct Source Verification",
                officialSteps = listOf(
                    "Paste any direct .mp4, .mov, .mp3, .m4a, .wav, .jpg, or .png URL.",
                    "Media Vault verifies HTTP headers, real file size, resolution, and duration before downloading."
                ),
                officialPortalUrl = ""
            )
            PlatformType.UNSUPPORTED -> PlatformGuide(
                platform = platform,
                title = "Unsupported Source",
                summary = "Unknown URL or domain.",
                limitationReason = "This URL does not match a recognized platform or direct media file.",
                officialMethodTitle = "Verify Link Format",
                officialSteps = listOf(
                    "Ensure the link starts with https:// and points to a supported platform or direct media file (.mp4, .mp3, .jpg, .png)."
                ),
                officialPortalUrl = ""
            )
        }
    }

    fun toOfficialCapability(platform: PlatformType): DownloadCapability.OfficialExportRequired {
        val guide = getPlatformGuide(platform)
        return DownloadCapability.OfficialExportRequired(
            limitationReason = guide.limitationReason,
            officialMethodTitle = guide.officialMethodTitle,
            officialSteps = guide.officialSteps,
            officialPortalUrl = guide.officialPortalUrl
        )
    }
}
