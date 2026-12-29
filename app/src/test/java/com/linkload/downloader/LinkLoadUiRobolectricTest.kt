package com.linkload.downloader

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.linkload.downloader.domain.model.AnalysisStatus
import com.linkload.downloader.domain.model.AppSettings
import com.linkload.downloader.domain.model.ExportGuideStep
import com.linkload.downloader.domain.model.LinkAnalysisResult
import com.linkload.downloader.domain.model.MediaMetadata
import com.linkload.downloader.domain.model.MediaType
import com.linkload.downloader.domain.model.PlatformType
import com.linkload.downloader.domain.model.QualityOption
import com.linkload.downloader.ui.AnalysisUiState
import com.linkload.downloader.ui.analysis.AnalysisScreen
import com.linkload.downloader.ui.home.HomeScreen
import com.linkload.downloader.ui.quality.QualityScreen
import com.linkload.downloader.ui.queue.QueueScreen
import com.linkload.downloader.ui.settings.SettingsScreen
import com.linkload.downloader.ui.theme.LinkLoadTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LinkLoadUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun homeScreen_rendersBrandAndAcceptsUrlInput() {
        var typed = ""
        var analysed = false
        composeRule.setContent {
            LinkLoadTheme {
                HomeScreen(
                    urlInput = typed,
                    sharedUrlChoices = emptyList(),
                    downloads = emptyList(),
                    onUrlChange = { typed = it },
                    onClearUrl = { typed = "" },
                    onAnalyseClick = { analysed = true },
                    onSelectSharedUrl = {},
                    onDismissSharedChoices = {},
                    onOpenDownloads = {},
                    onOpenQueue = {},
                    onImportOwnedMedia = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("LinkLoad").assertIsDisplayed()
        composeRule.onNodeWithText("Paste. Choose Quality. Download.").assertIsDisplayed()
        composeRule.onNodeWithTag("url_input_field").performTextInput("https://cdn.example.org/video.mp4")
        assertTrue(typed.contains("video.mp4"))
    }

    @Test
    fun analysisScreen_showsCompliantYouTubeMessage() {
        val result = LinkAnalysisResult(
            originalUrl = "https://www.youtube.com/watch?v=test123",
            normalizedUrl = "https://www.youtube.com/watch?v=test123",
            domain = "www.youtube.com",
            platform = PlatformType.YOUTUBE,
            status = AnalysisStatus.PLATFORM_OFFICIAL_DOWNLOAD_REQUIRED,
            statusMessage = "YouTube restricts third-party video downloads. Open YouTube or use its official download process for your own uploaded videos.",
            canDownloadDirectly = false,
            canImportOwnedMedia = true,
            metadata = MediaMetadata(title = "YouTube Video", contentSubtype = "Video", mediaType = MediaType.VIDEO),
            officialExportTitle = "YouTube Studio & Google Takeout",
            officialExportSteps = listOf(ExportGuideStep(1, "Single uploaded video", "Use YouTube Studio.")),
        )
        composeRule.setContent {
            LinkLoadTheme {
                AnalysisScreen(
                    state = AnalysisUiState.Ready(result),
                    onBack = {},
                    onRetry = {},
                    onChooseQuality = {},
                    onImportOwnedMedia = { _, _ -> },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("import_owned_media_button"))
        composeRule.onNodeWithTag("import_owned_media_button").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("YouTube Studio & Google Takeout"))
        composeRule.onNodeWithText("YouTube Studio & Google Takeout").assertIsDisplayed()
    }

    @Test
    fun qualityScreen_displaysHonestNoteAndTriggersDownload() {
        val opt = QualityOption(
            id = "original",
            label = "Original (Full HD — 1080p)",
            resolutionLabel = "1080p (1920×1080)",
            width = 1920,
            height = 1080,
            mimeType = "video/mp4",
            container = "MP4",
            fileSizeBytes = 10_000_000L,
            isOriginal = true,
            downloadUrl = "https://cdn.example.org/clip.mp4",
        )
        val result = LinkAnalysisResult(
            originalUrl = opt.downloadUrl,
            normalizedUrl = opt.downloadUrl,
            platform = PlatformType.DIRECT_MEDIA,
            status = AnalysisStatus.AUTHORIZED_MEDIA_SOURCE,
            statusMessage = "Authorized media source detected.",
            canDownloadDirectly = true,
            availableQualities = listOf(opt),
            highestQualityNote = "4K is not available from this source. Highest available quality: 1080p.",
        )
        var started = false
        composeRule.setContent {
            LinkLoadTheme {
                QualityScreen(
                    result = result,
                    selectedQuality = opt,
                    onSelectQuality = {},
                    onStartDownload = { started = true },
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("4K is not available from this source. Highest available quality: 1080p.").assertIsDisplayed()
        composeRule.onNodeWithTag("start_download_button").performClick()
        assertTrue(started)
    }

    @Test
    fun queueAndSettings_renderCleanly() {
        composeRule.setContent {
            LinkLoadTheme {
                QueueScreen(
                    downloads = emptyList(),
                    onPause = {},
                    onResume = {},
                    onCancel = {},
                    onRetry = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Your queue is clear").assertIsDisplayed()
    }

    @Test
    fun settingsScreen_rendersCoreOptions() {
        composeRule.setContent {
            LinkLoadTheme {
                SettingsScreen(
                    settings = AppSettings(),
                    availableStorageBytes = 5_000_000_000L,
                    onPreferredQualityChange = {},
                    onWifiOnlyChange = {},
                    onDownloadLocationChange = {},
                    onSimultaneousDownloadsChange = {},
                    onNotificationsEnabledChange = {},
                    onAutoFileNamingChange = {},
                    onClearHistory = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Default quality").assertIsDisplayed()
        composeRule.onNodeWithText("Wi-Fi only").assertIsDisplayed()
    }
}
