package com.mediaflow.data.engine

import com.mediaflow.domain.model.MediaFormat
import com.mediaflow.domain.model.MediaInfo
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import org.schabi.newpipe.extractor.exceptions.ExtractionException
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.VideoStream

/**
 * Extrai informações de mídia no próprio aparelho usando NewPipeExtractor.
 */
class NewPipeExtractorEngine(
    private val downloader: OkHttpDownloader
) {

    @Volatile
    private var initialized = false

    private fun ensureInit() {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            NewPipe.init(downloader, Localization.DEFAULT, ContentCountry.DEFAULT)
            initialized = true
        }
    }

    fun extract(url: String): MediaInfo {
        ensureInit()
        try {
            val service = try {
                NewPipe.getServiceByUrl(url)
            } catch (e: Exception) {
                // Não adianta tentar de novo: não existe extractor para este site
                throw ExtractionException(unsupportedMessage(url), e)
            }
            val extractor = service.getStreamExtractor(url)
            extractor.fetchPage()

            val title = extractor.name?.takeIf { it.isNotBlank() }
                ?: "Media from ${detectSource(url)}"
            val thumbnail = extractor.thumbnails.firstOrNull()?.url?.takeIf { it.isNotBlank() }
            val duration = extractor.length.takeIf { it > 0 }

            val audio = extractor.audioStreams.mapNotNull { it.toAudioFormat() }
                .sortedByDescending { it.bitrateKbps ?: 0 }
            val muxedVideo = extractor.videoStreams.mapNotNull { it.toVideoFormat(videoOnly = false, audio) }
            val adaptiveVideo = extractor.videoOnlyStreams.mapNotNull { it.toVideoFormat(videoOnly = true, audio) }

            val formats = distinctFormats(audio + muxedVideo + adaptiveVideo)
            if (formats.isEmpty()) {
                throw ExtractionException("No progressive downloadable streams found for this URL.")
            }

            return MediaInfo(
                id = extractor.id.takeIf { it.isNotBlank() } ?: url.hashCode().toString(),
                webpageUrl = url,
                title = title,
                thumbnail = thumbnail,
                duration = duration,
                sourceName = detectSource(url),
                formats = formats,
                extractDate = System.currentTimeMillis()
            )
        } catch (e: ContentNotAvailableException) {
            throw ExtractionException(e.message ?: "This content is not available.", e)
        } catch (e: ExtractionException) {
            throw e
        } catch (e: Exception) {
            throw ExtractionException(e.message ?: "Extraction failed", e)
        }
    }

    private fun AudioStream.toAudioFormat(): MediaFormat? {
        val url = progressiveUrl() ?: return null
        val fmt = format
        val rawExt = fmt?.suffix?.takeIf { it.isNotBlank() } ?: "m4a"
        val ext = if (rawExt.equals("webm", true)) "weba" else rawExt
        val bitrate = averageBitrate.takeIf { it > 0 } ?: bitrate.takeIf { it > 0 } ?: 0
        val bitrateKbps = if (bitrate >= 1000) bitrate / 1000 else bitrate
        return MediaFormat(
            formatId = "audio_${id}_${bitrateKbps}",
            quality = buildString {
                append(fmt?.name ?: ext.uppercase())
                if (bitrateKbps > 0) append(" $bitrateKbps kbps")
            },
            ext = ext,
            acodec = codec?.takeIf { it.isNotBlank() } ?: fmt?.name,
            vcodec = "none",
            downloadUrl = url,
            bitrateKbps = bitrateKbps.takeIf { it > 0 }
        )
    }

    private fun VideoStream.toVideoFormat(
        videoOnly: Boolean,
        audioCandidates: List<MediaFormat>
    ): MediaFormat? {
        val url = progressiveUrl() ?: return null
        val fmt = format
        val videoExt = fmt?.suffix?.takeIf { it.isNotBlank() } ?: "mp4"
        val heightPx = height.takeIf { it > 0 } ?: resolution.filter { it.isDigit() }.toIntOrNull() ?: 0
        val qualityLabel = resolution.takeIf { it.isNotBlank() }
            ?: if (heightPx > 0) "${heightPx}p" else (fmt?.name ?: "Video")

        val pairedAudio = if (videoOnly) pickCompatibleAudio(videoExt, audioCandidates) else null
        if (videoOnly && pairedAudio == null) return null

        val outExt = when {
            !videoOnly -> videoExt
            videoExt.equals("webm", true) && pairedAudio!!.ext in WEBM_AUDIO_EXTS -> "webm"
            else -> "mp4"
        }

        return MediaFormat(
            formatId = "video_${id}_${heightPx}_${if (videoOnly) "dash" else "muxed"}",
            quality = if (videoOnly) "$qualityLabel + audio" else qualityLabel,
            ext = outExt,
            vcodec = codec?.takeIf { it.isNotBlank() } ?: fmt?.name,
            acodec = if (videoOnly) pairedAudio?.acodec else (fmt?.name),
            downloadUrl = url,
            audioUrl = pairedAudio?.downloadUrl,
            isVideoOnly = videoOnly,
            bitrateKbps = bitrate.takeIf { it > 0 }?.let { if (it >= 1000) it / 1000 else it }
        )
    }

    private fun org.schabi.newpipe.extractor.stream.Stream.progressiveUrl(): String? {
        if (deliveryMethod != DeliveryMethod.PROGRESSIVE_HTTP) return null
        if (!isUrl) return null
        val content = content.trim()
        if (!content.startsWith("http")) return null
        return content
    }

    private fun pickCompatibleAudio(videoExt: String, audios: List<MediaFormat>): MediaFormat? {
        if (audios.isEmpty()) return null
        val preferredExts = if (videoExt.equals("webm", true)) WEBM_AUDIO_EXTS else MP4_AUDIO_EXTS
        return audios.filter { it.ext.lowercase() in preferredExts }
            .maxByOrNull { it.bitrateKbps ?: 0 }
    }

    private fun distinctFormats(formats: List<MediaFormat>): List<MediaFormat> {
        val seen = linkedSetOf<String>()
        return formats.filter { format ->
            val key = "${format.ext}|${format.quality}|${format.isVideoOnly}|${format.vcodec}"
            seen.add(key)
        }
    }

    /** Sites com extractor de verdade no NewPipeExtractor. */
    private fun detectSource(url: String): String = when {
        url.contains("youtube.com") || url.contains("youtu.be") -> "YouTube"
        url.contains("soundcloud.com") -> "SoundCloud"
        url.contains("bandcamp.com") -> "Bandcamp"
        url.contains("media.ccc.de") -> "MediaCCC"
        else -> "Web"
    }

    /**
     * Instagram, Facebook, TikTok, Twitter/X, Twitch, Reddit e Dailymotion apareciam
     * como suportados na UI, mas não têm extractor no NewPipe. Melhor dizer a verdade.
     */
    private fun unsupportedMessage(url: String): String {
        val host = runCatching {
            java.net.URI(url).host?.removePrefix("www.")
        }.getOrNull() ?: "This site"
        return "$host is not supported by the on-device extractor.\n\n" +
            "Supported sources: YouTube, SoundCloud, Bandcamp, MediaCCC and PeerTube.\n" +
            "Instagram and Facebook are blocked upstream — download those on a computer."
    }

    private companion object {
        val MP4_AUDIO_EXTS = setOf("m4a", "aac", "mp4")
        val WEBM_AUDIO_EXTS = setOf("webm", "opus", "webma", "weba")
    }
}
