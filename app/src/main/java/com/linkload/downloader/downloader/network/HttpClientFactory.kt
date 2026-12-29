package com.linkload.downloader.downloader.network

import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

object HttpClientFactory {
    fun create(
        connectTimeoutSeconds: Long = 20L,
        readTimeoutSeconds: Long = 30L,
        writeTimeoutSeconds: Long = 30L,
    ): OkHttpClient {
        return OkHttpClient.Builder()
            .connectTimeout(connectTimeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(readTimeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(writeTimeoutSeconds, TimeUnit.SECONDS)
            // Redirects are handled manually so every hop is validated for SSRF & scheme safety.
            .followRedirects(false)
            .followSslRedirects(false)
            .retryOnConnectionFailure(true)
            .build()
    }
}
