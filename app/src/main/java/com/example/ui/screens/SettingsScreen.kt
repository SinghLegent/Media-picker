package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.AudioBitrate
import com.example.domain.model.AudioFormatOption
import com.example.domain.model.SaveLocationMode
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserSettings
import com.example.domain.model.VideoQualityPreference
import com.example.ui.components.GlassCard
import com.example.ui.components.WatermarkPolicyBadge
import com.example.ui.theme.LocalVaultColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: UserSettings,
    onUpdateVideoQuality: (VideoQualityPreference) -> Unit,
    onUpdateAudioFormat: (AudioFormatOption) -> Unit,
    onUpdateAudioBitrate: (AudioBitrate) -> Unit,
    onUpdateSaveLocation: (SaveLocationMode) -> Unit,
    onUpdateThemeMode: (ThemeMode) -> Unit,
    onUpdatePersonalAdapterUrl: (String) -> Unit,
    onClearHistory: () -> Unit,
    onClearVaultFiles: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vaultColors = LocalVaultColors.current
    var adapterUrlDraft by remember(settings.personalAdapterBaseUrl) {
        mutableStateOf(settings.personalAdapterBaseUrl)
    }
    var confirmClearHistory by remember { mutableStateOf(false) }
    var confirmClearFiles by remember { mutableStateOf(false) }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text("Clear Download History?") },
            text = { Text("All local history entries will be permanently deleted.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClearHistory = false
                        onClearHistory()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Clear History") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearHistory = false }) { Text("Cancel") }
            }
        )
    }

    if (confirmClearFiles) {
        AlertDialog(
            onDismissRequest = { confirmClearFiles = false },
            title = { Text("Delete All Vault Files?") },
            text = { Text("This deletes all downloaded media files inside Media Vault's private storage.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClearFiles = false
                        onClearVaultFiles()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete Files") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearFiles = false }) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                Text(
                    text = "Settings & Privacy",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Configure default media quality, theme, storage, and local-only household options.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Theme Mode
        item {
            GlassCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Palette, contentDescription = null, tint = vaultColors.goldAccent)
                    Text("Appearance Theme", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onUpdateThemeMode(mode) },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = vaultColors.goldGlow,
                                selectedLabelColor = vaultColors.goldAccent
                            ),
                            modifier = Modifier.testTag("theme_chip_${mode.name}")
                        )
                    }
                }
            }
        }

        // Default Video Quality & Audio Format/Bitrate
        item {
            GlassCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = vaultColors.goldAccent)
                    Text("Default Media Preferences", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text("Default Video Quality", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VideoQualityPreference.entries.forEach { q ->
                        FilterChip(
                            selected = settings.defaultVideoQuality == q,
                            onClick = { onUpdateVideoQuality(q) },
                            label = { Text(q.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = vaultColors.goldGlow,
                                selectedLabelColor = vaultColors.goldAccent
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text("Default Audio Extraction Format", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(6.dp))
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
                            selected = settings.defaultAudioFormat == fmt,
                            onClick = { onUpdateAudioFormat(fmt) },
                            label = { Text(fmt.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = vaultColors.purpleGlow,
                                selectedLabelColor = vaultColors.purpleAccent
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text("Default Audio Bitrate", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AudioBitrate.entries.forEach { br ->
                        FilterChip(
                            selected = settings.defaultAudioBitrate == br,
                            onClick = { onUpdateAudioBitrate(br) },
                            label = { Text(br.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = vaultColors.purpleGlow,
                                selectedLabelColor = vaultColors.purpleAccent
                            )
                        )
                    }
                }
            }
        }

        // Default Save Location
        item {
            GlassCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, tint = vaultColors.goldAccent)
                    Text("Default Download Location", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(modifier = Modifier.height(8.dp))
                SaveLocationMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = settings.defaultSaveLocation == mode,
                            onClick = { onUpdateSaveLocation(mode) }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = mode.label, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = mode.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Optional Modular Household Adapter Endpoint
        item {
            GlassCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Dns, contentDescription = null, tint = vaultColors.purpleAccent)
                    Text("Optional Local Household Adapter", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Leave blank for pure on-device mode. If you run your own private household media adapter on your local computer/NAS (e.g. http://10.0.2.2:8080 or https://vault.local), enter its base URL here. No credentials are stored in app code.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = adapterUrlDraft,
                    onValueChange = { adapterUrlDraft = it },
                    placeholder = { Text("http://127.0.0.1:8080 (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onUpdatePersonalAdapterUrl(adapterUrlDraft) },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Save Endpoint")
                    }
                    if (adapterUrlDraft.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                adapterUrlDraft = ""
                                onUpdatePersonalAdapterUrl("")
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Disable")
                        }
                    }
                }
            }
        }

        // Privacy, Watermark & Data Deletion
        item {
            GlassCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.PrivacyTip, contentDescription = null, tint = vaultColors.goldAccent)
                    Text("Privacy & Watermark Integrity", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "• Strictly personal household execution — zero public accounts, zero search indexing, zero analytics, and zero ad trackers.\n• All history, files, and settings stay locally on your device.\n• Never requests social media passwords or bypasses DRM/login protections.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                WatermarkPolicyBadge(
                    text = "Clean watermark-free sources are preserved cleanly; third-party attribution watermarks are never removed or altered."
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { confirmClearHistory = true },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_clear_history_button")
                    ) {
                        Icon(
                            Icons.Default.DeleteSweep,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Clear History", color = MaterialTheme.colorScheme.error)
                    }

                    OutlinedButton(
                        onClick = { confirmClearFiles = true },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_clear_files_button")
                    ) {
                        Icon(
                            Icons.Default.DeleteForever,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Clear Files", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
