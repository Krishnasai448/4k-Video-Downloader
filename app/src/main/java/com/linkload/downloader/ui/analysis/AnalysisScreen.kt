package com.linkload.downloader.ui.analysis

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.linkload.downloader.domain.model.AnalysisStatus
import com.linkload.downloader.domain.model.LinkAnalysisResult
import com.linkload.downloader.domain.model.MediaType
import com.linkload.downloader.domain.model.PlatformType
import com.linkload.downloader.ui.AnalysisUiState
import com.linkload.downloader.ui.components.GlassCard
import com.linkload.downloader.ui.components.LinkLoadTopBar
import com.linkload.downloader.ui.components.PlatformIconBadge
import com.linkload.downloader.ui.components.PrimaryGradientButton
import com.linkload.downloader.ui.components.SecondaryOutlineButton
import com.linkload.downloader.ui.components.StatusPill
import com.linkload.downloader.ui.components.StatusTone
import com.linkload.downloader.ui.theme.LinkLoadAccent
import com.linkload.downloader.ui.theme.LinkLoadBackground
import com.linkload.downloader.ui.theme.LinkLoadSuccess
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

/**
 * Combines Screen 2 (Link Analysis) and Screen 3 (Media Preview) with transparent,
 * legally compliant platform status reporting and honest metadata display.
 */
