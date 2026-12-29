package com.linkload.downloader

import android.content.Context
import com.linkload.downloader.data.database.LinkLoadDatabase
import com.linkload.downloader.data.preferences.SettingsPreferences
import com.linkload.downloader.data.repository.DownloadRepository
import com.linkload.downloader.domain.usecase.AnalyzeLinkUseCase
import com.linkload.downloader.downloader.engine.DirectMediaDownloader
import com.linkload.downloader.downloader.network.HttpClientFactory
import com.linkload.downloader.downloader.network.NetworkStatusHelper
import com.linkload.downloader.downloader.queue.DownloadQueueManager
import com.linkload.downloader.downloader.storage.MediaStorageManager
import okhttp3.OkHttpClient

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val httpClient: OkHttpClient = HttpClientFactory.create()
    val database: LinkLoadDatabase = LinkLoadDatabase.getInstance(appContext)
    val downloadRepository: DownloadRepository = DownloadRepository(database.downloadDao())
    val settingsPreferences: SettingsPreferences = SettingsPreferences(appContext)
    val storageManager: MediaStorageManager = MediaStorageManager(appContext)
    val networkHelper: NetworkStatusHelper = NetworkStatusHelper(appContext)
    val analyzeLinkUseCase: AnalyzeLinkUseCase = AnalyzeLinkUseCase(httpClient = httpClient)
    val directMediaDownloader: DirectMediaDownloader = DirectMediaDownloader(
        httpClient = httpClient,
        freeSpaceChecker = { requiredBytes -> storageManager.hasSufficientSpace(requiredBytes) },
    )
    val downloadQueueManager: DownloadQueueManager = DownloadQueueManager(
        context = appContext,
        repository = downloadRepository,
        settings = settingsPreferences,
        downloader = directMediaDownloader,
        storageManager = storageManager,
        networkHelper = networkHelper,
    )
}
