package com.mediaflow.core.utils

import android.content.Intent
import android.net.Uri

fun handleIntentUrl(intent: Intent): String? {
    val action = intent.action
    val type = intent.type

    if (Intent.ACTION_SEND == action && "text/plain" == type) {
        val url = intent.getStringExtra(Intent.EXTRA_TEXT)
        return validateUrl(url)
    }

    if (Intent.ACTION_SEND_MULTIPLE == action && "text/plain" == type) {
        val urls = intent.getStringArrayListExtra(Intent.EXTRA_TEXT)
        return urls?.firstOrNull()?.let { validateUrl(it) }
    }

    if (Intent.ACTION_VIEW == action) {
        val uri: Uri? = intent.data
        return uri?.toString()?.let { validateUrl(it) }
    }

    return null
}

private fun validateUrl(input: String?): String? {
    input?.trim()?.let { trimmed ->
        if (trimmed.isNotEmpty() && (trimmed.startsWith("http://") || trimmed.startsWith("https://"))) {
            return trimmed
        }
    }
    return null
}

fun formatFileSize(bytes: Long): String {
    return when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> String.format("%.1f KB", bytes / 1024.0)
        bytes < 1024 * 1024 * 1024 -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
        else -> String.format("%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    }
}

fun formatDuration(seconds: Long): String {
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val secs = seconds % 60
    return if (hours > 0) {
        String.format("%02d:%02d:%02d", hours, minutes, secs)
    } else {
        String.format("%02d:%02d", minutes, secs)
    }
}

fun formatSpeed(bytesPerSecond: Long): String {
    return "${formatFileSize(bytesPerSecond)}/s"
}

fun formatEta(seconds: Long): String {
    return formatDuration(seconds)
}