package com.mediaflow.data.engine

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

/**
 * Publica um arquivo baixado no armazenamento público (MediaStore) para que apareça
 * na Galeria / app de Arquivos.
 *
 * Devolve a **URI real** do item criado: abrir/compartilhar depende dela, e o caminho
 * relativo antigo (\"Movies/arquivo.mp4\") não servia para nada.
 */
object MediaStorePublisher {

    fun mimeFor(ext: String): String = when (ext.lowercase()) {
        "mp4", "m4v" -> "video/mp4"
        "webm" -> "video/webm"
        "mkv" -> "video/x-matroska"
        "mov" -> "video/quicktime"
        "avi" -> "video/x-msvideo"
        "3gp" -> "video/3gpp"
        "mp3" -> "audio/mpeg"
        "m4a" -> "audio/mp4"
        "aac" -> "audio/aac"
        "opus" -> "audio/opus"
        "ogg" -> "audio/ogg"
        "wav" -> "audio/wav"
        "flac" -> "audio/flac"
        "weba", "webma" -> "audio/webm"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "gif" -> "image/gif"
        "webp" -> "image/webp"
        else -> "application/octet-stream"
    }

    /**
     * @param preferredPath pasta escolhida nas configurações (aceita caminho absoluto
     *   legado como `/storage/emulated/0/Download` ou um caminho relativo como `Download/MediaFlow`).
     */
    fun publish(
        context: Context,
        file: File,
        displayName: String,
        ext: String,
        preferredPath: String? = null
    ): String {
        val mime = mimeFor(ext)
        val safeName = if (displayName.contains('.')) displayName else "$displayName.$ext"

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            publishMediaStore(context, file, safeName, mime, preferredPath)
        } else {
            publishLegacy(context, file, safeName, mime)
        }
    }

    private fun publishMediaStore(
        context: Context,
        file: File,
        displayName: String,
        mime: String,
        preferredPath: String?
    ): String {
        val defaultDir = when {
            mime.startsWith("video/") -> Environment.DIRECTORY_MOVIES
            mime.startsWith("audio/") -> Environment.DIRECTORY_MUSIC
            mime.startsWith("image/") -> Environment.DIRECTORY_PICTURES
            else -> Environment.DIRECTORY_DOWNLOADS
        }

        val (volume, relativePath) = relativePathFor(preferredPath, defaultDir)

        val collection = when {
            mime.startsWith("video/") -> MediaStore.Video.Media.getContentUri(volume)
            mime.startsWith("audio/") -> MediaStore.Audio.Media.getContentUri(volume)
            mime.startsWith("image/") -> MediaStore.Images.Media.getContentUri(volume)
            else -> MediaStore.Downloads.getContentUri(volume)
        }

        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val uri = resolver.insert(collection, values)
            ?: throw Exception("Failed to create MediaStore entry")

        try {
            resolver.openOutputStream(uri).use { out ->
                out ?: throw Exception("Failed to open output stream")
                file.inputStream().use { input -> input.copyTo(out) }
                out.flush()
            }

            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        } catch (e: Exception) {
            // Não deixa um item "pending" órfão na galeria
            runCatching { resolver.delete(uri, null, null) }
            throw Exception("Could not save the file to the device: ${e.message}", e)
        }

        return uri.toString()
    }

    private fun publishLegacy(
        context: Context,
        file: File,
        displayName: String,
        mime: String
    ): String {
        val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        if (!dir.exists()) dir.mkdirs()
        val dest = File(dir, displayName)
        file.copyTo(dest, overwrite = true)

        val collection = when {
            mime.startsWith("video/") -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            mime.startsWith("audio/") -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            else -> MediaStore.Files.getContentUri("external")
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            @Suppress("DEPRECATION")
            put(MediaStore.MediaColumns.DATA, dest.absolutePath)
        }
        val inserted = runCatching { context.contentResolver.insert(collection, values) }.getOrNull()
        return (inserted ?: Uri.fromFile(dest)).toString()
    }

    /**
     * Converte a pasta configurada em (volume, `RELATIVE_PATH`) do MediaStore.
     *
     * `/storage/emulated/0/Download` → (primary, `Download/`)
     * `/storage/1A2B-3C4D/Movies`  → (`1A2B-3C4D`, `Movies/`)
     *
     * Sem isso um cartão SD virava uma pasta chamada "1A2B-3C4D" no armazenamento interno.
     */
    private fun relativePathFor(preferredPath: String?, fallbackDir: String): Pair<String, String> {
        val raw = preferredPath?.trim().orEmpty()
        if (raw.isEmpty()) return MediaStore.VOLUME_EXTERNAL_PRIMARY to "$fallbackDir/"

        val primary = MediaStore.VOLUME_EXTERNAL_PRIMARY
        val (volume, withoutVolume) = when {
            raw.startsWith("/storage/emulated/0/") ->
                primary to raw.removePrefix("/storage/emulated/0/")
            raw.startsWith("/sdcard/") -> primary to raw.removePrefix("/sdcard/")
            raw.startsWith("/storage/") -> {
                val rest = raw.removePrefix("/storage/")
                val name = rest.substringBefore('/')
                val tail = rest.substringAfter('/', "")
                if (name.isBlank()) primary to ""
                else if (name.equals("emulated", true)) {
                    // /storage/emulated/0/... → volume primário, sem o "0/"
                    primary to tail.removePrefix("0/")
                } else name to tail
            }
            else -> primary to raw
        }

        val relative = withoutVolume.trim('/')
        return volume to if (relative.isEmpty()) "$fallbackDir/" else "$relative/"
    }
}
