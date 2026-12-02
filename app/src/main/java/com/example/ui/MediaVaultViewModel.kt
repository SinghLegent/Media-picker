package com.example.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.DownloadedFileEntity
import com.example.data.local.HistoryEntryEntity
import com.example.data.local.SettingsDataStore
import com.example.data.local.VaultDatabase
import com.example.data.media.LocalAudioExtractor
import com.example.data.media.MediaDownloadManager
import com.example.data.source.AdapterResult
import com.example.data.source.DirectMediaAdapter
import com.example.data.source.MediaInspector
import com.example.data.source.PlatformMetadataAdapter
import com.example.domain.model.ActiveDownloadTask
import com.example.domain.model.AudioBitrate
import com.example.domain.model.AudioFormatOption
import com.example.domain.model.BatchItemState
import com.example.domain.model.DownloadCapability
import com.example.domain.model.DownloadFormatOption
import com.example.domain.model.MediaAnalysisError
import com.example.domain.model.MediaCategory
import com.example.domain.model.MediaMetadataResult
import com.example.domain.model.PlatformType
import com.example.domain.model.SaveLocationMode
import com.example.domain.model.TaskStatus
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserSettings
import com.example.domain.model.VideoQualityPreference
import com.example.domain.platform.PlatformDetector
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

sealed interface InspectionUiState {
    data object Idle : InspectionUiState
    data object Loading : InspectionUiState
    data class Success(val metadata: MediaMetadataResult) : InspectionUiState
    data class Error(val error: MediaAnalysisError) : InspectionUiState
}

data class PreviewTarget(
    val title: String,
    val category: MediaCategory,
    val mediaUriOrUrl: String,
    val subtitle: String
)

data class DashboardStats(
    val totalDownloads: Int = 0,
    val totalStorageBytes: Long = 0L,
    val avgQuality: String = "—"
)

class MediaVaultViewModel(application: Application) : AndroidViewModel(application) {

    private val database = VaultDatabase.getInstance(application)
    private val dao = database.vaultDao()
    private val settingsStore = SettingsDataStore(application)

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val audioExtractor = LocalAudioExtractor(application)
    private val directAdapter = DirectMediaAdapter(httpClient)
    private val platformAdapter = PlatformMetadataAdapter(httpClient, directAdapter)
    private val inspector = MediaInspector(listOf(directAdapter, platformAdapter))
    private val downloadManager = MediaDownloadManager(application, httpClient, audioExtractor)

