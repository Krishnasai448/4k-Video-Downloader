package com.linkload.downloader.ui.queue

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.linkload.downloader.domain.model.DownloadItem
import com.linkload.downloader.domain.model.DownloadStatus
import com.linkload.downloader.ui.components.GlassCard
import com.linkload.downloader.ui.components.LinkLoadTopBar
import com.linkload.downloader.ui.components.SecondaryOutlineButton
import com.linkload.downloader.ui.components.StatusPill
import com.linkload.downloader.ui.components.StatusTone
import com.linkload.downloader.ui.theme.LinkLoadAccent
import com.linkload.downloader.ui.theme.LinkLoadBackground
import com.linkload.downloader.ui.theme.LinkLoadError
import com.linkload.downloader.ui.theme.LinkLoadSurfaceHigh
import com.linkload.downloader.ui.theme.LinkLoadTextMuted
import com.linkload.downloader.ui.theme.LinkLoadTextPrimary
import com.linkload.downloader.ui.theme.LinkLoadTextSecondary
import com.linkload.downloader.ui.theme.MonoBodyStyle
import com.linkload.downloader.util.FormatUtils

@Composable
fun QueueScreen(
    downloads: List<DownloadItem>,
    onPause: (Long) -> Unit,
    onResume: (Long) -> Unit,
    onCancel: (Long) -> Unit,
    onRetry: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val queueItems = downloads.filter {
        it.downloadStatus in setOf(
            DownloadStatus.DOWNLOADING,
            DownloadStatus.QUEUED,
            DownloadStatus.PAUSED,
            DownloadStatus.FAILED,
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LinkLoadBackground),
    ) {
        LinkLoadTopBar(
            title = "Download Manager",
            subtitle = "${queueItems.size} active, queued or needing attention",
        )

        Box(modifier = Modifier.fillMaxSize()) {
            if (queueItems.isEmpty()) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_empty_downloads),
                        contentDescription = "Empty queue",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(120.dp)
                            .clip(RoundedCornerShape(24.dp)),
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Your queue is clear",
                        style = MaterialTheme.typography.titleLarge,
                        color = LinkLoadTextPrimary,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Active authorized downloads, real transfer speed, and resume controls will appear here.",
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
                    items(queueItems, key = { it.id }) { item ->
                        QueueItemCard(
                            item = item,
                            onPause = { onPause(item.id) },
                            onResume = { onResume(item.id) },
                            onCancel = { onCancel(item.id) },
                            onRetry = { onRetry(item.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueItemCard(
    item: DownloadItem,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
) {
    val hasKnownTotal = item.fileSize > 0L
    val progress = if (hasKnownTotal) {
        (item.downloadedBytes.toFloat() / item.fileSize.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val percent = (progress * 100f).toInt()
    val tone = when (item.downloadStatus) {
        DownloadStatus.DOWNLOADING -> StatusTone.SUCCESS
        DownloadStatus.QUEUED -> StatusTone.INFO
        DownloadStatus.PAUSED -> StatusTone.WARNING
        DownloadStatus.FAILED -> StatusTone.ERROR
        else -> StatusTone.INFO
    }

    GlassCard(modifier = Modifier.testTag("queue_item_${item.id}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = item.fileName,
                style = MaterialTheme.typography.titleMedium,
                color = LinkLoadTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            StatusPill(item.downloadStatus.label, tone)
        }

        Spacer(Modifier.height(10.dp))
        if (item.downloadStatus == DownloadStatus.DOWNLOADING && !hasKnownTotal) {
            LinearProgressIndicator(
                color = LinkLoadAccent,
                trackColor = LinkLoadSurfaceHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
            )
        } else {
            LinearProgressIndicator(
                progress = { progress },
                color = if (item.downloadStatus == DownloadStatus.FAILED) LinkLoadError else LinkLoadAccent,
                trackColor = LinkLoadSurfaceHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = buildString {
                    append(FormatUtils.formatBytes(item.downloadedBytes))
                    if (hasKnownTotal) {
                        append(" / ${FormatUtils.formatBytes(item.fileSize)} ($percent%)")
                    }
                },
                style = MonoBodyStyle,
                color = LinkLoadTextSecondary,
            )
            if (item.downloadStatus == DownloadStatus.DOWNLOADING && item.speedBytesPerSec > 0L) {
                Text(
                    text = "${FormatUtils.formatSpeed(item.speedBytesPerSec)} • ${FormatUtils.formatEta(item.etaSeconds)}",
                    style = MonoBodyStyle,
                    color = LinkLoadAccent,
                )
            }
        }

        if (!item.errorMessage.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = item.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = if (item.downloadStatus == DownloadStatus.FAILED) LinkLoadError else LinkLoadTextMuted,
            )
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (item.downloadStatus) {
                DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> {
                    SecondaryOutlineButton(
                        text = stringResource(R.string.action_pause),
                        icon = Icons.Rounded.Pause,
                        onClick = onPause,
                        testTag = "pause_btn_${item.id}",
                        modifier = Modifier.weight(1f),
                    )
                }
                DownloadStatus.PAUSED -> {
                    SecondaryOutlineButton(
                        text = stringResource(R.string.action_resume),
                        icon = Icons.Rounded.PlayArrow,
                        onClick = onResume,
                        testTag = "resume_btn_${item.id}",
                        modifier = Modifier.weight(1f),
                    )
                }
                DownloadStatus.FAILED -> {
                    SecondaryOutlineButton(
                        text = stringResource(R.string.action_retry),
                        icon = Icons.Rounded.Refresh,
                        onClick = onRetry,
                        testTag = "retry_btn_${item.id}",
                        modifier = Modifier.weight(1f),
                    )
                }
                else -> {}
            }
            SecondaryOutlineButton(
                text = stringResource(R.string.action_cancel),
                icon = Icons.Rounded.Close,
                contentColor = LinkLoadError,
                onClick = onCancel,
                testTag = "cancel_btn_${item.id}",
                modifier = Modifier.weight(0.9f),
            )
        }
    }
}
