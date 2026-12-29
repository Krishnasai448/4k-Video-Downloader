package com.linkload.downloader.ui.downloads

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.linkload.downloader.domain.model.DownloadItem
import com.linkload.downloader.domain.model.DownloadStatus
import com.linkload.downloader.domain.model.MediaType
import com.linkload.downloader.ui.components.GlassCard
import com.linkload.downloader.ui.components.LinkLoadTopBar
import com.linkload.downloader.ui.components.StatusPill
import com.linkload.downloader.ui.components.StatusTone
import com.linkload.downloader.ui.theme.LinkLoadAccent
import com.linkload.downloader.ui.theme.LinkLoadAccentContainer
import com.linkload.downloader.ui.theme.LinkLoadBackground
import com.linkload.downloader.ui.theme.LinkLoadBorder
import com.linkload.downloader.ui.theme.LinkLoadError
import com.linkload.downloader.ui.theme.LinkLoadSurface
import com.linkload.downloader.ui.theme.LinkLoadSurfaceHigh
import com.linkload.downloader.ui.theme.LinkLoadTextMuted
import com.linkload.downloader.ui.theme.LinkLoadTextPrimary
import com.linkload.downloader.ui.theme.LinkLoadTextSecondary
import com.linkload.downloader.ui.theme.MonoBodyStyle
import com.linkload.downloader.util.FormatUtils

private enum class DownloadFilterTab(val label: String) {
    ALL("All"),
    VIDEOS("Videos"),
    IMAGES("Images"),
    AUDIO("Audio"),
    FAILED("Failed"),
}

@Composable
fun DownloadsScreen(
    downloads: List<DownloadItem>,
    onImportMedia: () -> Unit,
    onRetry: (Long) -> Unit,
    onRename: (DownloadItem, String) -> Unit,
    onDelete: (DownloadItem, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(DownloadFilterTab.ALL) }
    var renameTarget by remember { mutableStateOf<DownloadItem?>(null) }
    var deleteTarget by remember { mutableStateOf<DownloadItem?>(null) }
    var detailsTarget by remember { mutableStateOf<DownloadItem?>(null) }

    val filtered = remember(downloads, selectedTab) {
        when (selectedTab) {
            DownloadFilterTab.ALL -> downloads.filter {
                it.downloadStatus == DownloadStatus.COMPLETED || it.downloadStatus == DownloadStatus.FAILED
            }
            DownloadFilterTab.VIDEOS -> downloads.filter {
                it.downloadStatus == DownloadStatus.COMPLETED && it.mediaType == MediaType.VIDEO
            }
            DownloadFilterTab.IMAGES -> downloads.filter {
                it.downloadStatus == DownloadStatus.COMPLETED && it.mediaType == MediaType.IMAGE
            }
            DownloadFilterTab.AUDIO -> downloads.filter {
                it.downloadStatus == DownloadStatus.COMPLETED && it.mediaType == MediaType.AUDIO
            }
            DownloadFilterTab.FAILED -> downloads.filter {
                it.downloadStatus == DownloadStatus.FAILED || it.downloadStatus == DownloadStatus.CANCELLED
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LinkLoadBackground),
    ) {
        LinkLoadTopBar(
            title = "Downloads",
            subtitle = "Offline media library",
            actions = {
                IconButton(
                    onClick = onImportMedia,
                    modifier = Modifier.testTag("downloads_import_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.action_import_media),
                        tint = LinkLoadAccent,
                    )
                }
            },
        )

        // Category tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DownloadFilterTab.entries.forEach { tab ->
                val active = tab == selectedTab
                FilterChip(
                    selected = active,
                    onClick = { selectedTab = tab },
                    label = { Text(tab.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = LinkLoadAccentContainer,
                        selectedLabelColor = LinkLoadAccent,
                        containerColor = LinkLoadSurface,
                        labelColor = LinkLoadTextSecondary,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = active,
                        borderColor = LinkLoadBorder,
                        selectedBorderColor = LinkLoadAccent,
                    ),
                    modifier = Modifier.testTag("downloads_tab_${tab.name.lowercase()}"),
                )
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            if (filtered.isEmpty()) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_empty_downloads),
                        contentDescription = "Empty downloads",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(120.dp)
                            .clip(RoundedCornerShape(24.dp)),
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "No ${if (selectedTab == DownloadFilterTab.ALL) "" else "${selectedTab.label.lowercase()} "}items here",
                        style = MaterialTheme.typography.titleLarge,
                        color = LinkLoadTextPrimary,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Completed downloads and imported media stay indexed here offline.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LinkLoadTextSecondary,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .align(Alignment.TopCenter),
                    contentPadding = PaddingValues(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(filtered, key = { it.id }) { item ->
                        DownloadedItemCard(
                            item = item,
                            onOpen = {
                                val uriStr = item.fileUri ?: return@DownloadedItemCard
                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(Uri.parse(uriStr), item.mimeType)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                runCatching { context.startActivity(intent) }
                            },
                            onShare = {
                                val uriStr = item.fileUri ?: return@DownloadedItemCard
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = item.mimeType
                                    putExtra(Intent.EXTRA_STREAM, Uri.parse(uriStr))
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(send, "Share ${item.fileName}"))
                                }
                            },
                            onRename = { renameTarget = item },
                            onDelete = { deleteTarget = item },
                            onDetails = { detailsTarget = item },
                            onRetry = { onRetry(item.id) },
                        )
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        var text by remember(target.id) { mutableStateOf(target.fileName.substringBeforeLast('.')) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = LinkLoadSurface,
            title = { Text("Rename file", color = LinkLoadTextPrimary) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    label = { Text("New name") },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (text.isNotBlank()) onRename(target, text)
                        renameTarget = null
                    },
                ) { Text("Save", color = LinkLoadAccent) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("Cancel", color = LinkLoadTextSecondary)
                }
            },
        )
    }

    deleteTarget?.let { target ->
        var deleteFile by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = LinkLoadSurface,
            title = { Text("Delete item?", color = LinkLoadTextPrimary) },
            text = {
                Column {
                    Text("Remove '${target.fileName}' from LinkLoad?", color = LinkLoadTextSecondary)
                    if (!target.fileUri.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = deleteFile, onCheckedChange = { deleteFile = it })
                            Text("Also delete file from device storage", color = LinkLoadTextPrimary)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(target, deleteFile)
                        deleteTarget = null
                    },
                ) { Text("Delete", color = LinkLoadError) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Cancel", color = LinkLoadTextSecondary)
                }
            },
        )
    }

    detailsTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { detailsTarget = null },
            containerColor = LinkLoadSurface,
            title = { Text("Media details", color = LinkLoadTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DetailLine("File", target.fileName)
                    DetailLine("Platform", target.sourcePlatform.displayName)
                    DetailLine("Size", FormatUtils.formatBytes(target.fileSize))
                    DetailLine("MIME", target.mimeType)
                    FormatUtils.formatResolution(target.resolutionWidth, target.resolutionHeight)?.let {
                        DetailLine("Resolution", it)
                    }
                    DetailLine("Location", target.filePath ?: target.fileUri ?: "Unknown")
                    DetailLine("Date", FormatUtils.formatDate(target.completedAt ?: target.createdAt))
                    if (!target.checksum.isNullOrBlank()) {
                        DetailLine("SHA-256", target.checksum.take(24) + "…")
                    }
                    DetailLine("Source URL", target.sourceUrl)
                }
            },
            confirmButton = {
                TextButton(onClick = { detailsTarget = null }) {
                    Text("Close", color = LinkLoadAccent)
                }
            },
        )
    }
}

