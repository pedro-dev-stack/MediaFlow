package com.mediaflow.domain.model

data class AppSettings(
    val downloadDirectory: String = "",
    val maxConcurrentDownloads: Int = 2,
    val defaultFormat: String = "bestaudio",
    val theme: String = "dark",
    val notificationsEnabled: Boolean = true,
    val cobaltApiUrl: String = "https://api.cobalt.tools/",
    val cobaltApiKey: String = ""
)
