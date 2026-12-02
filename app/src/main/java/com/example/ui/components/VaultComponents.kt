package com.example.ui.components

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.rememberModalBottomSheetState
import com.example.domain.model.DownloadCapability
import com.example.domain.model.MediaMetadataResult
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.domain.model.MediaCategory
import com.example.domain.model.PlatformType
import com.example.domain.platform.PlatformGuide
import com.example.ui.PreviewTarget
import com.example.ui.theme.LocalVaultColors
import com.example.ui.util.Formatters
import kotlinx.coroutines.delay
import java.io.File

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    highlightGold: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val vaultColors = LocalVaultColors.current
    val shape = RoundedCornerShape(22.dp)
    val borderBrush = if (highlightGold) {
        Brush.linearGradient(
            listOf(
                vaultColors.goldAccent.copy(alpha = 0.7f),
                vaultColors.purpleAccent.copy(alpha = 0.45f)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                vaultColors.glassBorder,
                vaultColors.purpleAccent.copy(alpha = 0.18f)
            )
        )
    }

    val clickableMod = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }

    Surface(
        modifier = modifier
            .clip(shape)
            .border(1.dp, borderBrush, shape)
            .then(clickableMod),
        shape = shape,
        color = vaultColors.glassBackground,
        tonalElevation = 4.dp
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            content = content
        )
    }
}