@Composable
private fun DownloadedItemCard(
    item: DownloadItem,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onDetails: () -> Unit,
    onRetry: () -> Unit,
) {
    val isFailed = item.downloadStatus == DownloadStatus.FAILED || item.downloadStatus == DownloadStatus.CANCELLED
    GlassCard(
        onClick = if (!isFailed) onOpen else null,
        contentPadding = PaddingValues(12.dp),
        modifier = Modifier.testTag("download_item_${item.id}"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(LinkLoadSurfaceHigh),
                contentAlignment = Alignment.Center,
            ) {
                if (!item.fileUri.isNullOrBlank() && (item.mediaType == MediaType.IMAGE || item.mediaType == MediaType.VIDEO)) {
                    AsyncImage(
                        model = item.fileUri,
                        contentDescription = item.fileName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = when {
                            isFailed -> Icons.Rounded.ErrorOutline
                            item.mediaType == MediaType.VIDEO -> Icons.Rounded.PlayArrow
                            item.mediaType == MediaType.IMAGE -> Icons.Rounded.Image
                            item.mediaType == MediaType.AUDIO -> Icons.Rounded.Audiotrack
                            else -> Icons.Rounded.Info
                        },
                        contentDescription = null,
                        tint = if (isFailed) LinkLoadError else LinkLoadAccent,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.fileName,
                    style = MaterialTheme.typography.titleSmall,
                    color = LinkLoadTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append(item.sourcePlatform.shortLabel)
                        append(" • ${FormatUtils.formatBytes(item.fileSize)}")
                        FormatUtils.formatResolution(item.resolutionWidth, item.resolutionHeight)?.let {
                            append(" • ${it.substringBefore(' ')}")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = LinkLoadTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.filePath ?: FormatUtils.formatDate(item.completedAt ?: item.createdAt),
                    style = MonoBodyStyle,
                    color = LinkLoadTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isFailed) {
                StatusPill(item.downloadStatus.label, StatusTone.ERROR)
            }
        }

        if (isFailed && !item.errorMessage.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(text = item.errorMessage, style = MaterialTheme.typography.bodySmall, color = LinkLoadError)
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isFailed) {
                IconButton(onClick = onRetry) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Retry", tint = LinkLoadAccent)
                }
            } else {
                IconButton(onClick = onOpen) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play or open", tint = LinkLoadAccent)
                }
                IconButton(onClick = onShare) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share", tint = LinkLoadTextSecondary)
                }
                IconButton(onClick = onRename) {
                    Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = "Rename", tint = LinkLoadTextSecondary)
                }
            }
            IconButton(onClick = onDetails) {
                Icon(Icons.Rounded.Info, contentDescription = "Details", tint = LinkLoadTextSecondary)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = LinkLoadError)
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Column {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = LinkLoadTextMuted)
        Text(text = value, style = MonoBodyStyle, color = LinkLoadTextPrimary, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}
