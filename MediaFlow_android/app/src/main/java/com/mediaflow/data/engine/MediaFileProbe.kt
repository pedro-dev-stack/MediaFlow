package com.mediaflow.data.engine

import java.io.File

object MediaFileProbe {

    fun isLikelyMedia(file: File): Boolean {
        if (!file.exists() || file.length() < 16) return false
        val header = file.inputStream().use { stream ->
            val buf = ByteArray(16)
            val read = stream.read(buf)
            if (read <= 0) ByteArray(0) else buf.copyOf(read)
        }
        if (header.isEmpty()) return false

        val text = header.toString(Charsets.UTF_8).trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        if (text.startsWith("<") || text.startsWith("{") || text.startsWith("[")) return false

        return hasMediaSignature(header)
    }

    private fun hasMediaSignature(header: ByteArray): Boolean {
        if (header.size >= 12 && header.copyOfRange(4, 8).toString(Charsets.US_ASCII) == "ftyp") return true
        if (startsWith(header, "ID3")) return true
        if (startsWith(header, "OggS")) return true
        if (startsWith(header, "fLaC")) return true
        if (startsWith(header, "RIFF")) return true
        if (header.size >= 4 &&
            header[0] == 0x1A.toByte() &&
            header[1] == 0x45.toByte() &&
            header[2] == 0xDF.toByte() &&
            header[3] == 0xA3.toByte()
        ) {
            return true
        }
        // ADTS AAC
        if (header.size >= 2 && header[0] == 0xFF.toByte() && (header[1].toInt() and 0xF0) == 0xF0) return true
        return false
    }

    private fun startsWith(header: ByteArray, ascii: String): Boolean {
        val bytes = ascii.toByteArray(Charsets.US_ASCII)
        if (header.size < bytes.size) return false
        return bytes.indices.all { header[it] == bytes[it] }
    }
}
