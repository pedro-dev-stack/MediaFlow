package com.mediaflow.data.engine

import java.io.File

/**
 * Confere se o arquivo é de fato um contêiner de mídia.
 *
 * Antes só olhava `ftyp` no offset 4 e lia 16 bytes, então MP4 com box `free`/`wide`
 * antes do `ftyp` (ou com `moov` no fim) era considerado inválido e apagado.
 */
object MediaFileProbe {

    private const val HEAD_BYTES = 64 * 1024
    private const val MIN_BYTES = 16L

    fun isLikelyMedia(file: File): Boolean {
        if (!file.exists() || file.length() < MIN_BYTES) return false

        val header = readHead(file)
        if (header.isEmpty()) return false

        val text = header.toString(Charsets.UTF_8).trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        if (text.startsWith("<") || text.startsWith("{") || text.startsWith("[")) return false

        return hasMediaSignature(header)
    }

    private fun readHead(file: File): ByteArray {
        return runCatching {
            file.inputStream().use { stream ->
                val buffer = ByteArray(HEAD_BYTES)
                var total = 0
                while (total < buffer.size) {
                    val read = stream.read(buffer, total, buffer.size - total)
                    if (read <= 0) break
                    total += read
                }
                if (total <= 0) ByteArray(0) else buffer.copyOf(total)
            }
        }.getOrDefault(ByteArray(0))
    }

    private fun hasMediaSignature(header: ByteArray): Boolean {
        // MP4/MOV/M4A: o box `ftyp` pode não começar no byte 4
        if (containsAscii(header, "ftyp")) return true
        if (containsAscii(header, "moov")) return true

        if (startsWith(header, "ID3")) return true
        if (startsWith(header, "OggS")) return true
        if (startsWith(header, "fLaC")) return true
        if (startsWith(header, "RIFF")) return true

        // Matroska / WebM (EBML)
        if (header.size >= 4 &&
            header[0] == 0x1A.toByte() &&
            header[1] == 0x45.toByte() &&
            header[2] == 0xDF.toByte() &&
            header[3] == 0xA3.toByte()
        ) {
            return true
        }

        // ADTS AAC
        if (header.size >= 2 && header[0] == 0xFF.toByte() && (header[1].toInt() and 0xF0) == 0xF0) {
            return true
        }

        // MPEG audio (MP3 sem ID3 inicial)
        if (header.size >= 2 && header[0] == 0xFF.toByte() && (header[1].toInt() and 0xE0) == 0xE0) {
            return true
        }

        return false
    }

    private fun containsAscii(haystack: ByteArray, needle: String): Boolean {
        val bytes = needle.toByteArray(Charsets.US_ASCII)
        if (haystack.size < bytes.size) return false
        outer@ for (i in 0..haystack.size - bytes.size) {
            for (j in bytes.indices) {
                if (haystack[i + j] != bytes[j]) continue@outer
            }
            return true
        }
        return false
    }

    private fun startsWith(header: ByteArray, ascii: String): Boolean {
        val bytes = ascii.toByteArray(Charsets.US_ASCII)
        if (header.size < bytes.size) return false
        return bytes.indices.all { header[it] == bytes[it] }
    }
}
