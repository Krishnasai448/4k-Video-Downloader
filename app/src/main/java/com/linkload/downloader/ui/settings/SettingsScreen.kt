package com.linkload.downloader.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.linkload.downloader.domain.model.AppSettings
import com.linkload.downloader.domain.model.QualityPreference
import com.linkload.downloader.ui.components.GlassCard
import com.linkload.downloader.ui.components.LinkLoadTopBar
import com.linkload.downloader.ui.theme.LinkLoadAccent
import com.linkload.downloader.ui.theme.LinkLoadBackground
import com.linkload.downloader.ui.theme.LinkLoadBorderSubtle
import com.linkload.downloader.ui.theme.LinkLoadError
import com.linkload.downloader.ui.theme.LinkLoadSurface
import com.linkload.downloader.ui.theme.LinkLoadTextMuted
import com.linkload.downloader.ui.theme.LinkLoadTextPrimary
import com.linkload.downloader.ui.theme.LinkLoadTextSecondary
import com.linkload.downloader.util.FormatUtils

@Composable
fun SettingsScreen(
    settings: AppSettings,
    availableStorageBytes: Long,
    onPreferredQualityChange: (QualityPreference) -> Unit,
    onWifiOnlyChange: (Boolean) -> Unit,
    onDownloadLocationChange: (String) -> Unit,
    onSimultaneousDownloadsChange: (Int) -> Unit,
    onNotificationsEnabledChange: (Boolean) -> Unit,
    onAutoFileNamingChange: (Boolean) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showQualityDialog by remember { mutableStateOf(false) }
    var showLocationDialog by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showLicencesDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        onNotificationsEnabledChange(granted)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LinkLoadBackground),
    ) {
        LinkLoadTopBar(
            title = "Settings",
            subtitle = "Preferences, storage & privacy",
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                SectionLabel("Downloads")
                Spacer(Modifier.height(8.dp))
                GlassCard(contentPadding = PaddingValues(vertical = 6.dp)) {
                    SettingsClickRow(
                        icon = Icons.Rounded.HighQuality,
                        title = "Default quality",
                        subtitle = settings.preferredQuality.displayName,
                        onClick = { showQualityDialog = true },
                        testTag = "settings_quality_row",
                    )
                    HorizontalDivider(color = LinkLoadBorderSubtle, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsClickRow(
                        icon = Icons.Rounded.Folder,
                        title = "Download location",
                        subtitle = buildString {
                            append(settings.downloadLocation)
                            if (availableStorageBytes > 0L) append(" • ${FormatUtils.formatBytes(availableStorageBytes)} free")
                        },
                        onClick = { showLocationDialog = true },
                    )
                    HorizontalDivider(color = LinkLoadBorderSubtle, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsSwitchRow(
                        icon = Icons.Rounded.Wifi,
                        title = "Wi-Fi only",
                        subtitle = "Pause transfers when on mobile data",
                        checked = settings.wifiOnly,
                        onCheckedChange = onWifiOnlyChange,
                        testTag = "settings_wifi_switch",
                    )
                    HorizontalDivider(color = LinkLoadBorderSubtle, modifier = Modifier.padding(horizontal = 16.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Speed, contentDescription = null, tint = LinkLoadAccent)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 14.dp),
                        ) {
                            Text("Simultaneous downloads", style = MaterialTheme.typography.titleSmall, color = LinkLoadTextPrimary)
                            Text("Max concurrent HTTP transfers (1–4)", style = MaterialTheme.typography.bodySmall, color = LinkLoadTextSecondary)
                        }
                        IconButton(
                            onClick = { onSimultaneousDownloadsChange((settings.simultaneousDownloads - 1).coerceAtLeast(1)) },
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease simultaneous downloads", tint = LinkLoadTextPrimary)
                        }
                        Text("${settings.simultaneousDownloads}", style = MaterialTheme.typography.titleMedium, color = LinkLoadAccent)
                        IconButton(
                            onClick = { onSimultaneousDownloadsChange((settings.simultaneousDownloads + 1).coerceAtMost(4)) },
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase simultaneous downloads", tint = LinkLoadTextPrimary)
                        }
                    }
                    HorizontalDivider(color = LinkLoadBorderSubtle, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsSwitchRow(
                        icon = Icons.Rounded.TextFields,
                        title = "Automatic file naming",
                        subtitle = "Sanitize filenames from headers & URLs",
                        checked = settings.autoFileNaming,
                        onCheckedChange = onAutoFileNamingChange,
                    )
                    HorizontalDivider(color = LinkLoadBorderSubtle, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsSwitchRow(
                        icon = Icons.Rounded.Notifications,
                        title = "Notifications",
                        subtitle = "Show progress & completion alerts",
                        checked = settings.notificationsEnabled,
                        onCheckedChange = { enable ->
                            if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onNotificationsEnabledChange(enable)
                            }
                        },
                    )
                }
            }

            item {
                SectionLabel("Data & privacy")
                Spacer(Modifier.height(8.dp))
                GlassCard(contentPadding = PaddingValues(vertical = 6.dp)) {
                    SettingsClickRow(
                        icon = Icons.Rounded.DeleteSweep,
                        title = "Clear download history",
                        subtitle = "Removes completed, failed and cancelled records",
                        iconTint = LinkLoadError,
                        onClick = { showClearDialog = true },
                        testTag = "settings_clear_history_row",
                    )
                    HorizontalDivider(color = LinkLoadBorderSubtle, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsClickRow(
                        icon = Icons.Rounded.Security,
                        title = "Privacy policy",
                        subtitle = "Zero tracking, no accounts, local-only history",
                        onClick = { showPrivacyDialog = true },
                    )
                    HorizontalDivider(color = LinkLoadBorderSubtle, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsClickRow(
                        icon = Icons.Rounded.Description,
                        title = "Open-source licences",
                        subtitle = "Kotlin, Jetpack Compose, OkHttp, Room, Coil",
                        onClick = { showLicencesDialog = true },
                    )
                    HorizontalDivider(color = LinkLoadBorderSubtle, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsClickRow(
                        icon = Icons.Rounded.Info,
                        title = "About LinkLoad",
                        subtitle = "Version 1.0 • Paste. Choose Quality. Download.",
                        onClick = { showAboutDialog = true },
                    )
                }
            }
        }
    }

    if (showQualityDialog) {
        AlertDialog(
            onDismissRequest = { showQualityDialog = false },
            containerColor = LinkLoadSurface,
            title = { Text("Default quality preference", color = LinkLoadTextPrimary) },
            text = {
                Column {
                    QualityPreference.entries.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onPreferredQualityChange(option)
                                    showQualityDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = option == settings.preferredQuality, onClick = null)
                            Text(
                                text = option.displayName,
                                style = MaterialTheme.typography.bodyLarge,
                                color = LinkLoadTextPrimary,
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQualityDialog = false }) { Text("Done", color = LinkLoadAccent) }
            },
        )
    }

    if (showLocationDialog) {
        val options = listOf("Downloads/LinkLoad", "Media/LinkLoad (by type)")
        AlertDialog(
            onDismissRequest = { showLocationDialog = false },
            containerColor = LinkLoadSurface,
            title = { Text("Download location", color = LinkLoadTextPrimary) },
            text = {
                Column {
                    options.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDownloadLocationChange(option)
                                    showLocationDialog = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = option == settings.downloadLocation, onClick = null)
                            Text(option, color = LinkLoadTextPrimary, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLocationDialog = false }) { Text("Close", color = LinkLoadAccent) }
            },
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = LinkLoadSurface,
            title = { Text("Clear history?", color = LinkLoadTextPrimary) },
            text = {
                Text(
                    "This clears your download log inside LinkLoad. Files saved in MediaStore stay on your device.",
                    color = LinkLoadTextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearHistory()
                        showClearDialog = false
                    },
                ) { Text("Clear", color = LinkLoadError) }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel", color = LinkLoadTextSecondary) }
            },
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            containerColor = LinkLoadSurface,
            title = { Text("Privacy Policy", color = LinkLoadTextPrimary) },
            text = {
                Text(
                    "LinkLoad is privacy-first:\n\n" +
                        "• No account, login, tracking, or advertising SDKs.\n" +
                        "• Download history and settings remain strictly on your device.\n" +
                        "• Clipboard is read ONLY when you explicitly tap Paste.\n" +
                        "• Network requests go directly to URLs you submit — never through proxies.\n" +
                        "• LinkLoad never collects social-media passwords or cookies.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LinkLoadTextSecondary,
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) { Text("OK", color = LinkLoadAccent) }
            },
        )
    }

    if (showLicencesDialog) {
        AlertDialog(
            onDismissRequest = { showLicencesDialog = false },
            containerColor = LinkLoadSurface,
            title = { Text("Open-source licences", color = LinkLoadTextPrimary) },
            text = {
                Text(
                    "LinkLoad uses open-source libraries licensed under Apache 2.0:\n\n" +
                        "• Kotlin & Coroutines\n" +
                        "• AndroidX Jetpack Compose, Material 3, Navigation, Room, DataStore & WorkManager\n" +
                        "• OkHttp by Square\n" +
                        "• Coil Image Loader",
                    style = MaterialTheme.typography.bodySmall,
                    color = LinkLoadTextSecondary,
                )
            },
            confirmButton = {
                TextButton(onClick = { showLicencesDialog = false }) { Text("OK", color = LinkLoadAccent) }
            },
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = LinkLoadSurface,
            title = { Text("About LinkLoad", color = LinkLoadTextPrimary) },
            text = {
                Text(
                    "LinkLoad v1.0\nPaste. Choose Quality. Download.\n\n" +
                        "Fast media-link assistant and authorized direct media downloader. " +
                        "For Instagram, Facebook, X, and YouTube, LinkLoad respects platform restrictions and guides official creator-owned exports.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LinkLoadTextSecondary,
                )
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) { Text("Close", color = LinkLoadAccent) }
            },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = LinkLoadTextMuted,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun SettingsClickRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    iconTint: androidx.compose.ui.graphics.Color = LinkLoadAccent,
    testTag: String? = null,
) {
    val mod = Modifier
        .fillMaxWidth()
        .clickable(onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 14.dp)
        .let { if (testTag != null) it.testTag(testTag) else it }
    Row(
        modifier = mod,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = iconTint)
        Column(modifier = Modifier.padding(start = 14.dp).weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = LinkLoadTextPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = LinkLoadTextSecondary)
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String? = null,
) {
    val mod = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 10.dp)
    Row(
        modifier = mod,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = LinkLoadAccent)
        Column(modifier = Modifier.padding(horizontal = 14.dp).weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = LinkLoadTextPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = LinkLoadTextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = LinkLoadTextPrimary,
                checkedTrackColor = LinkLoadAccent,
            ),
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
        )
    }
}