    val settings: StateFlow<UserSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings())

    private val _urlInput = MutableStateFlow("")
    val urlInput: StateFlow<String> = _urlInput.asStateFlow()

    private val _detectedPlatform = MutableStateFlow<PlatformType?>(null)
    val detectedPlatform: StateFlow<PlatformType?> = _detectedPlatform.asStateFlow()

    private val _inspectionState = MutableStateFlow<InspectionUiState>(InspectionUiState.Idle)
    val inspectionState: StateFlow<InspectionUiState> = _inspectionState.asStateFlow()

    private val _selectedFormatId = MutableStateFlow<String?>(null)
    val selectedFormatId: StateFlow<String?> = _selectedFormatId.asStateFlow()

    private val _activeTasks = MutableStateFlow<List<ActiveDownloadTask>>(emptyList())
    val activeTasks: StateFlow<List<ActiveDownloadTask>> = _activeTasks.asStateFlow()

    private val activeJobs = mutableMapOf<String, Job>()

    // Batch Queue state
    private val _batchInputText = MutableStateFlow("")
    val batchInputText: StateFlow<String> = _batchInputText.asStateFlow()

    private val _batchItems = MutableStateFlow<List<BatchItemState>>(emptyList())
    val batchItems: StateFlow<List<BatchItemState>> = _batchItems.asStateFlow()

    // Local Audio Extractor state
    private val _localExtractorBusy = MutableStateFlow(false)
    val localExtractorBusy: StateFlow<Boolean> = _localExtractorBusy.asStateFlow()

    private val _localExtractorProgress = MutableStateFlow(0f)
    val localExtractorProgress: StateFlow<Float> = _localExtractorProgress.asStateFlow()

    private val _localExtractorStatus = MutableStateFlow<String?>(null)
    val localExtractorStatus: StateFlow<String?> = _localExtractorStatus.asStateFlow()

    // File Manager search & filters
    private val _fileSearchQuery = MutableStateFlow("")
    val fileSearchQuery: StateFlow<String> = _fileSearchQuery.asStateFlow()

    private val _fileCategoryFilter = MutableStateFlow<MediaCategory?>(null)
    val fileCategoryFilter: StateFlow<MediaCategory?> = _fileCategoryFilter.asStateFlow()

    val dashboardStats: StateFlow<DashboardStats> = dao.observeAllFiles()
        .combine(MutableStateFlow(Unit)) { files, _ ->
            val totalBytes = files.sumOf { it.fileSizeBytes }
            val qualityHeights = files.mapNotNull { file ->
                Regex("""(\d{3,4})p""").find(file.resolutionOrBitrate)?.groupValues?.getOrNull(1)?.toIntOrNull()
            }
            val avgQ = if (qualityHeights.isNotEmpty()) {
                val avg = qualityHeights.average().toInt()
                when {
                    avg >= 1800 -> "2160p"
                    avg >= 1200 -> "1440p"
                    avg >= 900 -> "1080p"
                    avg >= 600 -> "720p"
                    else -> "${avg}p"
                }
            } else if (files.isNotEmpty()) {
                files.first().resolutionOrBitrate.take(10)
            } else {
                "—"
            }
            DashboardStats(
                totalDownloads = files.size,
                totalStorageBytes = totalBytes,
                avgQuality = avgQ
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardStats())

    val filteredFiles: StateFlow<List<DownloadedFileEntity>> = combine(
        dao.observeAllFiles(),
        _fileSearchQuery,
        _fileCategoryFilter
    ) { files, query, category ->
        files.filter { file ->
            val matchesCategory = category == null || file.category == category.name
            val matchesQuery = query.isBlank() ||
                file.title.contains(query, ignoreCase = true) ||
                file.fileName.contains(query, ignoreCase = true) ||
                file.platformName.contains(query, ignoreCase = true)
            matchesCategory && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val historyEntries: StateFlow<List<HistoryEntryEntity>> = dao.observeHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Media Preview modal state
    private val _previewTarget = MutableStateFlow<PreviewTarget?>(null)
    val previewTarget: StateFlow<PreviewTarget?> = _previewTarget.asStateFlow()

    // Snackbar feedback
    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    fun onUrlInputChanged(value: String) {
        _urlInput.value = value
        _detectedPlatform.value = if (value.isBlank()) {
            null
        } else {
            val normalized = PlatformDetector.normalizeAndValidateUrl(value)
            if (normalized != null) PlatformDetector.detectPlatform(normalized) else null
        }
        if (value.isBlank() && _inspectionState.value !is InspectionUiState.Loading) {
            _inspectionState.value = InspectionUiState.Idle
            _selectedFormatId.value = null
        }
    }

    fun clearUrlInput() {
        _urlInput.value = ""
        _detectedPlatform.value = null
        _inspectionState.value = InspectionUiState.Idle
        _selectedFormatId.value = null
    }

    fun fetchMediaInfo(overrideUrl: String? = null) {
        val raw = (overrideUrl ?: _urlInput.value).trim()
        if (overrideUrl != null) {
            onUrlInputChanged(overrideUrl)
        }
        if (raw.isBlank()) {
            _inspectionState.value = InspectionUiState.Error(MediaAnalysisError.InvalidUrl())
            return
        }

        viewModelScope.launch {
            _inspectionState.value = InspectionUiState.Loading
            _selectedFormatId.value = null
            when (val result = inspector.inspectUrl(raw, settings.value)) {
                is AdapterResult.Failure -> {
                    _inspectionState.value = InspectionUiState.Error(result.error)
                    dao.insertHistory(
                        HistoryEntryEntity(
                            url = raw,
                            title = result.error.title,
                            platformName = (_detectedPlatform.value ?: PlatformType.UNSUPPORTED).displayName,
                            category = MediaCategory.VIDEO.name,
                            formatLabel = "Inspection Failed",
                            resolutionOrBitrate = "—",
                            status = "Error",
                            errorMessage = result.error.message
                        )
                    )
                }
                is AdapterResult.Success -> {
                    val meta = result.metadata
                    _inspectionState.value = InspectionUiState.Success(meta)
                    _selectedFormatId.value = pickPreferredFormat(meta, settings.value)?.id
                    if (meta.capability is DownloadCapability.OfficialExportRequired) {
                        dao.insertHistory(
                            HistoryEntryEntity(
                                url = meta.normalizedUrl,
                                title = meta.title,
                                platformName = meta.platform.displayName,
                                category = meta.mediaCategory.name,
                                formatLabel = "Official Export Guide",
                                resolutionOrBitrate = meta.resolutionLabel ?: "Platform Protected",
                                thumbnailUrl = meta.thumbnailUrl,
                                status = "Official Export"
                            )
                        )
                    }
                }
            }
        }
    }

    fun selectFormat(formatId: String) {
        _selectedFormatId.value = formatId
    }

    fun dismissInspection() {
        _inspectionState.value = InspectionUiState.Idle
    }

    fun startSelectedDownload(customTitle: String? = null) {
        val state = _inspectionState.value as? InspectionUiState.Success ?: return
        val baseMeta = state.metadata
        val meta = if (!customTitle.isNullOrBlank()) baseMeta.copy(title = customTitle.trim()) else baseMeta
        if (meta.capability !is DownloadCapability.DirectDownloadAvailable) {
            _statusBanner.value = "Use the official platform export guide shown on the card."
            return
        }
        val format = meta.availableFormats.firstOrNull { it.id == _selectedFormatId.value }
            ?: meta.availableFormats.firstOrNull()
            ?: run {
                _statusBanner.value = "No downloadable format is available for this source."
                return
            }

        enqueueDownload(meta, format)
        _inspectionState.value = InspectionUiState.Idle
    }

    private fun enqueueDownload(meta: MediaMetadataResult, format: DownloadFormatOption) {
        val taskId = UUID.randomUUID().toString()
        val initialTask = ActiveDownloadTask(
            id = taskId,
            url = meta.normalizedUrl,
            title = meta.title,
            platform = meta.platform,
            formatLabel = format.label,
            category = format.mediaCategory,
            progress = 0f,
            totalBytes = format.fileSizeBytes,
            status = if (format.requiresAudioExtraction) TaskStatus.EXTRACTING_AUDIO else TaskStatus.DOWNLOADING,
            statusDetail = "Starting…"
        )
        _activeTasks.update { listOf(initialTask) + it }
        _statusBanner.value = "Started: ${meta.title}"

        val job = viewModelScope.launch {
            try {
                val savedEntity = downloadManager.downloadAndProcess(
                    metadata = meta,
                    format = format,
                    saveLocationMode = settings.value.defaultSaveLocation
                ) { progress, read, total, detail ->
                    _activeTasks.update { list ->
                        list.map {
                            if (it.id == taskId) {
                                it.copy(
                                    progress = progress,
                                    downloadedBytes = read,
                                    totalBytes = total ?: it.totalBytes,
                                    statusDetail = detail
                                )
                            } else it
                        }
                    }
                }

                dao.insertFile(savedEntity)
                dao.insertHistory(
                    HistoryEntryEntity(
                        url = meta.normalizedUrl,
                        title = savedEntity.title,
                        platformName = savedEntity.platformName,
                        category = savedEntity.category,
                        formatLabel = format.containerExt.uppercase(),
                        resolutionOrBitrate = savedEntity.resolutionOrBitrate,
                        fileSizeBytes = savedEntity.fileSizeBytes,
                        thumbnailUrl = meta.thumbnailUrl,
                        status = "Completed"
                    )
                )

                _activeTasks.update { list ->
                    list.map {
                        if (it.id == taskId) {
                            it.copy(
                                progress = 1f,
                                downloadedBytes = savedEntity.fileSizeBytes,
                                totalBytes = savedEntity.fileSizeBytes,
                                status = TaskStatus.COMPLETED,
                                statusDetail = "Saved to Media Vault"
                            )
                        } else it
                    }
                }
                _statusBanner.value = "Saved ${savedEntity.fileName}"
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Download or processing failed."
                _activeTasks.update { list ->
                    list.map {
                        if (it.id == taskId) {
                            it.copy(
                                status = TaskStatus.FAILED,
                                statusDetail = "Failed",
                                errorMessage = msg
                            )
                        } else it
                    }
                }
                dao.insertHistory(
                    HistoryEntryEntity(
                        url = meta.normalizedUrl,
                        title = meta.title,
                        platformName = meta.platform.displayName,
                        category = format.mediaCategory.name,
                        formatLabel = format.containerExt.uppercase(),
                        resolutionOrBitrate = format.resolutionLabel ?: "—",
                        status = "Failed",
                        errorMessage = msg
                    )
                )
                _statusBanner.value = "Failed: $msg"
            } finally {
                activeJobs.remove(taskId)
            }
        }
        activeJobs[taskId] = job
    }

    fun cancelActiveTask(taskId: String) {
        activeJobs[taskId]?.cancel()
        activeJobs.remove(taskId)
        _activeTasks.update { list -> list.filterNot { it.id == taskId } }
    }

    fun clearFinishedTasks() {
        _activeTasks.update { list ->
            list.filter { it.status == TaskStatus.DOWNLOADING || it.status == TaskStatus.EXTRACTING_AUDIO || it.status == TaskStatus.QUEUED }
        }
    }

    // --- Batch Processing ---
    fun onBatchInputChanged(text: String) {
        _batchInputText.value = text
    }

    fun processBatchUrls() {
        val lines = _batchInputText.value
            .lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        if (lines.isEmpty()) {
            _statusBanner.value = "Add at least one URL to start batch processing."
            return
        }

        val initialItems = lines.map { raw ->
            val norm = PlatformDetector.normalizeAndValidateUrl(raw)
            val platform = if (norm != null) PlatformDetector.detectPlatform(norm) else PlatformType.UNSUPPORTED
            BatchItemState(
                id = UUID.randomUUID().toString(),
                rawUrl = raw,
                platform = platform,
                status = TaskStatus.QUEUED,
                detail = "Queued"
            )
        }
        _batchItems.value = initialItems

        viewModelScope.launch {
            val currentSettings = settings.value
            for (item in initialItems) {
                updateBatchItem(item.id) {
                    it.copy(status = TaskStatus.FETCHING_INFO, detail = "Inspecting source…")
                }
                when (val res = inspector.inspectUrl(item.rawUrl, currentSettings)) {
                    is AdapterResult.Failure -> {
                        updateBatchItem(item.id) {
                            it.copy(
                                status = TaskStatus.FAILED,
                                detail = res.error.title,
                                error = res.error
                            )
                        }
                    }
                    is AdapterResult.Success -> {
                        val meta = res.metadata
                        if (meta.capability is DownloadCapability.DirectDownloadAvailable && meta.availableFormats.isNotEmpty()) {
                            val chosen = pickPreferredFormat(meta, currentSettings) ?: meta.availableFormats.first()
                            updateBatchItem(item.id) {
                                it.copy(
                                    title = meta.title,
                                    status = TaskStatus.DOWNLOADING,
                                    detail = "Downloading ${chosen.label}…",
                                    result = meta
                                )
                            }
                            try {
                                val entity = downloadManager.downloadAndProcess(
                                    metadata = meta,
                                    format = chosen,
                                    saveLocationMode = currentSettings.defaultSaveLocation
                                ) { prog, _, _, detail ->
                                    updateBatchItem(item.id) {
                                        it.copy(progress = prog, detail = detail)
                                    }
                                }
                                dao.insertFile(entity)
                                dao.insertHistory(
                                    HistoryEntryEntity(
                                        url = meta.normalizedUrl,
                                        title = entity.title,
                                        platformName = entity.platformName,
                                        category = entity.category,
                                        formatLabel = chosen.containerExt.uppercase(),
                                        resolutionOrBitrate = entity.resolutionOrBitrate,
                                        fileSizeBytes = entity.fileSizeBytes,
                                        thumbnailUrl = meta.thumbnailUrl,
                                        status = "Completed"
                                    )
                                )
                                updateBatchItem(item.id) {
                                    it.copy(
                                        status = TaskStatus.COMPLETED,
                                        progress = 1f,
                                        detail = "Saved (${entity.formatExt.uppercase()})"
                                    )
                                }
                            } catch (e: Exception) {
                                updateBatchItem(item.id) {
                                    it.copy(
                                        status = TaskStatus.FAILED,
                                        detail = e.localizedMessage ?: "Download error"
                                    )
                                }
                            }
                        } else {
                            updateBatchItem(item.id) {
                                it.copy(
                                    title = meta.title,
                                    status = TaskStatus.REQUIRES_OFFICIAL_EXPORT,
                                    detail = "Official platform export required",
                                    result = meta
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun updateBatchItem(id: String, transform: (BatchItemState) -> BatchItemState) {
        _batchItems.update { list -> list.map { if (it.id == id) transform(it) else it } }
    }

    // --- Local Video Audio Extraction & Clean Export ---
    fun extractAudioFromLocalVideo(
        uri: Uri,
        format: AudioFormatOption,
        bitrate: AudioBitrate
    ) {
        if (_localExtractorBusy.value) return
        viewModelScope.launch {
            _localExtractorBusy.value = true
            _localExtractorProgress.value = 0f
            _localExtractorStatus.value = "Reading local video track…"
            try {
                val displayName = resolveUriDisplayName(uri) ?: "local_video"
                val baseName = displayName.substringBeforeLast('.')
                    .replace(Regex("""[^a-zA-Z0-9._-]"""), "_")
                    .ifBlank { "extracted_audio" }
                val outExt = format.extension
                val outFile = File(downloadManager.vaultDirectory(), "${baseName}_${System.currentTimeMillis() % 10000}.$outExt")

                val result = audioExtractor.extractAudio(
                    sourceFile = null,
                    sourceUri = uri,
                    outputFile = outFile,
                    format = format,
                    bitrateKbps = bitrate.kbps
                ) { prog ->
                    _localExtractorProgress.value = prog
                    _localExtractorStatus.value = "Extracting ${format.label} (${(prog * 100).toInt()}%)…"
                }

                val entity = DownloadedFileEntity(
                    title = "$baseName (Extracted Audio)",
                    fileName = outFile.name,
                    filePath = outFile.absolutePath,
                    platformName = "Local Device",
                    category = MediaCategory.AUDIO.name,
                    formatExt = outExt,
                    resolutionOrBitrate = result.bitrateKbps?.let { "$it kbps" } ?: "PCM Lossless",
                    fileSizeBytes = result.fileSizeBytes,
                    durationMs = result.durationMs,
                    sourceUrl = uri.toString(),
                    watermarkClean = true
                )
                val insertedId = dao.insertFile(entity)
                if (settings.value.defaultSaveLocation != SaveLocationMode.PRIVATE_VAULT_ONLY) {
                    val exportedUri = downloadManager.exportExistingFileToMediaStore(entity.copy(id = insertedId))
                    if (exportedUri != null) {
                        dao.updateFileMediaStoreUri(insertedId, exportedUri.toString())
                    }
                }
                dao.insertHistory(
                    HistoryEntryEntity(
                        url = "local://$displayName",
                        title = entity.title,
                        platformName = "Local Extractor",
                        category = MediaCategory.AUDIO.name,
                        formatLabel = outExt.uppercase(),
                        resolutionOrBitrate = entity.resolutionOrBitrate,
                        fileSizeBytes = result.fileSizeBytes,
                        status = "Completed"
                    )
                )
                _localExtractorStatus.value = "Extracted ${outFile.name}"
                _statusBanner.value = "Audio extracted: ${outFile.name}"
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Audio extraction failed."
                _localExtractorStatus.value = "Error: $msg"
                _statusBanner.value = msg
            } finally {
                _localExtractorBusy.value = false
            }
        }
    }

    fun exportCleanLocalOriginal(uri: Uri) {
        if (_localExtractorBusy.value) return
        viewModelScope.launch {
            _localExtractorBusy.value = true
            _localExtractorProgress.value = 0f
            _localExtractorStatus.value = "Exporting clean watermark-free copy…"
            try {
                val displayName = resolveUriDisplayName(uri) ?: "original_video.mp4"
                val safeName = displayName.replace(Regex("""[^a-zA-Z0-9._-]"""), "_")
                val outFile = File(downloadManager.vaultDirectory(), "clean_${System.currentTimeMillis() % 10000}_$safeName")
                val size = audioExtractor.copyCleanOriginalVideo(uri, outFile) { prog ->
                    _localExtractorProgress.value = prog
                }
                val ext = safeName.substringAfterLast('.', "mp4").lowercase()
                val entity = DownloadedFileEntity(
                    title = "$displayName (Clean Original)",
                    fileName = outFile.name,
                    filePath = outFile.absolutePath,
                    platformName = "Own Source",
                    category = MediaCategory.VIDEO.name,
                    formatExt = ext,
                    resolutionOrBitrate = "Clean Original",
                    fileSizeBytes = size,
                    sourceUrl = uri.toString(),
                    watermarkClean = true
                )
                dao.insertFile(entity)
                _localExtractorStatus.value = "Clean copy saved: ${outFile.name}"
                _statusBanner.value = "Clean original exported to Media Vault"
            } catch (e: Exception) {
                _localExtractorStatus.value = "Export failed: ${e.localizedMessage}"
            } finally {
                _localExtractorBusy.value = false
            }
        }
    }

    fun importLocalImageToVault(uri: Uri) {
        viewModelScope.launch {
            try {
                val displayName = resolveUriDisplayName(uri) ?: "vault_image_${System.currentTimeMillis() % 10000}.jpg"
                val safeName = displayName.replace(Regex("""[^a-zA-Z0-9._-]"""), "_")
                val outFile = File(downloadManager.vaultDirectory(), "img_${System.currentTimeMillis() % 10000}_$safeName")
                val size = audioExtractor.copyCleanOriginalVideo(uri, outFile) { }
                val ext = safeName.substringAfterLast('.', "jpg").lowercase()
                val entity = DownloadedFileEntity(
                    title = displayName,
                    fileName = outFile.name,
                    filePath = outFile.absolutePath,
                    platformName = "Local Device",
                    category = MediaCategory.IMAGE.name,
                    formatExt = ext,
                    resolutionOrBitrate = "Original",
                    fileSizeBytes = size,
                    sourceUrl = uri.toString(),
                    watermarkClean = true
                )
                dao.insertFile(entity)
                _statusBanner.value = "Added $displayName to Media Library"
            } catch (e: Exception) {
                _statusBanner.value = "Image import failed: ${e.localizedMessage}"
            }
        }
    }

    // --- File Manager Actions ---
    fun updateFileSearchQuery(query: String) {
        _fileSearchQuery.value = query
    }

    fun updateFileCategoryFilter(category: MediaCategory?) {
        _fileCategoryFilter.value = category
    }

    fun exportFileToDeviceGallery(file: DownloadedFileEntity) {
        viewModelScope.launch {
            val uri = downloadManager.exportExistingFileToMediaStore(file)
            if (uri != null) {
                dao.updateFileMediaStoreUri(file.id, uri.toString())
                _statusBanner.value = "Saved ${file.fileName} to device Movies/Music/Pictures"
            } else {
                _statusBanner.value = "File is stored in your private Media Vault folder."
            }
        }
    }

    fun deleteDownloadedFile(file: DownloadedFileEntity) {
        viewModelScope.launch {
            runCatching { File(file.filePath).delete() }
            dao.deleteFileById(file.id)
            _statusBanner.value = "Deleted ${file.fileName}"
        }
    }

    // --- History Actions ---
    fun deleteHistoryEntry(id: Long) {
        viewModelScope.launch { dao.deleteHistoryById(id) }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            dao.clearAllHistory()
            _statusBanner.value = "Download history cleared"
        }
    }

    fun clearAllVaultFiles() {
        viewModelScope.launch {
            downloadManager.vaultDirectory().listFiles()?.forEach { it.delete() }
            dao.deleteAllFiles()
            _statusBanner.value = "All local vault files removed"
        }
    }

    // --- Preview Modal ---
    fun openPreview(title: String, category: MediaCategory, mediaUriOrUrl: String, subtitle: String) {
        _previewTarget.value = PreviewTarget(title, category, mediaUriOrUrl, subtitle)
    }

    fun closePreview() {
        _previewTarget.value = null
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }

    // --- Settings Actions ---
    fun updateVideoQuality(pref: VideoQualityPreference) = viewModelScope.launch { settingsStore.updateVideoQuality(pref) }
    fun updateAudioFormat(fmt: AudioFormatOption) = viewModelScope.launch { settingsStore.updateAudioFormat(fmt) }
    fun updateAudioBitrate(br: AudioBitrate) = viewModelScope.launch { settingsStore.updateAudioBitrate(br) }
    fun updateSaveLocation(mode: SaveLocationMode) = viewModelScope.launch { settingsStore.updateSaveLocation(mode) }
    fun updateThemeMode(mode: ThemeMode) = viewModelScope.launch { settingsStore.updateThemeMode(mode) }
    fun updatePersonalAdapterUrl(url: String) = viewModelScope.launch {
        settingsStore.updatePersonalAdapterUrl(url)
        _statusBanner.value = if (url.isBlank()) "Personal adapter disabled" else "Personal adapter endpoint saved"
    }

    private fun pickPreferredFormat(
        meta: MediaMetadataResult,
        settings: UserSettings
    ): DownloadFormatOption? {
        if (meta.availableFormats.isEmpty()) return null
        val targetHeight = settings.defaultVideoQuality.heightPx
        if (targetHeight != null) {
            val matching = meta.availableFormats
                .filter { it.mediaCategory == MediaCategory.VIDEO && it.heightPx != null }
                .minByOrNull { kotlin.math.abs((it.heightPx ?: 0) - targetHeight) }
            if (matching != null) return matching
        }
        return meta.availableFormats.firstOrNull { !it.requiresAudioExtraction } ?: meta.availableFormats.first()
    }

    private fun resolveUriDisplayName(uri: Uri): String? {
        return getApplication<Application>().contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        }
    }
}