@Composable
fun PlatformChip(
    platform: PlatformType,
    modifier: Modifier = Modifier
) {
    val vaultColors = LocalVaultColors.current
    val accent = if (platform.allowsDirectUnauthenticatedDownload) {
        vaultColors.goldAccent
    } else {
        vaultColors.purpleAccent
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Text(
                text = platform.displayName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun CategoryIconBadge(category: MediaCategory, modifier: Modifier = Modifier) {
    val vaultColors = LocalVaultColors.current
    val icon = when (category) {
        MediaCategory.VIDEO -> Icons.Default.VideoFile
        MediaCategory.AUDIO -> Icons.Default.AudioFile
        MediaCategory.IMAGE -> Icons.Default.Image
    }
    val tint = when (category) {
        MediaCategory.VIDEO -> vaultColors.goldAccent
        MediaCategory.AUDIO -> vaultColors.purpleAccent
        MediaCategory.IMAGE -> vaultColors.info
    }
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(tint.copy(alpha = 0.15f))
            .border(1.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = category.label, tint = tint)
    }
}

@Composable
fun WatermarkPolicyBadge(text: String, modifier: Modifier = Modifier) {
    val vaultColors = LocalVaultColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(vaultColors.goldGlow)
            .border(1.dp, vaultColors.goldAccent.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Default.VerifiedUser,
            contentDescription = "Watermark integrity",
            tint = vaultColors.goldAccent,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun MediaPreviewDialog(
    target: PreviewTarget,
    onDismiss: () -> Unit
) {
    val vaultColors = LocalVaultColors.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, vaultColors.glassBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = target.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = target.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_preview_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close preview")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                when (target.category) {
                    MediaCategory.IMAGE -> {
                        val model: Any = if (target.mediaUriOrUrl.startsWith("/")) {
                            File(target.mediaUriOrUrl)
                        } else {
                            target.mediaUriOrUrl
                        }
                        AsyncImage(
                            model = model,
                            contentDescription = target.title,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(4f / 3f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.Black),
                            contentScale = ContentScale.Fit
                        )
                    }
                    MediaCategory.VIDEO -> {
                        val uri = remember(target.mediaUriOrUrl) {
                            if (target.mediaUriOrUrl.startsWith("/")) {
                                Uri.fromFile(File(target.mediaUriOrUrl))
                            } else {
                                Uri.parse(target.mediaUriOrUrl)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.Black),
                            contentAlignment = Alignment.Center
                        ) {
                            AndroidView(
                                factory = { ctx ->
                                    VideoView(ctx).apply {
                                        val controller = MediaController(ctx)
                                        controller.setAnchorView(this)
                                        setMediaController(controller)
                                        setVideoURI(uri)
                                        setOnPreparedListener { mp ->
                                            mp.isLooping = false
                                            start()
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    MediaCategory.AUDIO -> {
                        AudioPreviewPlayer(source = target.mediaUriOrUrl)
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioPreviewPlayer(source: String) {
    val context = LocalContext.current
    val vaultColors = LocalVaultColors.current
    var isPlaying by remember { mutableStateOf(false) }
    var isReady by remember { mutableStateOf(false) }
    var durationMs by remember { mutableIntStateOf(0) }
    var positionMs by remember { mutableIntStateOf(0) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val mediaPlayer = remember(source) { MediaPlayer() }

    DisposableEffect(source) {
        try {
            mediaPlayer.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            if (source.startsWith("/")) {
                mediaPlayer.setDataSource(source)
            } else {
                mediaPlayer.setDataSource(context, Uri.parse(source))
            }
            mediaPlayer.setOnPreparedListener { mp ->
                durationMs = mp.duration.coerceAtLeast(0)
                isReady = true
            }
            mediaPlayer.setOnCompletionListener {
                isPlaying = false
                positionMs = 0
            }
            mediaPlayer.setOnErrorListener { _, _, _ ->
                errorText = "Unable to stream or decode this audio file."
                true
            }
            mediaPlayer.prepareAsync()
        } catch (e: Exception) {
            errorText = e.localizedMessage ?: "Audio preview error"
        }

        onDispose {
            runCatching {
                if (mediaPlayer.isPlaying) mediaPlayer.stop()
                mediaPlayer.release()
            }
        }
    }

    LaunchedEffect(isPlaying, isReady) {
        while (isPlaying && isReady) {
            positionMs = runCatching { mediaPlayer.currentPosition }.getOrDefault(positionMs)
            delay(250)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(vaultColors.purpleGlow)
            .border(1.dp, vaultColors.purpleAccent.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(vaultColors.goldAccent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.GraphicEq,
                contentDescription = "Audio waveform",
                tint = vaultColors.goldAccent,
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))

        if (errorText != null) {
            Text(
                text = errorText!!,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        } else {
            Slider(
                value = if (durationMs > 0) positionMs.toFloat() / durationMs.toFloat() else 0f,
                onValueChange = { ratio ->
                    if (isReady && durationMs > 0) {
                        val target = (ratio * durationMs).toInt()
                        mediaPlayer.seekTo(target)
                        positionMs = target
                    }
                },
                colors = SliderDefaults.colors(
                    thumbColor = vaultColors.goldAccent,
                    activeTrackColor = vaultColors.goldAccent
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = Formatters.formatDuration(positionMs.toLong()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = Formatters.formatDuration(durationMs.toLong()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = {
                    if (!isReady) return@Button
                    if (isPlaying) {
                        mediaPlayer.pause()
                        isPlaying = false
                    } else {
                        mediaPlayer.start()
                        isPlaying = true
                    }
                },
                enabled = isReady,
                colors = ButtonDefaults.buttonColors(
                    containerColor = vaultColors.goldAccent,
                    contentColor = Color.Black
                ),
                modifier = Modifier.testTag("audio_preview_play_button")
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play"
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = if (!isReady) "Preparing…" else if (isPlaying) "Pause Audio" else "Play Audio")
            }
        }
    }
}

@Composable
fun PlatformGuideDialog(
    guide: PlatformGuide,
    onDismiss: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val vaultColors = LocalVaultColors.current

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, vaultColors.glassBorder)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = vaultColors.goldAccent
                        )
                        Text(
                            text = guide.title,
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close guide")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = guide.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = guide.officialMethodTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = vaultColors.goldAccent,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))
                guide.officialSteps.forEachIndexed { idx, step ->
                    Text(
                        text = "${idx + 1}. $step",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    if (guide.officialPortalUrl.isNotBlank()) {
                        OutlinedButton(
                            onClick = { runCatching { uriHandler.openUri(guide.officialPortalUrl) } }
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Official Portal")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Button(onClick = onDismiss) {
                        Text("Got It")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QualityPickerBottomSheet(
    metadata: MediaMetadataResult,
    selectedFormatId: String?,
    onSelectFormat: (String) -> Unit,
    onDownloadClick: (customTitle: String?) -> Unit,
    onOpenPreview: (title: String, category: MediaCategory, url: String, subtitle: String) -> Unit,
    onDismiss: () -> Unit
) {
    val vaultColors = LocalVaultColors.current
    val uriHandler = LocalUriHandler.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var editingTitle by remember(metadata.normalizedUrl) { mutableStateOf(false) }
    var titleDraft by remember(metadata.normalizedUrl) { mutableStateOf(metadata.title) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = if (metadata.capability is DownloadCapability.DirectDownloadAvailable) {
                    "Download"
                } else {
                    "Source Details"
                },
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Spacer(modifier = Modifier.height(16.dp))

            // Frosted Media Summary Card (Thumbnail + Duration Badge + Editable Title + Rename Pencil)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, vaultColors.glassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(96.dp)
                            .height(64.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black)
                            .clickable(enabled = metadata.previewStreamUrl != null) {
                                metadata.previewStreamUrl?.let { url ->
                                    onOpenPreview(
                                        titleDraft,
                                        metadata.mediaCategory,
                                        url,
                                        metadata.platform.displayName
                                    )
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (metadata.thumbnailUrl != null) {
                            AsyncImage(
                                model = metadata.thumbnailUrl,
                                contentDescription = titleDraft,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            CategoryIconBadge(category = metadata.mediaCategory)
                        }

                        if (metadata.previewStreamUrl != null) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.6f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.PlayCircle,
                                    contentDescription = "Preview",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        metadata.durationMs?.let { dur ->
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color.Black.copy(alpha = 0.78f),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(4.dp)
                            ) {
                                Text(
                                    text = Formatters.formatDuration(dur),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        if (editingTitle) {
                            OutlinedTextField(
                                value = titleDraft,
                                onValueChange = { titleDraft = it },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            Text(
                                text = titleDraft,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        val sizeOrPlatform = buildString {
                            append(metadata.platform.displayName)
                            metadata.fileSizeBytes?.let { append(" • ${Formatters.formatBytes(it)}") }
                        }
                        Text(
                            text = sizeOrPlatform,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = { editingTitle = !editingTitle },
                        modifier = Modifier.testTag("rename_sheet_title_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Rename file",
                            tint = vaultColors.purpleAccent
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            when (val cap = metadata.capability) {
                is DownloadCapability.DirectDownloadAvailable -> {
                    val videoOrImageFormats = metadata.availableFormats.filter { !it.requiresAudioExtraction }
                    val audioFormats = metadata.availableFormats.filter { it.requiresAudioExtraction }

                    if (videoOrImageFormats.isNotEmpty()) {
                        Text(
                            text = if (metadata.mediaCategory == MediaCategory.IMAGE) "Image Quality" else "Video / Source Quality",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            videoOrImageFormats.forEach { fmt ->
                                QualityTile(
                                    title = fmt.resolutionLabel ?: fmt.containerExt.uppercase(),
                                    subtitle = fmt.fileSizeBytes?.let { Formatters.formatBytes(it) } ?: fmt.containerExt.uppercase(),
                                    selected = fmt.id == selectedFormatId,
                                    onClick = { onSelectFormat(fmt.id) }
                                )
                            }
                        }
                    }

                    if (audioFormats.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Extract Audio Only",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            audioFormats.forEach { fmt ->
                                QualityTile(
                                    title = fmt.targetAudioFormat?.extension?.uppercase() ?: "AUDIO",
                                    subtitle = fmt.bitrateKbps?.let { "${it}kbps" } ?: "PCM / Lossless",
                                    selected = fmt.id == selectedFormatId,
                                    onClick = { onSelectFormat(fmt.id) }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    WatermarkPolicyBadge(text = metadata.watermarkNotice)
                    Spacer(modifier = Modifier.height(18.dp))

                    Button(
                        onClick = { onDownloadClick(titleDraft) },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = vaultColors.purpleAccent,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("download_selected_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Download",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
                is DownloadCapability.OfficialExportRequired -> {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = vaultColors.purpleGlow,
                        border = BorderStroke(1.dp, vaultColors.purpleAccent.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.Info,
                                    contentDescription = null,
                                    tint = vaultColors.purpleAccent
                                )
                                Text(
                                    text = cap.officialMethodTitle,
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = cap.limitationReason,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            cap.officialSteps.forEachIndexed { idx, step ->
                                Text(
                                    text = "${idx + 1}. $step",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (cap.officialPortalUrl.isNotBlank()) {
                            Button(
                                onClick = { runCatching { uriHandler.openUri(cap.officialPortalUrl) } },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = vaultColors.purpleAccent,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("open_official_export_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Official Export")
                            }
                        }
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.height(50.dp)
                        ) {
                            Text("Close")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QualityTile(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val vaultColors = LocalVaultColors.current
    val borderColor = if (selected) vaultColors.purpleAccent else vaultColors.glassBorder
    val bgColor = if (selected) vaultColors.purpleGlow else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)

    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(if (selected) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) vaultColors.purpleAccent else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}
