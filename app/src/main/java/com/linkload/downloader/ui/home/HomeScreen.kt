package com.linkload.downloader.ui.home

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.linkload.downloader.domain.model.DownloadItem
import com.linkload.downloader.domain.model.DownloadStatus
import com.linkload.downloader.domain.model.MediaType
import com.linkload.downloader.ui.components.GlassCard
import com.linkload.downloader.ui.components.LinkLoadLogo
import com.linkload.downloader.ui.components.PlatformIconBadge
import com.linkload.downloader.ui.components.PrimaryGradientButton
import com.linkload.downloader.ui.components.SecondaryOutlineButton
import com.linkload.downloader.ui.theme.LinkLoadAccent
import com.linkload.downloader.ui.theme.LinkLoadBackground
import com.linkload.downloader.ui.theme.LinkLoadBorder
import com.linkload.downloader.ui.theme.LinkLoadSuccess
import com.linkload.downloader.ui.theme.LinkLoadSurface
import com.linkload.downloader.ui.theme.LinkLoadSurfaceHigh
import com.linkload.downloader.ui.theme.LinkLoadTextMuted
import com.linkload.downloader.ui.theme.LinkLoadTextPrimary
import com.linkload.downloader.ui.theme.LinkLoadTextSecondary
import com.linkload.downloader.ui.theme.MonoBodyStyle
import com.linkload.downloader.ui.theme.PlatformDirect
import com.linkload.downloader.ui.theme.PlatformFacebook
import com.linkload.downloader.ui.theme.PlatformInstagram
import com.linkload.downloader.ui.theme.PlatformX
import com.linkload.downloader.ui.theme.PlatformYouTube
import com.linkload.downloader.util.FormatUtils