@Composable
fun AnalysisScreen(
    state: AnalysisUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onChooseQuality: () -> Unit,
    onImportOwnedMedia: (PlatformType, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LinkLoadBackground),
    ) {
        LinkLoadTopBar(
            title = "Link Analysis",
            subtitle = "Media inspection & permissions",
            onBack = onBack,
        )

        Box(modifier = Modifier.fillMaxSize()) {
            when (state) {
                is AnalysisUiState.Idle -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Paste a link on Home to inspect it.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = LinkLoadTextSecondary,
                        )
                    }
                }
                is AnalysisUiState.Loading -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator(color = LinkLoadAccent)
                        Spacer(Modifier.height(18.dp))
                        Text(
                            text = state.preliminary.statusMessage,
                            style = MaterialTheme.typography.titleMedium,
                            color = LinkLoadTextPrimary,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = state.url,
                            style = MonoBodyStyle,
                            color = LinkLoadTextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                is AnalysisUiState.Ready -> {
                    val result = state.result
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 680.dp)
                            .align(Alignment.TopCenter),
                        contentPadding = PaddingValues(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // Status & Platform header card
                        item {
                            val (tone, platformColor, platformIcon) = styleFor(result)
                            GlassCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    PlatformIconBadge(
                                        label = result.platform.displayName,
                                        tint = platformColor,
                                        icon = platformIcon,
                                    )
                                    StatusPill(
                                        label = shortStatus(result.status),
                                        tone = tone,
                                    )
                                }
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    text = result.status.label,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = LinkLoadTextPrimary,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = result.statusMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = LinkLoadTextSecondary,
                                )
                                if (result.httpStatusCode != null) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "HTTP ${result.httpStatusCode} • Domain: ${result.domain ?: "unknown"}",
                                        style = MonoBodyStyle,
                                        color = LinkLoadTextMuted,
                                    )
                                }
                            }
                        }

                        // Media preview card (never fabricates missing thumbnails/titles/resolution)
                        item {
                            MediaPreviewCard(result = result)
                        }

                        // Primary actions
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (result.canDownloadDirectly) {
                                    PrimaryGradientButton(
                                        text = "Choose Quality & Download",
                                        icon = Icons.Rounded.HighQuality,
                                        testTag = "choose_quality_button",
                                        onClick = onChooseQuality,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                } else if (result.canImportOwnedMedia) {
                                    PrimaryGradientButton(
                                        text = stringResource(R.string.action_import_media),
                                        icon = Icons.Rounded.VideoLibrary,
                                        testTag = "import_owned_media_button",
                                        onClick = { onImportOwnedMedia(result.platform, result.originalUrl) },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    val openTarget = result.normalizedUrl
                                    if (!openTarget.isNullOrBlank()) {
                                        SecondaryOutlineButton(
                                            text = stringResource(R.string.action_open_original),
                                            icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                            testTag = "open_original_button",
                                            onClick = {
                                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(openTarget))
                                                runCatching { context.startActivity(intent) }
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                        SecondaryOutlineButton(
                                            text = stringResource(R.string.action_share_link),
                                            icon = Icons.Rounded.Share,
                                            testTag = "share_link_button",
                                            onClick = {
                                                val send = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_TEXT, openTarget)
                                                }
                                                runCatching {
                                                    context.startActivity(Intent.createChooser(send, "Share link"))
                                                }
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }

                                if (result.status == AnalysisStatus.NETWORK_ERROR) {
                                    SecondaryOutlineButton(
                                        text = "Retry Check",
                                        icon = Icons.Rounded.Refresh,
                                        testTag = "retry_analysis_button",
                                        onClick = onRetry,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }

                        // Official Creator-Export Guide for social platforms
                        if (result.officialExportSteps.isNotEmpty()) {
                            item {
                                GlassCard(
                                    containerColor = LinkLoadSurfaceHigh,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Info,
                                            contentDescription = null,
                                            tint = LinkLoadAccent,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Text(
                                            text = result.officialExportTitle ?: "Official Export Guide",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = LinkLoadTextPrimary,
                                        )
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        result.officialExportSteps.forEach { step ->
                                            Row(verticalAlignment = Alignment.Top) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(24.dp)
                                                        .clip(CircleShape)
                                                        .background(LinkLoadAccent.copy(alpha = 0.2f)),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text(
                                                        text = "${step.stepNumber}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = LinkLoadAccent,
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                }
                                                Spacer(Modifier.width(10.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = step.title,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = LinkLoadTextPrimary,
                                                    )
                                                    Text(
                                                        text = step.detail,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = LinkLoadTextSecondary,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (!result.officialExportUrl.isNullOrBlank()) {
                                        Spacer(Modifier.height(12.dp))
                                        SecondaryOutlineButton(
                                            text = "Open Official Download Page",
                                            icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                            onClick = {
                                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(result.officialExportUrl))
                                                runCatching { context.startActivity(intent) }
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaPreviewCard(result: LinkAnalysisResult) {
    val meta = result.metadata
    GlassCard {
        Text(
            text = "Media preview",
            style = MaterialTheme.typography.titleSmall,
            color = LinkLoadTextSecondary,
        )
        Spacer(Modifier.height(10.dp))

        // Show actual direct image preview ONLY when it's a verified direct image URL
        if (result.canDownloadDirectly && meta.mediaType == MediaType.IMAGE && !meta.resolvedUrl.isNullOrBlank()) {
            AsyncImage(
                model = meta.resolvedUrl,
                contentDescription = meta.title ?: "Image preview",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(LinkLoadSurfaceHigh),
            )
            Spacer(Modifier.height(12.dp))
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(LinkLoadSurfaceHigh)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = when (meta.mediaType) {
                        MediaType.VIDEO -> Icons.Rounded.SmartDisplay
                        MediaType.IMAGE -> Icons.Rounded.Image
                        MediaType.AUDIO -> Icons.Rounded.Audiotrack
                        MediaType.UNKNOWN -> Icons.Rounded.Public
                    },
                    contentDescription = null,
                    tint = LinkLoadAccent,
                    modifier = Modifier.size(30.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = meta.title ?: result.domain ?: "Unverified link",
                        style = MaterialTheme.typography.titleMedium,
                        color = LinkLoadTextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildString {
                            append(result.platform.displayName)
                            if (!meta.contentSubtype.isNullOrBlank()) append(" • ${meta.contentSubtype}")
                            else append(" • ${meta.mediaType.displayName}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = LinkLoadTextSecondary,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        MetaRow("Source URL", result.normalizedUrl ?: result.originalUrl, mono = true)
        if (!meta.mimeType.isNullOrBlank()) MetaRow("MIME Type", meta.mimeType, mono = true)
        if (meta.contentLengthBytes != null && meta.contentLengthBytes > 0L) {
            MetaRow("File Size", FormatUtils.formatBytes(meta.contentLengthBytes))
        }
        val resText = FormatUtils.formatResolution(meta.resolutionWidth, meta.resolutionHeight)
        if (resText != null) MetaRow("Source Resolution", resText)
        if (meta.durationMs != null && meta.durationMs > 0L) {
            MetaRow("Duration", FormatUtils.formatDuration(meta.durationMs))
        }
        if (result.canDownloadDirectly) {
            MetaRow(
                "Resume Support",
                if (meta.supportsByteRanges) "Yes (HTTP Range)" else "Single stream only",
            )
        }
    }
}

@Composable
private fun MetaRow(label: String, value: String, mono: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = LinkLoadTextMuted,
            modifier = Modifier.width(120.dp),
        )
        Text(
            text = value,
            style = if (mono) MonoBodyStyle else MaterialTheme.typography.bodySmall,
            color = LinkLoadTextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun styleFor(result: LinkAnalysisResult): Triple<StatusTone, androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.vector.ImageVector> {
    val color = when (result.platform) {
        PlatformType.INSTAGRAM -> PlatformInstagram
        PlatformType.FACEBOOK -> PlatformFacebook
        PlatformType.X_TWITTER -> PlatformX
        PlatformType.YOUTUBE -> PlatformYouTube
        PlatformType.DIRECT_MEDIA -> PlatformDirect
        else -> LinkLoadAccent
    }
    val icon = when (result.platform) {
        PlatformType.DIRECT_MEDIA -> Icons.Rounded.Download
        PlatformType.YOUTUBE -> Icons.Rounded.SmartDisplay
        else -> Icons.Rounded.Public
    }
    val tone = when (result.status) {
        AnalysisStatus.AUTHORIZED_MEDIA_SOURCE,
        AnalysisStatus.DIRECT_MEDIA_DOWNLOADABLE,
        -> StatusTone.SUCCESS
        AnalysisStatus.PLATFORM_PREVIEW_AVAILABLE -> StatusTone.INFO
        AnalysisStatus.PLATFORM_OFFICIAL_DOWNLOAD_REQUIRED,
        AnalysisStatus.PRIVATE_OR_RESTRICTED,
        AnalysisStatus.DOWNLOAD_PERMISSION_UNAVAILABLE,
        -> StatusTone.WARNING
        AnalysisStatus.INVALID_URL,
        AnalysisStatus.UNSUPPORTED_URL,
        AnalysisStatus.NETWORK_ERROR,
        -> StatusTone.ERROR
    }
    return Triple(tone, color, icon)
}

private fun shortStatus(status: AnalysisStatus): String = when (status) {
    AnalysisStatus.AUTHORIZED_MEDIA_SOURCE -> "Downloadable"
    AnalysisStatus.DIRECT_MEDIA_DOWNLOADABLE -> "Direct Media"
    AnalysisStatus.PLATFORM_PREVIEW_AVAILABLE -> "Checking"
    AnalysisStatus.PLATFORM_OFFICIAL_DOWNLOAD_REQUIRED -> "Official Export"
    AnalysisStatus.PRIVATE_OR_RESTRICTED -> "Restricted"
    AnalysisStatus.DOWNLOAD_PERMISSION_UNAVAILABLE -> "Not Permitted"
    AnalysisStatus.UNSUPPORTED_URL -> "Unsupported"
    AnalysisStatus.INVALID_URL -> "Invalid URL"
    AnalysisStatus.NETWORK_ERROR -> "Error"
}
