package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AudioBitrate
import com.example.domain.model.AudioFormatOption
import com.example.domain.model.BatchItemState
import com.example.domain.model.PlatformType
import com.example.domain.model.TaskStatus
import com.example.domain.platform.PlatformDetector
import com.example.domain.platform.PlatformGuide
import com.example.ui.DashboardStats
import com.example.ui.InspectionUiState
import com.example.ui.components.GlassCard
import com.example.ui.components.PlatformChip
import com.example.ui.components.PlatformGuideDialog
import com.example.ui.theme.LocalVaultColors
import com.example.ui.util.Formatters

private enum class UrlInputMode(val label: String) {
    SINGLE("Single URL"),
    MULTIPLE("Multiple URLs")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    urlInput: String,
    detectedPlatform: PlatformType?,
    inspectionState: InspectionUiState,
    dashboardStats: DashboardStats,
    batchInputText: String,
    batchItems: List<BatchItemState>,
    localExtractorBusy: Boolean,
    localExtractorProgress: Float,
    localExtractorStatus: String?,
    defaultAudioFormat: AudioFormatOption,
    defaultAudioBitrate: AudioBitrate,
    showMenuButton: Boolean,
    onOpenDrawer: () -> Unit,
    onUrlChanged: (String) -> Unit,
    onClearUrl: () -> Unit,
    onFetchInfo: () -> Unit,
    onBatchInputChanged: (String) -> Unit,
    onProcessBatch: () -> Unit,
    onExtractLocalAudio: (android.net.Uri, AudioFormatOption, AudioBitrate) -> Unit,
    onExportCleanOriginal: (android.net.Uri) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val vaultColors = LocalVaultColors.current
    var inputMode by remember { mutableStateOf(UrlInputMode.SINGLE) }
    var activePlatformGuide by remember { mutableStateOf<PlatformGuide?>(null) }

    var extractorFormat by remember(defaultAudioFormat) {
        mutableStateOf(
            if (defaultAudioFormat == AudioFormatOption.MP3) AudioFormatOption.M4A else defaultAudioFormat
        )
    }
    var extractorBitrate by remember(defaultAudioBitrate) { mutableStateOf(defaultAudioBitrate) }

