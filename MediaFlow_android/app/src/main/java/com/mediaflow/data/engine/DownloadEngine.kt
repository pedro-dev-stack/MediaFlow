package com.mediaflow.data.engine

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File

data class DownloadProgress(
    val progress: Int,
    val speed: String,
    val downloadedBytes: Long,
    val totalBytes: Long
)

class DownloadEngine(
    private val downloader: OkHttpDownloader
) {

    private val client = downloader.downloadClient()

    /**
     * Faz o download do arquivo e reporta progresso via [onProgress].
     * Retorna o caminho final do arquivo salvo.
     */
    suspend fun download(
        url: String,
        outputPath: String,
        referer: String? = null,
        onProgress: suspend (DownloadProgress) -> Unit
    ): String = withContext(Dispatchers.IO) {
        val outputFile = File(outputPath).also { it.parentFile?.mkdirs() }
        val tempFile = File("${outputPath}.tmp")
        if (tempFile.exists()) tempFile.delete()

        val requestBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", OkHttpDownloader.USER_AGENT)
            .header("Accept", "*/*")
            .header("Accept-Language", "en-US,en;q=0.9")

        val refererUrl = referer?.takeIf { it.startsWith("http") }
            ?: when {
                url.contains("googlevideo.com") || url.contains("youtube.com") ->
                    "https://www.youtube.com"
                else -> null
            }
        if (refererUrl != null) {
            requestBuilder.header("Referer", refererUrl)
            requestBuilder.header("Origin", originOf(refererUrl) ?: refererUrl)
        }
        if (url.contains("googlevideo.com")) {
            requestBuilder.header("Range", "bytes=0-")
        }

        val response = client.newCall(requestBuilder.build()).execute()
        response.use {
            if (!it.isSuccessful && it.code != 206) {
                throw Exception("HTTP ${it.code}: ${it.message}")
            }

            val contentType = it.header("Content-Type")?.lowercase().orEmpty()
            if (isNonMediaContentType(contentType)) {
                throw Exception("URL did not return a media file (content-type: $contentType)")
            }

            val body = it.body ?: throw Exception("Empty response body")
            val totalBytes = body.contentLength()

            var downloadedBytes = 0L
            var lastReportTime = System.currentTimeMillis()
            var lastReportedBytes = 0L
            val sniff = ByteArrayOutputStream()
            var headerChecked = false

            body.byteStream().use { input ->
                tempFile.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var bytesRead: Int
                    while (input.read(buffer).also { n -> bytesRead = n } != -1) {
                        if (!isActive) {
                            tempFile.delete()
                            throw CancellationException("Download cancelled")
                        }
                        output.write(buffer, 0, bytesRead)
                        downloadedBytes += bytesRead

                        if (!headerChecked) {
                            val remaining = 64 - sniff.size()
                            if (remaining > 0) {
                                sniff.write(buffer, 0, minOf(remaining, bytesRead))
                            }
                            if (sniff.size() >= 16) {
                                val prefix = sniff.toByteArray()
                                if (looksLikeHtmlOrJson(prefix)) {
                                    tempFile.delete()
                                    throw Exception(
                                        "Server returned a webpage instead of media. The stream URL is invalid or expired."
                                    )
                                }
                                headerChecked = true
                            }
                        }

                        val now = System.currentTimeMillis()
                        if (now - lastReportTime >= 500) {
                            val elapsed = (now - lastReportTime) / 1000.0
                            val bytesInInterval = downloadedBytes - lastReportedBytes
                            val speedBps = if (elapsed > 0) (bytesInInterval / elapsed).toLong() else 0L
                            val progress = if (totalBytes > 0) {
                                ((downloadedBytes * 100) / totalBytes).toInt()
                            } else {
                                0
                            }
                            onProgress(
                                DownloadProgress(
                                    progress = progress.coerceIn(0, 99),
                                    speed = formatSpeed(speedBps),
                                    downloadedBytes = downloadedBytes,
                                    totalBytes = totalBytes
                                )
                            )
                            lastReportTime = now
                            lastReportedBytes = downloadedBytes
                        }
                    }
                    output.flush()
                }
            }

            if (downloadedBytes < MIN_MEDIA_BYTES) {
                tempFile.delete()
                throw Exception("Downloaded file is too small ($downloadedBytes bytes) to be valid media.")
            }
            if (totalBytes > MIN_MEDIA_BYTES && downloadedBytes < (totalBytes * 9) / 10) {
                tempFile.delete()
                throw Exception("Download incomplete ($downloadedBytes of $totalBytes bytes).")
            }
            if (!MediaFileProbe.isLikelyMedia(tempFile)) {
                tempFile.delete()
                throw Exception("Downloaded file is not a playable audio/video container.")
            }

            if (outputFile.exists()) outputFile.delete()
            if (!tempFile.renameTo(outputFile)) {
                tempFile.copyTo(outputFile, overwrite = true)
                tempFile.delete()
            }
            if (!outputFile.exists() || outputFile.length() < MIN_MEDIA_BYTES) {
                throw Exception("Failed to save downloaded file.")
            }
            outputFile.absolutePath
        }
    }

    private fun originOf(url: String): String? {
        return try {
            val parsed = java.net.URI(url)
            if (parsed.scheme != null && parsed.host != null) {
                "${parsed.scheme}://${parsed.host}"
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun isNonMediaContentType(contentType: String): Boolean {
        if (contentType.isBlank()) return false
        return contentType.startsWith("text/") ||
            contentType.contains("application/json") ||
            contentType.contains("application/xml") ||
            contentType.contains("application/javascript") ||
            contentType.contains("text/html")
    }

    private fun looksLikeHtmlOrJson(prefix: ByteArray): Boolean {
        val text = prefix.toString(Charsets.UTF_8).trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        return text.startsWith("<") || text.startsWith("{") || text.startsWith("[")
    }

    private fun formatSpeed(bytesPerSecond: Long): String {
        return when {
            bytesPerSecond < 1024 -> "$bytesPerSecond B/s"
            bytesPerSecond < 1024 * 1024 -> String.format("%.1f KB/s", bytesPerSecond / 1024.0)
            else -> String.format("%.1f MB/s", bytesPerSecond / (1024.0 * 1024.0))
        }
    }

    companion object {
        private const val MIN_MEDIA_BYTES = 2048L
    }
}
