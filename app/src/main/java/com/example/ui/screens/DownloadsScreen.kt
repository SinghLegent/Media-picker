package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.DownloadedFileEntity
import com.example.domain.model.ActiveDownloadTask
import com.example.domain.model.AudioBitrate
import com.example.domain.model.AudioFormatOption
import com.example.domain.model.MediaCategory
import com.example.domain.model.TaskStatus
import com.example.ui.components.GlassCard
import com.example.ui.theme.LocalVaultColors
import com.example.ui.util.Formatters
import java.io.File

private val EmeraldPill = Color(0xFF47B881)
private val VideoBadgeBlue = Color(0xFF3B82F6)
private val AudioBadgeAmber = Color(0xFFF59E0B)
private val ImageBadgeGreen = Color(0xFF22C55E)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DownloadsScreen(
    activeTasks: List<ActiveDownloadTask>,
    files: List<DownloadedFileEntity>,
    searchQuery: String,
    selectedCategory: MediaCategory?,
    defaultAudioFormat: AudioFormatOption,
    defaultAudioBitrate: AudioBitrate,
    showMenuButton: Boolean,
    onOpenDrawer: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onCategorySelected: (MediaCategory?) -> Unit,
    onCancelTask: (String) -> Unit,
    onClearFinishedTasks: () -> Unit,
    onPreviewFile: (DownloadedFileEntity) -> Unit,
    onExportFile: (DownloadedFileEntity) -> Unit,
    onDeleteFile: (DownloadedFileEntity) -> Unit,
    onImportImage: (Uri) -> Unit,
    onCleanExportVideo: (Uri) -> Unit,
    onExtractAudioVideo: (Uri, AudioFormatOption, AudioBitrate) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val vaultColors = LocalVaultColors.current
    var fabExpanded by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onImportImage(uri)
    }
    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onCleanExportVideo(uri)
    }
    val audioVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val fmt = if (defaultAudioFormat == AudioFormatOption.MP3) AudioFormatOption.M4A else defaultAudioFormat
            onExtractAudioVideo(uri, fmt, defaultAudioBitrate)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 160.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Header matching Media Library Screenshot 3
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (showMenuButton) {
                                IconButton(
                                    onClick = onOpenDrawer,
                                    modifier = Modifier.testTag("library_menu_button")
                                ) {
                                    Icon(Icons.Default.Menu, contentDescription = "Menu")
                                }
                            }
                            Column {
                                Text(
                                    text = "Media Library",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Your downloaded & extracted files",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Image(
                            painter = painterResource(id = R.drawable.img_vault_icon_fg),
                            contentDescription = "Vault emblem",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, EmeraldPill, CircleShape)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChanged,
                        placeholder = { Text("Search files...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChanged("") }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = EmeraldPill,
                            unfocusedBorderColor = vaultColors.glassBorder,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("file_manager_search_input")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Pill Filter Chips: All (Emerald active), Images, Videos, Audio
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LibraryFilterPill(
                            label = "All",
                            selected = selectedCategory == null,
                            onClick = { onCategorySelected(null) }
                        )
                        LibraryFilterPill(
                            label = "Images",
                            selected = selectedCategory == MediaCategory.IMAGE,
                            onClick = { onCategorySelected(MediaCategory.IMAGE) }
                        )
                        LibraryFilterPill(
                            label = "Videos",
                            selected = selectedCategory == MediaCategory.VIDEO,
                            onClick = { onCategorySelected(MediaCategory.VIDEO) }
                        )
                        LibraryFilterPill(
                            label = "Audio",
                            selected = selectedCategory == MediaCategory.AUDIO,
                            onClick = { onCategorySelected(MediaCategory.AUDIO) }
                        )
                    }
                }
            }

            // Active Queue Tasks (when running)
            if (activeTasks.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Active Queue (${activeTasks.size})",
                                style = MaterialTheme.typography.titleSmall
                            )
                            TextButton(onClick = onClearFinishedTasks) {
                                Text("Clear Finished")
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            activeTasks.forEach { task ->
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = task.title,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (task.status == TaskStatus.DOWNLOADING || task.status == TaskStatus.EXTRACTING_AUDIO) {
                                            IconButton(
                                                onClick = { onCancelTask(task.id) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Default.Cancel, contentDescription = "Cancel", modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                    LinearProgressIndicator(
                                        progress = { task.progress.coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
                                        color = when (task.status) {
                                            TaskStatus.FAILED -> MaterialTheme.colorScheme.error
                                            TaskStatus.COMPLETED -> EmeraldPill
                                            else -> vaultColors.purpleAccent
                                        }
                                    )
                                    Text(
                                        text = task.errorMessage ?: task.statusDetail,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (files.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Default.FolderOpen,
                                contentDescription = null,
                                tint = EmeraldPill,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "No files in your Media Library",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Download media from Dashboard or tap + to import images, videos, or extract audio.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(files, key = { it.id }) { file ->
                    MediaLibraryGridCard(
                        file = file,
                        onPreview = { onPreviewFile(file) },
                        onSaveToDevice = { onExportFile(file) },
                        onOpenExternal = {
                            val f = File(file.filePath)
                            if (f.exists()) {
                                val cat = runCatching { MediaCategory.valueOf(file.category) }.getOrDefault(MediaCategory.VIDEO)
                                runCatching {
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
                                    val mime = when (cat) {
                                        MediaCategory.VIDEO -> "video/*"
                                        MediaCategory.AUDIO -> "audio/*"
                                        MediaCategory.IMAGE -> "image/*"
                                    }
                                    val intent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(uri, mime)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Open with"))
                                }
                            }
                        },
                        onDelete = { onDeleteFile(file) }
                    )
                }
            }
        }

        // Expandable Speed-Dial FAB matching Screenshot 3
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AnimatedVisibility(
                visible = fabExpanded,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SpeedDialRow(
                        label = "Image",
                        icon = Icons.Default.Image,
                        onClick = {
                            fabExpanded = false
                            imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    )
                    SpeedDialRow(
                        label = "Video",
                        icon = Icons.Default.Videocam,
                        onClick = {
                            fabExpanded = false
                            videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        }
                    )
                    SpeedDialRow(
                        label = "Audio",
                        icon = Icons.Default.MusicNote,
                        onClick = {
                            fabExpanded = false
                            audioVideoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        }
                    )
                }
            }

            FloatingActionButton(
                onClick = { fabExpanded = !fabExpanded },
                shape = CircleShape,
                containerColor = EmeraldPill,
                contentColor = Color.Black,
                modifier = Modifier.testTag("library_speed_dial_fab")
            ) {
                Icon(
                    imageVector = if (fabExpanded) Icons.Default.Close else Icons.Default.Add,
                    contentDescription = if (fabExpanded) "Close actions" else "Add or extract local media"
                )
            }
        }
    }
}

@Composable
private fun LibraryFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val vaultColors = LocalVaultColors.current
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) EmeraldPill else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, if (selected) EmeraldPill else vaultColors.glassBorder),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (selected) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = null,
                    tint = Color.Black,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) Color.Black else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun MediaLibraryGridCard(
    file: DownloadedFileEntity,
    onPreview: () -> Unit,
    onSaveToDevice: () -> Unit,
    onOpenExternal: () -> Unit,
    onDelete: () -> Unit
) {
    val vaultColors = LocalVaultColors.current
    val category = runCatching { MediaCategory.valueOf(file.category) }.getOrDefault(MediaCategory.VIDEO)
    val badgeColor = when (category) {
        MediaCategory.AUDIO -> AudioBadgeAmber
        MediaCategory.VIDEO -> VideoBadgeBlue
        MediaCategory.IMAGE -> ImageBadgeGreen
    }
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f),
        border = BorderStroke(1.dp, vaultColors.glassBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onPreview)
            .testTag("preview_file_${file.id}")
    ) {
        Column {
            // Media Preview Tile
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.25f)
                    .background(Color(0xFF0E1017)),
                contentAlignment = Alignment.Center
            ) {
                when (category) {
                    MediaCategory.IMAGE -> {
                        AsyncImage(
                            model = File(file.filePath),
                            contentDescription = file.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    MediaCategory.VIDEO -> {
                        if (file.thumbnailUrl != null) {
                            AsyncImage(
                                model = file.thumbnailUrl,
                                contentDescription = file.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.68f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = "Play video",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    MediaCategory.AUDIO -> {
                        Icon(
                            Icons.Default.MusicNote,
                            contentDescription = "Audio track",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }

                // Category Pill Badge top-left
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = badgeColor,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = category.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }

                // Overflow Menu top-right
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                ) {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            Icons.Default.MoreVert,
                            contentDescription = "File options",
                            tint = Color.White
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Preview") },
                            leadingIcon = { Icon(Icons.Default.PlayArrow, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onPreview()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (file.mediaStoreUri != null) "Saved to Gallery" else "Save to Device") },
                            leadingIcon = { Icon(Icons.Default.SaveAlt, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onSaveToDevice()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Open External") },
                            onClick = {
                                menuExpanded = false
                                onOpenExternal()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }

            // Footer Metadata matching Screenshot 3
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(
                    text = file.fileName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = Formatters.formatBytes(file.fileSizeBytes),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SpeedDialRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    val vaultColors = LocalVaultColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, vaultColors.glassBorder),
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onClick)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
        SmallFloatingActionButton(
            onClick = onClick,
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = EmeraldPill
        ) {
            Icon(icon, contentDescription = label)
        }
    }
}
