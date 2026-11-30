package com.mediaflow.data.engine

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaMuxer
import android.os.Build
import java.io.File
import java.nio.ByteBuffer

/**
 * Junta faixa de vídeo (DASH) com faixa de áudio num único arquivo reproduzível.
 */
object MediaMerger {

    fun merge(videoFile: File, audioFile: File, outputFile: File, ext: String) {
        if (!MediaFileProbe.isLikelyMedia(videoFile)) {
            throw Exception("Video track is not a valid media file.")
        }
        if (!MediaFileProbe.isLikelyMedia(audioFile)) {
            throw Exception("Audio track is not a valid media file.")
        }

        val muxerFormat = if (ext.equals("webm", true) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM
        } else {
            MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4
        }

        val videoExtractor = MediaExtractor()
        val audioExtractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        try {
            videoExtractor.setDataSource(videoFile.absolutePath)
            audioExtractor.setDataSource(audioFile.absolutePath)

            val videoTrack = selectTrack(videoExtractor, "video/")
                ?: throw Exception("Downloaded video has no video track.")
            val audioTrack = selectTrack(audioExtractor, "audio/")
                ?: throw Exception("Downloaded audio has no audio track.")

            videoExtractor.selectTrack(videoTrack)
            audioExtractor.selectTrack(audioTrack)

            if (outputFile.exists()) outputFile.delete()
            outputFile.parentFile?.mkdirs()

            muxer = MediaMuxer(outputFile.absolutePath, muxerFormat)
            val destVideo = muxer.addTrack(videoExtractor.getTrackFormat(videoTrack))
            val destAudio = muxer.addTrack(audioExtractor.getTrackFormat(audioTrack))
            muxer.start()

            copyTrack(videoExtractor, muxer, destVideo)
            copyTrack(audioExtractor, muxer, destAudio)

            muxer.stop()
        } catch (e: Exception) {
            runCatching { outputFile.delete() }
            throw Exception(
                "Could not merge video and audio into a playable file: ${e.message}",
                e
            )
        } finally {
            runCatching { muxer?.release() }
            videoExtractor.release()
            audioExtractor.release()
        }

        if (!outputFile.exists() || outputFile.length() < 2048L) {
            throw Exception("Merged file was not created.")
        }
    }

    private fun selectTrack(extractor: MediaExtractor, mimePrefix: String): Int? {
        for (i in 0 until extractor.trackCount) {
            val mime = extractor.getTrackFormat(i).getString(android.media.MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith(mimePrefix)) return i
        }
        return null
    }

    private fun copyTrack(extractor: MediaExtractor, muxer: MediaMuxer, trackIndex: Int) {
        val buffer = ByteBuffer.allocate(1024 * 1024)
        val info = MediaCodec.BufferInfo()
        extractor.seekTo(0, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
        while (true) {
            val sampleSize = extractor.readSampleData(buffer, 0)
            if (sampleSize < 0) break
            info.offset = 0
            info.size = sampleSize
            info.presentationTimeUs = extractor.sampleTime.coerceAtLeast(0L)
            info.flags = extractor.sampleFlags
            muxer.writeSampleData(trackIndex, buffer, info)
            if (!extractor.advance()) break
        }
    }
}
