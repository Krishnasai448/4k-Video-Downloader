package com.linkload.downloader

import android.app.Application
import com.linkload.downloader.service.NotificationHelper

class LinkLoadApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationHelper.createChannels(this)
    }
}