@Composable
fun HomeScreen(
    urlInput: String,
    sharedUrlChoices: List<String>,
    downloads: List<DownloadItem>,
    onUrlChange: (String) -> Unit,
    onClearUrl: () -> Unit,
    onAnalyseClick: () -> Unit,
    onSelectSharedUrl: (String) -> Unit,
    onDismissSharedChoices: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenQueue: () -> Unit,
    onImportOwnedMedia: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val completed = downloads.filter { it.downloadStatus == DownloadStatus.COMPLETED }
    val active = downloads.filter {
        it.downloadStatus == DownloadStatus.DOWNLOADING || it.downloadStatus == DownloadStatus.QUEUED
    }
    val totalDownloadedBytes = completed.sumOf { it.fileSize.coerceAtLeast(0L) }
    val recent = completed.take(4)

    Box(modifier = modifier.fillMaxSize().background(LinkLoadBackground)) {
        // Subtle ambient hero artwork at the top edge
        Image(
            painter = painterResource(R.drawable.bg_linkload_hero),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .alpha(0.55f),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(290.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, LinkLoadBackground),
                    ),
                ),
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LinkLoadLogo()
                    Surface(
                        onClick = onOpenDownloads,
                        shape = CircleShape,
                        color = LinkLoadSurfaceHigh,
                        border = BorderStroke(1.dp, LinkLoadBorder),
                        modifier = Modifier.testTag("home_quick_downloads_btn"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = "Open Downloads",
                                tint = LinkLoadAccent,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "${completed.size}",
                                style = MaterialTheme.typography.labelLarge,
                                color = LinkLoadTextPrimary,
                            )
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Ready for your next link",
                        style = MaterialTheme.typography.headlineMedium,
                        color = LinkLoadTextPrimary,
                    )
                    Text(
                        text = "Identify links, check genuine quality, and download authorized direct media privately on your device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LinkLoadTextSecondary,
                    )
                }
            }

            // Shared multiple URLs picker (when user shares text containing >1 URL)
            item {
                AnimatedVisibility(visible = sharedUrlChoices.isNotEmpty()) {
                    GlassCard(
                        borderColor = LinkLoadAccent.copy(alpha = 0.5f),
                        containerColor = LinkLoadSurfaceHigh,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Multiple shared links found",
                                style = MaterialTheme.typography.titleSmall,
                                color = LinkLoadTextPrimary,
                            )
                            TextButton(onClick = onDismissSharedChoices) {
                                Text("Dismiss", color = LinkLoadTextSecondary)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            sharedUrlChoices.forEach { url ->
                                Surface(
                                    onClick = { onSelectSharedUrl(url) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = LinkLoadSurface,
                                    border = BorderStroke(1.dp, LinkLoadBorder),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Link,
                                            contentDescription = null,
                                            tint = LinkLoadAccent,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = url,
                                            style = MonoBodyStyle,
                                            color = LinkLoadTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Primary URL Paste Card
            item {
                GlassCard(
                    contentPadding = PaddingValues(16.dp),
                    borderColor = if (urlInput.isNotBlank()) LinkLoadAccent.copy(alpha = 0.55f) else LinkLoadBorder,
                ) {
                    Text(
                        text = "Media or platform link",
                        style = MaterialTheme.typography.titleSmall,
                        color = LinkLoadTextSecondary,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = onUrlChange,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.url_input_hint),
                                color = LinkLoadTextMuted,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Link,
                                contentDescription = null,
                                tint = LinkLoadAccent,
                            )
                        },
                        trailingIcon = {
                            if (urlInput.isNotEmpty()) {
                                IconButton(
                                    onClick = onClearUrl,
                                    modifier = Modifier.testTag("clear_url_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Clear,
                                        contentDescription = stringResource(R.string.action_clear),
                                        tint = LinkLoadTextSecondary,
                                    )
                                }
                            }
                        },
                        textStyle = MonoBodyStyle.copy(color = LinkLoadTextPrimary),
                        singleLine = false,
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LinkLoadAccent,
                            unfocusedBorderColor = LinkLoadBorder,
                            focusedContainerColor = LinkLoadBackground,
                            unfocusedContainerColor = LinkLoadBackground,
                            cursorColor = LinkLoadAccent,
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Search,
                        ),
                        keyboardActions = KeyboardActions(onSearch = { onAnalyseClick() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("url_input_field"),
                    )

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SecondaryOutlineButton(
                            text = stringResource(R.string.action_paste),
                            icon = Icons.Rounded.ContentPaste,
                            testTag = "paste_clipboard_button",
                            onClick = {
                                // Explicit user-triggered clipboard read ONLY (never in background)
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val clipText = clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                                if (!clipText.isNullOrBlank()) {
                                    val urls = FormatUtils.extractUrlsFromText(clipText)
                                    onUrlChange(urls.firstOrNull() ?: clipText.trim())
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                        SecondaryOutlineButton(
                            text = stringResource(R.string.action_clear),
                            icon = Icons.Rounded.Clear,
                            enabled = urlInput.isNotEmpty(),
                            testTag = "clear_url_secondary_button",
                            onClick = onClearUrl,
                            modifier = Modifier.weight(0.9f),
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    PrimaryGradientButton(
                        text = stringResource(R.string.action_analyse),
                        icon = Icons.Rounded.Search,
                        enabled = urlInput.isNotBlank(),
                        testTag = "analyse_link_button",
                        onClick = onAnalyseClick,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Supported platforms strip
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Recognized sources",
                        style = MaterialTheme.typography.titleSmall,
                        color = LinkLoadTextSecondary,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PlatformIconBadge("Direct Media", PlatformDirect, Icons.Rounded.Download)
                        PlatformIconBadge("Instagram", PlatformInstagram, Icons.Rounded.Public)
                        PlatformIconBadge("Facebook", PlatformFacebook, Icons.Rounded.Public)
                        PlatformIconBadge("X", PlatformX, Icons.Rounded.Public)
                        PlatformIconBadge("YouTube", PlatformYouTube, Icons.Rounded.SmartDisplay)
                    }
                    Text(
                        text = "Direct authorized URLs download natively. Social platforms open safely or support official archive import.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LinkLoadTextMuted,
                    )
                }
            }

            // Activity Summary Card
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MetricTile(
                        label = "Saved",
                        value = "${completed.size}",
                        sub = if (totalDownloadedBytes > 0L) FormatUtils.formatBytes(totalDownloadedBytes) else "Offline ready",
                        accent = LinkLoadSuccess,
                        onClick = onOpenDownloads,
                        modifier = Modifier.weight(1f),
                    )
                    MetricTile(
                        label = "Active Queue",
                        value = "${active.size}",
                        sub = if (active.isEmpty()) "Idle" else "In progress",
                        accent = LinkLoadAccent,
                        onClick = onOpenQueue,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Import user-owned media quick action
            item {
                GlassCard(
                    onClick = onImportOwnedMedia,
                    containerColor = LinkLoadSurfaceHigh,
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier.testTag("home_import_media_card"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(LinkLoadAccent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VideoLibrary,
                                contentDescription = null,
                                tint = LinkLoadAccent,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Import your own media",
                                style = MaterialTheme.typography.titleMedium,
                                color = LinkLoadTextPrimary,
                            )
                            Text(
                                text = "Add clips exported from Instagram, Facebook, X, or YouTube Studio.",
                                style = MaterialTheme.typography.bodySmall,
                                color = LinkLoadTextSecondary,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ArrowOutward,
                            contentDescription = null,
                            tint = LinkLoadTextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Recently downloaded section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Recently downloaded",
                        style = MaterialTheme.typography.titleMedium,
                        color = LinkLoadTextPrimary,
                    )
                    if (completed.isNotEmpty()) {
                        TextButton(onClick = onOpenDownloads) {
                            Text("View all", color = LinkLoadAccent)
                        }
                    }
                }
            }

            if (recent.isEmpty()) {
                item {
                    GlassCard(
                        contentPadding = PaddingValues(20.dp),
                        borderColor = LinkLoadBorder.copy(alpha = 0.6f),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Image(
                                painter = painterResource(R.drawable.img_empty_downloads),
                                contentDescription = "Empty downloads illustration",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(14.dp)),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.msg_empty_downloads_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = LinkLoadTextPrimary,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = stringResource(R.string.msg_empty_downloads_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LinkLoadTextSecondary,
                                )
                            }
                        }
                    }
                }
            } else {
                items(recent, key = { it.id }) { item ->
                    RecentDownloadRow(item = item, onClick = onOpenDownloads)
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        onClick = onClick,
        contentPadding = PaddingValues(14.dp),
        modifier = modifier,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = LinkLoadTextSecondary)
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = LinkLoadTextPrimary,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
            Text(text = sub, style = MaterialTheme.typography.labelMedium, color = accent, maxLines = 1)
        }
    }
}

@Composable
private fun RecentDownloadRow(item: DownloadItem, onClick: () -> Unit) {
    GlassCard(
        onClick = onClick,
        contentPadding = PaddingValues(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(12.dp))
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
                        imageVector = when (item.mediaType) {
                            MediaType.VIDEO -> Icons.Rounded.PlayArrow
                            MediaType.IMAGE -> Icons.Rounded.Image
                            MediaType.AUDIO -> Icons.Rounded.Audiotrack
                            MediaType.UNKNOWN -> Icons.Rounded.Download
                        },
                        contentDescription = null,
                        tint = LinkLoadAccent,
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
                    text = "${item.sourcePlatform.shortLabel} • ${FormatUtils.formatBytes(item.fileSize)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = LinkLoadTextSecondary,
                )
            }
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Completed",
                tint = LinkLoadSuccess,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
