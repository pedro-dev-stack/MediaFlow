package com.mediaflow.data.engine

import com.mediaflow.domain.model.MediaFormat
import com.mediaflow.domain.model.MediaInfo
import com.mediaflow.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * Extrai informações de mídia chamando a API pública do cobalt.tools.
 * Cobalt suporta YouTube, Twitter, Instagram, TikTok, SoundCloud e mais.
 * Docs: https://github.com/imputnet/cobalt
 */
class MediaExtractorEngine(
    private val settingsRepository: SettingsRepository
) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Serializable
    private data class CobaltRequest(
        val url: String,
        val videoQuality: String = "1080",
        val audioFormat: String = "best",
        val downloadMode: String = "auto"
    )

    @Serializable
    private data class CobaltResponse(
        val status: String,
        val url: String? = null,
        val urls: List<String>? = null,
        val filename: String? = null,
        val audio: String? = null,
        val video: String? = null,
        val error: CobaltError? = null
    )

    @Serializable
    private data class CobaltError(val code: String? = null)

    // Formatos de áudio disponíveis para extração
    private val audioFormats = listOf(
        MediaFormat(formatId = "mp3_128", quality = "MP3 128kbps", ext = "mp3"),
        MediaFormat(formatId = "mp3_320", quality = "MP3 320kbps", ext = "mp3"),
        MediaFormat(formatId = "m4a_128", quality = "M4A 128kbps", ext = "m4a"),
        MediaFormat(formatId = "opus_128", quality = "Opus 128kbps", ext = "opus"),
        MediaFormat(formatId = "ogg_128", quality = "OGG 128kbps", ext = "ogg")
    )

    // Formatos de vídeo disponíveis
    private val videoFormats = listOf(
        MediaFormat(formatId = "video_1080", quality = "1080p", ext = "mp4", vcodec = "h264"),
        MediaFormat(formatId = "video_720", quality = "720p", ext = "mp4", vcodec = "h264"),
        MediaFormat(formatId = "video_480", quality = "480p", ext = "mp4", vcodec = "h264"),
        MediaFormat(formatId = "video_360", quality = "360p", ext = "mp4", vcodec = "h264")
    )

    suspend fun extract(url: String): MediaInfo {
        return try {
            val source = detectSource(url)
            val videoId = extractVideoId(url, source)

            // Chama a API cobalt para obter informações reais de download
            val cobaltInfo = try {
                fetchCobaltInfo(url)
            } catch (e: Exception) {
                null
            }

            val title = cobaltInfo?.title ?: fetchTitle(url, source) ?: "Media from $source"
            val thumbnail = cobaltInfo?.thumbnail ?: buildThumbnailUrl(url, source, videoId)
            val duration = cobaltInfo?.duration
            val audioUrl = cobaltInfo?.audioUrl
            val videoUrl = cobaltInfo?.videoUrl

            // Monta formats com downloadUrl real quando disponível
            val formats = buildFormatsWithUrls(audioFormats, videoFormats, audioUrl, videoUrl)

            MediaInfo(
                id = videoId ?: cobaltInfo?.id ?: url.hashCode().toString(),
                webpageUrl = url,
                title = title,
                thumbnail = thumbnail,
                duration = duration,
                sourceName = source,
                formats = formats,
                extractDate = System.currentTimeMillis()
            )
        } catch (e: Exception) {
            // Fallback: retorna MediaInfo mínimo sem falhar a tela
            MediaInfo(
                id = url.hashCode().toString(),
                webpageUrl = url,
                title = "Media",
                thumbnail = null,
                duration = null,
                sourceName = "Web",
                formats = emptyList(),
                extractDate = System.currentTimeMillis()
            )
        }
    }

    private data class CobaltInfo(
        val id: String? = null,
        val title: String? = null,
        val thumbnail: String? = null,
        val duration: Long? = null,
        val audioUrl: String? = null,
        val videoUrl: String? = null
    )

    private suspend fun fetchCobaltInfo(url: String): CobaltInfo? {
        val settings = settingsRepository.observe().first()
        val base = settings.cobaltApiUrl.trim().ifBlank { "https://api.cobalt.tools/" }
        val cobaltUrl = if (base.endsWith("/")) base else "$base/"
        val apiKey = settings.cobaltApiKey.trim()

        val cobaltRequest = CobaltRequest(url = url)
        val jsonBody = json.encodeToString(CobaltRequest.serializer(), cobaltRequest)
        @Suppress("DEPRECATION")
        val requestBody = RequestBody.create(null, jsonBody)
        val request = Request.Builder()
            .url(cobaltUrl)
            .post(requestBody)
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
            .header("User-Agent", "MediaFlow/1.0")
            .apply { if (apiKey.isNotBlank()) header("Authorization", "Api-Key $apiKey") }
            .build()

        val response = client.newCall(request).execute()
        if (!response.isSuccessful) return null
        val body = response.body?.string() ?: return null

        val cobaltResp = runCatching { json.decodeFromString<CobaltResponse>(body) }.getOrNull() ?: return null

        when (cobaltResp.status) {
            "tunnel", "redirect", "local-processing", "stream", "ready" -> {
                val direct = cobaltResp.url?.takeIf { it.isNotBlank() }
                    ?: cobaltResp.urls?.firstOrNull { it.isNotBlank() }
                return CobaltInfo(
                    id = direct?.takeIf { it.isNotBlank() }?.let { it.substringAfterLast("/") },
                    title = cobaltResp.filename,
                    thumbnail = null,
                    duration = null,
                    audioUrl = cobaltResp.audio?.takeIf { it.isNotBlank() } ?: direct,
                    videoUrl = cobaltResp.video?.takeIf { it.isNotBlank() } ?: direct
                )
            }
            "picker" -> {
                val first = cobaltResp.urls?.firstOrNull { it.isNotBlank() }
                    ?: cobaltResp.url?.takeIf { it.isNotBlank() }
                return CobaltInfo(
                    title = cobaltResp.filename,
                    audioUrl = first,
                    videoUrl = first
                )
            }
            else -> return null
        }
    }

    private fun buildFormatsWithUrls(
        audioFormats: List<MediaFormat>,
        videoFormats: List<MediaFormat>,
        audioUrl: String?,
        videoUrl: String?
    ): List<MediaFormat> {
        val updatedAudio = audioFormats.map { it.copy(downloadUrl = audioUrl) }
        val updatedVideo = videoFormats.map { it.copy(downloadUrl = videoUrl) }
        return updatedAudio + updatedVideo
    }

    private fun detectSource(url: String): String = when {
        url.contains("youtube.com") || url.contains("youtu.be") -> "YouTube"
        url.contains("soundcloud.com") -> "SoundCloud"
        url.contains("twitter.com") || url.contains("x.com") -> "Twitter/X"
        url.contains("instagram.com") -> "Instagram"
        url.contains("tiktok.com") -> "TikTok"
        url.contains("vimeo.com") -> "Vimeo"
        url.contains("twitch.tv") -> "Twitch"
        url.contains("reddit.com") -> "Reddit"
        url.contains("facebook.com") || url.contains("fb.watch") -> "Facebook"
        url.contains("dailymotion.com") -> "Dailymotion"
        else -> "Web"
    }

    private fun extractVideoId(url: String, source: String): String? = when (source) {
        "YouTube" -> {
            val patterns = listOf(
                Regex("(?:v=|youtu\\.be/)([a-zA-Z0-9_-]{11})"),
                Regex("(?:embed/|shorts/)([a-zA-Z0-9_-]{11})")
            )
            patterns.firstNotNullOfOrNull { it.find(url)?.groupValues?.get(1) }
        }
        "Vimeo" -> Regex("vimeo\\.com/(\\d+)").find(url)?.groupValues?.get(1)
        else -> null
    }

    private fun buildThumbnailUrl(url: String, source: String, videoId: String?): String? = when {
        source == "YouTube" && videoId != null ->
            "https://img.youtube.com/vi/$videoId/hqdefault.jpg"
        source == "Vimeo" && videoId != null ->
            "https://vumbnail.com/$videoId.jpg"
        else -> null
    }

    private fun fetchTitle(url: String, source: String): String? {
        return try {
            fetchOEmbedTitle(url, source)
        } catch (e: Exception) {
            null
        }
    }

    private fun fetchOEmbedTitle(url: String, source: String): String? {
        val oembedUrl = when (source) {
            "YouTube" -> "https://www.youtube.com/oembed?url=${url}&format=json"
            "Vimeo" -> "https://vimeo.com/api/oembed.json?url=${url}"
            "SoundCloud" -> "https://soundcloud.com/oembed?url=${url}&format=json"
            else -> return null
        }
        return try {
            val request = Request.Builder().url(oembedUrl).build()
            val response = client.newCall(request).execute()
            if (!response.isSuccessful) return null
            val body = response.body?.string() ?: return null
            val titleRegex = Regex("\"title\"\\s*:\\s*\"([^\"]+)\"")
            titleRegex.find(body)?.groupValues?.get(1)
                ?.replace("\\u0026", "&")
                ?.replace("\\\"", "\"")
        } catch (e: Exception) {
            null
        }
    }
}
