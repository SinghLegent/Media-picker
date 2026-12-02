package com.example.data.source

import com.example.domain.model.MediaAnalysisError
import com.example.domain.model.MediaMetadataResult
import com.example.domain.model.PlatformType
import com.example.domain.model.UserSettings
import com.example.domain.platform.PlatformDetector

sealed interface AdapterResult {
    data class Success(val metadata: MediaMetadataResult) : AdapterResult
    data class Failure(val error: MediaAnalysisError) : AdapterResult
}

interface MediaSourceAdapter {
    fun canHandle(platform: PlatformType): Boolean
    suspend fun inspect(
        rawUrl: String,
        normalizedUrl: String,
        platform: PlatformType,
        settings: UserSettings
    ): AdapterResult
}

class MediaInspector(
    private val adapters: List<MediaSourceAdapter>
) {
    suspend fun inspectUrl(rawInput: String, settings: UserSettings): AdapterResult {
        val normalized = PlatformDetector.normalizeAndValidateUrl(rawInput)
            ?: return AdapterResult.Failure(MediaAnalysisError.InvalidUrl())

        val platform = PlatformDetector.detectPlatform(normalized)
        if (platform == PlatformType.UNSUPPORTED) {
            return AdapterResult.Failure(MediaAnalysisError.UnsupportedPlatform())
        }

        val adapter = adapters.firstOrNull { it.canHandle(platform) }
            ?: return AdapterResult.Failure(MediaAnalysisError.UnsupportedPlatform())

        return adapter.inspect(rawInput.trim(), normalized, platform, settings)
    }
}
