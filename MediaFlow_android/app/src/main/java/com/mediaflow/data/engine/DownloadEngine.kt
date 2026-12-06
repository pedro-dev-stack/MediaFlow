package com.mediaflow.data.engine

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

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
     * Baixa o arquivo e reporta progresso via [onProgress].
     *
     * Se já existir `<output>.part` de uma tentativa anterior, continua de onde parou
     * (`Range: bytes=N-`). Retorna o caminho final do arquivo salvo.
     */
    suspend fun download(
        url: String,
        outputPath: String,
        referer: String? = null,
        onProgress: suspend (DownloadProgress) -> Unit
    ): String = withContext(Dispatchers.IO) {
        val outputFile = File(outputPath).also { it.parentFile?.mkdirs() }
        val partFile = File("$outputPath.part")

        var existingBytes = if (partFile.exists()) partFile.length() else 0L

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
        if (existingBytes > 0) {
            requestBuilder.header("Range", "bytes=$existingBytes-")
        }

        val response = client.newCall(requestBuilder.build()).execute()
        response.use { res ->
            // 206 = o servidor aceitou continuar; qualquer outra coisa recomeça do zero
            val resuming = existingBytes > 0 && res.code == 206
            if (!resuming) existingBytes = 0L

            if (res.code == 416) {
                partFile.delete()
                throw Exception("The partial download expired. Try again from the start.")
            }
            if (!res.isSuccessful && res.code != 206) {
                throw Exception("HTTP ${res.code}: ${res.message}")
            }

            val contentType = res.header("Content-Type")?.lowercase().orEmpty()
            if (isNonMediaContentType(contentType)) {
                partFile.delete()
                throw Exception("URL did not return a media file (content-type: $contentType)")
            }

            val body = res.body ?: throw Exception("Empty response body")
            val contentLength = body.contentLength()
            val totalBytes = if (contentLength > 0) contentLength + existingBytes else -1L

            if (totalBytes > 0) {
                val parent = outputFile.parentFile
                parent?.mkdirs()
                val free = parent?.usableSpace ?: Long.MAX_VALUE
                val needed = totalBytes - existingBytes
                if (free in 1 until needed) {
                    throw Exception(
                        "Not enough free space: ${formatSpeed(needed)} needed, " +
                            "${formatSpeed(free)} available."
                    )
                }
            }

            var downloadedBytes = existingBytes
            var lastReportTime = System.currentTimeMillis()
            var lastReportedBytes = downloadedBytes
            val sniff = ByteArrayOutputStream()
            var headerChecked = existingBytes > 0

            body.byteStream().use { input ->
                FileOutputStream(partFile, resuming).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        if (!isActive) throw CancellationException("Download cancelled")

                        val bytesRead = input.read(buffer)
                        if (bytesRead == -1) break

                        output.write(buffer, 0, bytesRead)
                        downloadedBytes += bytesRead

                        // Só valida o começo quando o arquivo é novo (num resume já foi validado)
                        if (!headerChecked) {
                            val remaining = 64 - sniff.size()
                            if (remaining > 0) {
                                sniff.write(buffer, 0, minOf(remaining, bytesRead))
                            }
                            if (sniff.size() >= 16) {
                                if (looksLikeHtmlOrJson(sniff.toByteArray())) {
                                    throw Exception(
                                        "Server returned a webpage instead of media. " +
                                            "The stream URL is invalid or expired."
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
                partFile.delete()
                throw Exception("Downloaded file is too small ($downloadedBytes bytes) to be valid media.")
            }
            // Só compara com o esperado quando o servidor informou o tamanho
            if (totalBytes > MIN_MEDIA_BYTES && downloadedBytes < (totalBytes * 9) / 10) {
                throw Exception("Download incomplete ($downloadedBytes of $totalBytes bytes). Retry to resume.")
            }
            if (!MediaFileProbe.isLikelyMedia(partFile)) {
                partFile.delete()
                throw Exception("Downloaded file is not a playable audio/video container.")
            }

            if (outputFile.exists()) outputFile.delete()
            if (!partFile.renameTo(outputFile)) {
                partFile.copyTo(outputFile, overwrite = true)
                partFile.delete()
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
            contentType.contains("application/javascript")
    }

    private fun looksLikeHtmlOrJson(prefix: ByteArray): Boolean {
        val text = prefix.toString(Charsets.UTF_8).trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        return text.startsWith("<") || text.startsWith("{") || text.startsWith("[")
    }

    private fun formatSpeed(bytesPerSecond: Long): String {
        return when {
            bytesPerSecond < 1024 -> "$bytesPerSecond B"
            bytesPerSecond < 1024 * 1024 -> String.format("%.1f KB", bytesPerSecond / 1024.0)
            bytesPerSecond < 1024L * 1024 * 1024 ->
                String.format("%.1f MB", bytesPerSecond / (1024.0 * 1024.0))
            else -> String.format("%.1f GB", bytesPerSecond / (1024.0 * 1024.0 * 1024.0))
        }
    }

    companion object {
        private const val MIN_MEDIA_BYTES = 2048L
    }
}
