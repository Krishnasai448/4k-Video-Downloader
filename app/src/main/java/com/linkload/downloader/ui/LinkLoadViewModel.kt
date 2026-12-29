package com.linkload.downloader.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.linkload.downloader.LinkLoadApplication
import com.linkload.downloader.domain.model.AppSettings
import com.linkload.downloader.domain.model.DownloadItem
import com.linkload.downloader.domain.model.DownloadStatus
import com.linkload.downloader.domain.model.LinkAnalysisResult
import com.linkload.downloader.domain.model.MediaType
import com.linkload.downloader.domain.model.PlatformType
import com.linkload.downloader.domain.model.QualityOption
import com.linkload.downloader.domain.model.QualityPreference
import com.linkload.downloader.downloader.queue.EnqueueResult
import com.linkload.downloader.downloader.queue.TransferTelemetry
import com.linkload.downloader.util.FormatUtils
import com.linkload.downloader.util.MediaTypeResolver
import com.linkload.downloader.util.UrlSecurityValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed class AnalysisUiState {
    data object Idle : AnalysisUiState()
    data class Loading(val url: String, val preliminary: LinkAnalysisResult) : AnalysisUiState()
    data class Ready(val result: LinkAnalysisResult) : AnalysisUiState()
}

data class DuplicatePromptState(
    val sourceUrl: String,
    val fileName: String,
    val quality: QualityOption,
    val mediaType: MediaType,
    val supportsRange: Boolean,
    val eTag: String?,
    val existing: DownloadItem,
    val isActive: Boolean,
)

sealed class UiEvent {
    data class Snackbar(val message: String) : UiEvent()
    data object NavigateToAnalysis : UiEvent()
    data object NavigateToQueue : UiEvent()
}

class LinkLoadViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as LinkLoadApplication).container
    private val repository = container.downloadRepository
    private val prefs = container.settingsPreferences
    private val analyzeUseCase = container.analyzeLinkUseCase
    private val queueManager = container.downloadQueueManager
    private val storageManager = container.storageManager

    private val _urlInput = MutableStateFlow("")
    val urlInput: StateFlow<String> = _urlInput.asStateFlow()

    private val _sharedUrlChoices = MutableStateFlow<List<String>>(emptyList())
    val sharedUrlChoices: StateFlow<List<String>> = _sharedUrlChoices.asStateFlow()

    private val _analysisState = MutableStateFlow<AnalysisUiState>(AnalysisUiState.Idle)
    val analysisState: StateFlow<AnalysisUiState> = _analysisState.asStateFlow()

    private val _selectedQuality = MutableStateFlow<QualityOption?>(null)
    val selectedQuality: StateFlow<QualityOption?> = _selectedQuality.asStateFlow()

    private val _duplicatePrompt = MutableStateFlow<DuplicatePromptState?>(null)
    val duplicatePrompt: StateFlow<DuplicatePromptState?> = _duplicatePrompt.asStateFlow()

    private val _uiEvents = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val uiEvents: SharedFlow<UiEvent> = _uiEvents.asSharedFlow()

    val settings: StateFlow<AppSettings> = prefs.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppSettings(),
    )

    val activeTransfers: StateFlow<Map<Long, TransferTelemetry>> = queueManager.activeTransfers

    val downloads: StateFlow<List<DownloadItem>> = combine(
        repository.allDownloads,
        queueManager.activeTransfers,
    ) { items, telemetryMap ->
        items.map { item ->
            val live = telemetryMap[item.id]
            if (live != null) {
                item.copy(
                    downloadedBytes = live.downloadedBytes,
                    fileSize = if (live.totalBytes > 0L) live.totalBytes else item.fileSize,
                    speedBytesPerSec = live.speedBytesPerSec,
                    etaSeconds = live.etaSeconds,
                )
            } else {
                item
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val availableStorageBytes: StateFlow<Long> = MutableStateFlow(storageManager.availableSpaceBytes())

    fun onUrlInputChange(newValue: String) {
        _urlInput.value = newValue
    }

    fun clearUrlInput() {
        _urlInput.value = ""
        _sharedUrlChoices.value = emptyList()
    }

    fun handleIncomingSharedText(text: String?) {
        val urls = FormatUtils.extractUrlsFromText(text)
        if (urls.isEmpty()) {
            if (!text.isNullOrBlank()) {
                _urlInput.value = text.trim()
            }
            return
        }
        if (urls.size == 1) {
            _urlInput.value = urls.first()
            _sharedUrlChoices.value = emptyList()
            analyzeCurrentUrl()
        } else {
            _sharedUrlChoices.value = urls
            _urlInput.value = urls.first()
        }
    }

    fun selectSharedUrl(url: String) {
        _urlInput.value = url
        _sharedUrlChoices.value = emptyList()
        analyzeCurrentUrl()
    }

    fun dismissSharedUrlChoices() {
        _sharedUrlChoices.value = emptyList()
    }

    fun analyzeCurrentUrl() {
        val raw = _urlInput.value.trim()
        if (raw.isEmpty()) {
            _uiEvents.tryEmit(UiEvent.Snackbar("Paste or enter a URL first."))
            return
        }
        val preliminary = analyzeUseCase.classifyLocally(raw)
        _analysisState.value = AnalysisUiState.Loading(raw, preliminary)
        _selectedQuality.value = null
        _uiEvents.tryEmit(UiEvent.NavigateToAnalysis)

        viewModelScope.launch {
            val result = analyzeUseCase.execute(raw)
            _analysisState.value = AnalysisUiState.Ready(result)
            _selectedQuality.value = result.availableQualities.firstOrNull()
        }
    }

    fun selectQuality(option: QualityOption) {
        _selectedQuality.value = option
    }

    fun startSelectedDownload(allowDuplicate: Boolean = false) {
        val ready = (_analysisState.value as? AnalysisUiState.Ready)?.result ?: return
        val quality = _selectedQuality.value ?: ready.availableQualities.firstOrNull() ?: return
        if (!ready.canDownloadDirectly) {
            _uiEvents.tryEmit(UiEvent.Snackbar("This source does not provide an authorized direct download."))
            return
        }
        val fileName = ready.metadata.suggestedFileName
            ?: UrlSecurityValidator.sanitizeFileName(ready.metadata.title, "linkload_media")

        viewModelScope.launch {
            val outcome = queueManager.enqueueDownload(
                sourceUrl = quality.downloadUrl,
                fileName = fileName,
                quality = quality,
                mediaType = ready.metadata.mediaType,
                supportsRange = ready.metadata.supportsByteRanges,
                eTag = ready.metadata.eTag,
                allowDuplicate = allowDuplicate,
            )
            when (outcome) {
                is EnqueueResult.Enqueued -> {
                    _duplicatePrompt.value = null
                    _uiEvents.tryEmit(UiEvent.Snackbar("Added $fileName to download queue."))
                    _uiEvents.tryEmit(UiEvent.NavigateToQueue)
                }
                is EnqueueResult.DuplicateActive -> {
                    _duplicatePrompt.value = DuplicatePromptState(
                        sourceUrl = quality.downloadUrl,
                        fileName = fileName,
                        quality = quality,
                        mediaType = ready.metadata.mediaType,
                        supportsRange = ready.metadata.supportsByteRanges,
                        eTag = ready.metadata.eTag,
                        existing = outcome.existing,
                        isActive = true,
                    )
                }
                is EnqueueResult.DuplicateCompleted -> {
                    _duplicatePrompt.value = DuplicatePromptState(
                        sourceUrl = quality.downloadUrl,
                        fileName = fileName,
                        quality = quality,
                        mediaType = ready.metadata.mediaType,
                        supportsRange = ready.metadata.supportsByteRanges,
                        eTag = ready.metadata.eTag,
                        existing = outcome.existing,
                        isActive = false,
                    )
                }
                is EnqueueResult.Blocked -> {
                    _uiEvents.tryEmit(UiEvent.Snackbar(outcome.reason))
                }
            }
        }
    }

    fun confirmDuplicateDownload() {
        val prompt = _duplicatePrompt.value ?: return
        _duplicatePrompt.value = null
        viewModelScope.launch {
            val outcome = queueManager.enqueueDownload(
                sourceUrl = prompt.sourceUrl,
                fileName = prompt.fileName,
                quality = prompt.quality,
                mediaType = prompt.mediaType,
                supportsRange = prompt.supportsRange,
                eTag = prompt.eTag,
                allowDuplicate = true,
            )
            if (outcome is EnqueueResult.Enqueued) {
                _uiEvents.tryEmit(UiEvent.Snackbar("Downloading another copy of ${prompt.fileName}."))
                _uiEvents.tryEmit(UiEvent.NavigateToQueue)
            }
        }
    }

    fun dismissDuplicatePrompt() {
        _duplicatePrompt.value = null
    }

    /**
     * Imports user-owned media picked via Android Photo Picker / SAF (OpenDocument)
     * with zero broad storage permissions.
     */
    fun importOwnedMediaUri(uri: Uri, sourcePlatform: PlatformType = PlatformType.IMPORTED, originUrl: String = "") {
        viewModelScope.launch {
            try {
                val app = getApplication<Application>()
                val resolver = app.contentResolver
                try {
                    resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (_: SecurityException) {
                    // Photo Picker URIs may be read-only without persistable flag; handle gracefully
                }

                val mime = resolver.getType(uri) ?: "application/octet-stream"
                var displayName = "imported_media"
                var size = -1L
                resolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
                    }
                }
                val safeName = UrlSecurityValidator.sanitizeFileName(displayName, "imported_media")
                val resolved = MediaTypeResolver.resolve(mime, safeName)
                val mediaType = resolved?.mediaType ?: when {
                    mime.startsWith("video/") -> MediaType.VIDEO
                    mime.startsWith("image/") -> MediaType.IMAGE
                    mime.startsWith("audio/") -> MediaType.AUDIO
                    else -> MediaType.UNKNOWN
                }

                val (w, h) = withContext(Dispatchers.IO) {
                    storageManager.probeUriDimensions(uri, mediaType)
                }

                repository.createDownload(
                    DownloadItem(
                        sourceUrl = originUrl.ifBlank { uri.toString() },
                        sourcePlatform = sourcePlatform,
                        fileName = safeName,
                        fileUri = uri.toString(),
                        filePath = "Imported via System Picker",
                        mimeType = mime,
                        mediaType = mediaType,
                        fileSize = size,
                        downloadedBytes = size.coerceAtLeast(0L),
                        resolutionWidth = w,
                        resolutionHeight = h,
                        downloadStatus = DownloadStatus.COMPLETED,
                        completedAt = System.currentTimeMillis(),
                    ),
                )
                _uiEvents.tryEmit(UiEvent.Snackbar("Imported '$safeName' into your Downloads."))
            } catch (e: Exception) {
                _uiEvents.tryEmit(UiEvent.Snackbar("Could not import media: ${e.message ?: "Unknown error"}"))
            }
        }
    }

    fun pauseDownload(id: Long) = queueManager.pauseDownload(id)
    fun resumeDownload(id: Long) = queueManager.resumeDownload(id)
    fun cancelDownload(id: Long) = queueManager.cancelDownload(id)
    fun retryDownload(id: Long) = queueManager.retryDownload(id)

    fun renameDownload(item: DownloadItem, newNameInput: String) {
        val ext = item.fileName.substringAfterLast('.', missingDelimiterValue = "")
        val sanitized = UrlSecurityValidator.sanitizeFileName(
            rawName = newNameInput,
            fallbackBase = "linkload_media",
            extension = ext.takeIf { it.isNotBlank() },
        )
        viewModelScope.launch {
            repository.rename(item.id, sanitized)
            _uiEvents.tryEmit(UiEvent.Snackbar("Renamed to $sanitized"))
        }
    }

    fun deleteDownload(item: DownloadItem, deleteFileFromDevice: Boolean) {
        queueManager.deleteItem(item, deleteFile = deleteFileFromDevice)
        _uiEvents.tryEmit(UiEvent.Snackbar("Removed '${item.fileName}'."))
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            _uiEvents.tryEmit(UiEvent.Snackbar("Download history cleared."))
        }
    }

    // Settings updates
    fun setPreferredQuality(quality: QualityPreference) {
        viewModelScope.launch { prefs.setPreferredQuality(quality) }
    }

    fun setWifiOnly(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setWifiOnly(enabled)
            if (!enabled) queueManager.kickQueue()
        }
    }

    fun setDownloadLocation(location: String) {
        viewModelScope.launch { prefs.setDownloadLocation(location) }
    }

    fun setSimultaneousDownloads(count: Int) {
        viewModelScope.launch {
            prefs.setSimultaneousDownloads(count)
            queueManager.kickQueue()
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setNotificationsEnabled(enabled) }
    }

    fun setAutoFileNaming(enabled: Boolean) {
        viewModelScope.launch { prefs.setAutoFileNaming(enabled) }
    }
}