    val audioExtractPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onExtractLocalAudio(uri, extractorFormat, extractorBitrate)
    }

    val cleanExportPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onExportCleanOriginal(uri)
    }

    activePlatformGuide?.let { guide ->
        PlatformGuideDialog(guide = guide, onDismiss = { activePlatformGuide = null })
    }

    val detectedBatchCount = remember(batchInputText) {
        batchInputText.lines().count { line ->
            val trimmed = line.trim()
            trimmed.isNotBlank() && PlatformDetector.normalizeAndValidateUrl(trimmed) != null
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Dashboard Header ("Welcome to Media Vault")
        item {
            Column(modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()) {
                if (showMenuButton) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(
                                onClick = onOpenDrawer,
                                modifier = Modifier.testTag("open_nav_drawer_button")
                            ) {
                                Icon(Icons.Default.Menu, contentDescription = "Open navigation")
                            }
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(vaultColors.purpleAccent),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.CloudDownload,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = vaultColors.purpleGlow,
                            border = BorderStroke(1.dp, vaultColors.purpleAccent.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "Local Vault",
                                style = MaterialTheme.typography.labelSmall,
                                color = vaultColors.purpleAccent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Text(
                    text = "Welcome to Media Vault",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Download and manage your favorite media with ease",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Main Glowing Purple Card ("Download a Video" + Single URL / Multiple URLs toggle)
        item {
            val shape = RoundedCornerShape(22.dp)
            Surface(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .clip(shape)
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                vaultColors.purpleAccent.copy(alpha = 0.65f),
                                vaultColors.glassBorder,
                                vaultColors.goldAccent.copy(alpha = 0.35f)
                            )
                        ),
                        shape = shape
                    ),
                shape = shape,
                color = vaultColors.glassBackground,
                tonalElevation = 6.dp
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Download Media",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Paste video, audio, or image URLs from YouTube, Vimeo, Reddit, or direct links",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Segmented Toggle: Single URL | Multiple URLs (matching Screenshot 1)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, vaultColors.glassBorder)
                    ) {
                        Row(modifier = Modifier.padding(4.dp)) {
                            UrlInputMode.entries.forEach { mode ->
                                val selected = inputMode == mode
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(
                                            if (selected) vaultColors.purpleAccent.copy(alpha = 0.25f) else Color.Transparent
                                        )
                                        .then(
                                            if (selected) {
                                                Modifier.border(
                                                    1.dp,
                                                    vaultColors.purpleAccent.copy(alpha = 0.65f),
                                                    RoundedCornerShape(9.dp)
                                                )
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .clickable { inputMode = mode }
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                        .testTag("mode_tab_${mode.name}")
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    if (inputMode == UrlInputMode.SINGLE) {
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = onUrlChanged,
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.url_input_hint),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            },
                            trailingIcon = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            val clipText = clipboard.getText()?.text.orEmpty()
                                            if (clipText.isNotBlank()) onUrlChanged(clipText.trim())
                                        },
                                        modifier = Modifier.testTag("paste_url_button")
                                    ) {
                                        Icon(
                                            Icons.Default.ContentPaste,
                                            contentDescription = "Paste link",
                                            tint = vaultColors.purpleAccent
                                        )
                                    }
                                    if (urlInput.isNotEmpty()) {
                                        IconButton(
                                            onClick = onClearUrl,
                                            modifier = Modifier.testTag("clear_url_button")
                                        ) {
                                            Icon(Icons.Default.Clear, contentDescription = "Clear link")
                                        }
                                    }
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                keyboard?.hide()
                                onFetchInfo()
                            }),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = vaultColors.purpleAccent,
                                unfocusedBorderColor = vaultColors.glassBorder,
                                focusedContainerColor = Color.Black.copy(alpha = 0.45f),
                                unfocusedContainerColor = Color.Black.copy(alpha = 0.40f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("url_input_field")
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                if (detectedPlatform != null) {
                                    PlatformChip(platform = detectedPlatform)
                                } else {
                                    Text(
                                        text = if (urlInput.isBlank()) "No URL entered" else "Check URL format",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    keyboard?.hide()
                                    onFetchInfo()
                                },
                                enabled = inspectionState !is InspectionUiState.Loading,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = vaultColors.purpleAccent,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("fetch_info_button")
                            ) {
                                if (inspectionState is InspectionUiState.Loading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Analyzing…")
                                } else {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Analyze URL")
                                }
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = batchInputText,
                            onValueChange = onBatchInputChanged,
                            placeholder = {
                                Text(
                                    text = "Paste multiple video or image URLs here, one per line...",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            },
                            minLines = 4,
                            maxLines = 7,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = vaultColors.purpleAccent,
                                unfocusedBorderColor = vaultColors.glassBorder,
                                focusedContainerColor = Color.Black.copy(alpha = 0.45f),
                                unfocusedContainerColor = Color.Black.copy(alpha = 0.40f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("batch_urls_input")
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (detectedBatchCount == 0) "No URLs found" else "$detectedBatchCount URL(s) ready",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (detectedBatchCount > 0) vaultColors.purpleAccent else MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Button(
                                onClick = {
                                    keyboard?.hide()
                                    onProcessBatch()
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = vaultColors.purpleAccent,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("process_batch_button")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Analyze URLs")
                            }
                        }
                    }
                }
            }
        }

        // 3 Live Dashboard Stat Cards (Total Downloads | Storage Used | Avg. Quality)
        item {
            Row(
                modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DashboardStatCard(
                    label = "Total Downloads",
                    value = dashboardStats.totalDownloads.toString(),
                    modifier = Modifier.weight(1f)
                )
                DashboardStatCard(
                    label = "Storage Used",
                    value = if (dashboardStats.totalStorageBytes == 0L) "0 GB" else Formatters.formatBytes(dashboardStats.totalStorageBytes),
                    modifier = Modifier.weight(1f)
                )
                DashboardStatCard(
                    label = "Avg. Quality",
                    value = dashboardStats.avgQuality,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Inspection Error Card (when invalid/private/expired/network error)
        if (inspectionState is InspectionUiState.Error) {
            item {
                GlassCard(modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = "Error",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = inspectionState.error.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = inspectionState.error.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Batch Queue Progress Cards (when Multiple URLs processed)
        if (batchItems.isNotEmpty()) {
            item {
                GlassCard(modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()) {
                    Text("Batch Queue Progress", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        batchItems.forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, vaultColors.glassBorder)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = item.title ?: item.rawUrl,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = item.platform.shortCode,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = vaultColors.purpleAccent
                                        )
                                    }
                                    if (item.status == TaskStatus.DOWNLOADING || item.status == TaskStatus.FETCHING_INFO) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        LinearProgressIndicator(
                                            progress = { item.progress.coerceIn(0.05f, 1f) },
                                            modifier = Modifier.fillMaxWidth(),
                                            color = vaultColors.purpleAccent
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = item.error?.message ?: item.detail,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (item.status == TaskStatus.FAILED) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Local Audio Extractor & Clean Export Card
        item {
            GlassCard(modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(vaultColors.purpleGlow),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = vaultColors.purpleAccent
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.audio_extractor_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Extract M4A (128–320 kbps) or WAV audio from your own videos on-device, or export a clean copy.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        AudioFormatOption.M4A,
                        AudioFormatOption.WAV,
                        AudioFormatOption.ORIGINAL_AUDIO
                    ).forEach { fmt ->
                        FilterChip(
                            selected = extractorFormat == fmt,
                            onClick = { extractorFormat = fmt },
                            label = { Text(fmt.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = vaultColors.purpleGlow,
                                selectedLabelColor = vaultColors.purpleAccent
                            )
                        )
                    }
                }

                AnimatedVisibility(visible = extractorFormat == AudioFormatOption.M4A) {
                    Column {
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AudioBitrate.entries.forEach { br ->
                                FilterChip(
                                    selected = extractorBitrate == br,
                                    onClick = { extractorBitrate = br },
                                    label = { Text(br.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = vaultColors.goldGlow,
                                        selectedLabelColor = vaultColors.goldAccent
                                    )
                                )
                            }
                        }
                    }
                }

                if (localExtractorBusy) {
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { localExtractorProgress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
                        color = vaultColors.purpleAccent
                    )
                }

                localExtractorStatus?.let { msg ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = vaultColors.goldAccent
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            audioExtractPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        enabled = !localExtractorBusy,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = vaultColors.purpleAccent,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pick_video_extract_audio_button")
                    ) {
                        Icon(Icons.Default.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Extract Audio", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    OutlinedButton(
                        onClick = {
                            cleanExportPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        enabled = !localExtractorBusy,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, vaultColors.glassBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_clean_original_button")
                    ) {
                        Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Clean Export", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Supported Platforms Pills
        item {
            GlassCard(modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.supported_platforms_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Tap any for export guide",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlatformDetector.supportedShowcasePlatforms.forEach { platform ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, vaultColors.glassBorder),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { activePlatformGuide = PlatformDetector.getPlatformGuide(platform) }
                        ) {
                            Text(
                                text = platform.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardStatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val vaultColors = LocalVaultColors.current
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, vaultColors.glassBorder, RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        color = vaultColors.glassBackground,
        tonalElevation = 3.dp
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 16.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
