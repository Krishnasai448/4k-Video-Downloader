package com.linkload.downloader.ui.quality

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.linkload.downloader.domain.model.LinkAnalysisResult
import com.linkload.downloader.domain.model.QualityOption
import com.linkload.downloader.ui.components.GlassCard
import com.linkload.downloader.ui.components.LinkLoadTopBar
import com.linkload.downloader.ui.components.PrimaryGradientButton
import com.linkload.downloader.ui.components.StatusPill
import com.linkload.downloader.ui.components.StatusTone
import com.linkload.downloader.ui.theme.LinkLoadAccent
import com.linkload.downloader.ui.theme.LinkLoadAccentContainer
import com.linkload.downloader.ui.theme.LinkLoadBackground
import com.linkload.downloader.ui.theme.LinkLoadBorder
import com.linkload.downloader.ui.theme.LinkLoadSuccess
import com.linkload.downloader.ui.theme.LinkLoadSurface
import com.linkload.downloader.ui.theme.LinkLoadSurfaceHigh
import com.linkload.downloader.ui.theme.LinkLoadTextMuted
import com.linkload.downloader.ui.theme.LinkLoadTextPrimary
import com.linkload.downloader.ui.theme.LinkLoadTextSecondary
import com.linkload.downloader.ui.theme.MonoBodyStyle
import com.linkload.downloader.util.FormatUtils

@Composable
fun QualityScreen(
    result: LinkAnalysisResult?,
    selectedQuality: QualityOption?,
    onSelectQuality: (QualityOption) -> Unit,
    onStartDownload: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LinkLoadBackground),
    ) {
        LinkLoadTopBar(
            title = "Select Quality",
            subtitle = "Verified options from source",
            onBack = onBack,
        )

        if (result == null || result.availableQualities.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "No verified downloadable quality options are available for this source.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = LinkLoadTextSecondary,
                )
            }
            return
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.CenterHorizontally),
        ) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    GlassCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = null,
                                tint = LinkLoadSuccess,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = result.metadata.suggestedFileName ?: result.metadata.title ?: "Media file",
                                style = MaterialTheme.typography.titleMedium,
                                color = LinkLoadTextPrimary,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Original bytes are preserved directly without re-encoding or upscaling.",
                            style = MaterialTheme.typography.bodySmall,
                            color = LinkLoadTextSecondary,
                        )
                    }
                }

                if (!result.highestQualityNote.isNullOrBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = LinkLoadSurfaceHigh,
                            border = BorderStroke(1.dp, LinkLoadBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = LinkLoadAccent,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = result.highestQualityNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LinkLoadTextSecondary,
                                )
                            }
                        }
                    }
                }

                items(result.availableQualities, key = { it.id }) { option ->
                    val isSelected = selectedQuality?.id == option.id
                    Surface(
                        onClick = { onSelectQuality(option) },
                        shape = RoundedCornerShape(18.dp),
                        color = if (isSelected) LinkLoadAccentContainer else LinkLoadSurface,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) LinkLoadAccent else LinkLoadBorder,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quality_option_${option.id}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = if (isSelected) "Selected" else "Not selected",
                                tint = if (isSelected) LinkLoadAccent else LinkLoadTextMuted,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = LinkLoadTextPrimary,
                                    )
                                    if (option.isOriginal) {
                                        StatusPill("Best", StatusTone.SUCCESS)
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = buildString {
                                        append(option.resolutionLabel)
                                        if (!option.container.isNullOrBlank()) append(" • ${option.container}")
                                        if (!option.codec.isNullOrBlank()) append(" • ${option.codec}")
                                    },
                                    style = MonoBodyStyle,
                                    color = LinkLoadTextSecondary,
                                )
                                if (option.fileSizeBytes != null && option.fileSizeBytes > 0L) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "Size: ${FormatUtils.formatBytes(option.fileSizeBytes)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = LinkLoadTextMuted,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
            ) {
                PrimaryGradientButton(
                    text = stringResource(R.string.action_download),
                    icon = Icons.Rounded.Download,
                    enabled = selectedQuality != null,
                    testTag = "start_download_button",
                    onClick = onStartDownload,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
