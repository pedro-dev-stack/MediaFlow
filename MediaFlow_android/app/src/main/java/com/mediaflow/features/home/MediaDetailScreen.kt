package com.mediaflow.features.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.mediaflow.core.designsystem.CircleIconButton
import com.mediaflow.core.designsystem.GradientButton
import com.mediaflow.core.designsystem.HairlineDivider
import com.mediaflow.core.designsystem.SectionLabel
import com.mediaflow.core.designsystem.UnderlineTab
import com.mediaflow.core.utils.formatDuration
import com.mediaflow.core.utils.formatFileSize
import com.mediaflow.domain.model.MediaFormat
import com.mediaflow.domain.model.MediaInfo

private val AUDIO_EXTS = setOf("mp3", "m4a", "aac", "opus", "ogg", "wav", "flac", "weba", "webma")

private enum class MediaType { Audio, Video }

private fun MediaFormat.isAudio(): Boolean {
    if (vcodec == "none") return true
    return AUDIO_EXTS.contains(ext.lowercase())
}

private fun sanitizeFilename(name: String): String {
    return name.replace(Regex("[<>:\"/\\\\|?*]"), "_")
        .trim().take(120).ifEmpty { "media" }
}

@Composable
fun MediaDetailScreen(
    media: MediaInfo,
    downloadDirectory: String,
    onStartDownload: (MediaInfo, MediaFormat, String) -> Unit,
    onNavigateToQueue: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    val cs = MaterialTheme.colorScheme
    val audioFormats = remember(media) { media.formats.filter { it.isAudio() } }
    val videoFormats = remember(media) { media.formats.filter { !it.isAudio() } }

    var selectedType by remember(media) {
        mutableStateOf(if (videoFormats.isNotEmpty()) MediaType.Video else MediaType.Audio)
    }
    val currentFormats = if (selectedType == MediaType.Audio) audioFormats else videoFormats
    var selectedFormat by remember(media, selectedType) { mutableStateOf(currentFormats.firstOrNull()) }

    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val canDownload = selectedFormat != null

    val meta = listOfNotNull(
        media.sourceName,
        media.duration?.let { formatDuration(it) },
        "${media.formats.size} formats"
    ).joinToString(" · ")

    Box(modifier = Modifier.fillMaxSize().background(cs.background)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = navBottom + 104.dp)
        ) {
            item { DetailHero(media, onBack) }

            item {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = media.title,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            item {
                Column {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                        UnderlineTab(
                            label = "Video · ${videoFormats.size}",
                            selected = selectedType == MediaType.Video,
                            onClick = { selectedType = MediaType.Video },
                            modifier = Modifier.weight(1f),
                            icon = Icons.Rounded.Movie,
                            enabled = videoFormats.isNotEmpty()
                        )
                        UnderlineTab(
                            label = "Audio · ${audioFormats.size}",
                            selected = selectedType == MediaType.Audio,
                            onClick = { selectedType = MediaType.Audio },
                            modifier = Modifier.weight(1f),
                            icon = Icons.Rounded.MusicNote,
                            enabled = audioFormats.isNotEmpty()
                        )
                    }
                    HairlineDivider(Modifier.padding(horizontal = 20.dp))
                }
            }

            item { SectionLabel("Choose quality", Modifier.padding(start = 20.dp, top = 24.dp, bottom = 4.dp)) }

            if (currentFormats.isEmpty()) {
                item {
                    Text(
                        "No formats available.",
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        color = cs.onSurfaceVariant
                    )
                }
            }

            items(currentFormats) { format ->
                FormatRow(
                    format = format,
                    selected = format.formatId == selectedFormat?.formatId,
                    onClick = { selectedFormat = format }
                )
            }
        }

        // Barra fixa de download: fundo sólido e linha fina no topo
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(cs.background)
        ) {
            HairlineDivider()
            Box(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                val fmt = selectedFormat
                GradientButton(
                    text = if (fmt != null) "Download · ${fmt.quality} · ${fmt.ext.uppercase()}" else "Download",
                    onClick = {
                        val f = selectedFormat ?: return@GradientButton
                        val filename = "${sanitizeFilename(media.title)}.${f.ext}"
                        val outputPath = if (downloadDirectory.isNotEmpty())
                            "$downloadDirectory/$filename" else filename
                        onStartDownload(media, f, outputPath)
                        onNavigateToQueue()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Rounded.Download,
                    enabled = canDownload,
                    height = 56.dp
                )
            }
        }
    }
}

/* ─────────────────────────  Hero (imagem limpa, sem overlay)  ───────────────────────── */

@Composable
private fun DetailHero(media: MediaInfo, onBack: (() -> Unit)?) {
    val cs = MaterialTheme.colorScheme

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(cs.surfaceContainerHighest)
    ) {
        if (media.thumbnail != null) {
            AsyncImage(
                model = media.thumbnail,
                contentDescription = media.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                Icons.Rounded.Movie,
                contentDescription = null,
                tint = cs.outline,
                modifier = Modifier.align(Alignment.Center).size(48.dp)
            )
        }

        if (onBack != null) {
            CircleIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                onClick = onBack,
                modifier = Modifier.statusBarsPadding().padding(12.dp).align(Alignment.TopStart),
                container = Color.Black.copy(alpha = 0.55f),
                tint = Color.White
            )
        }
    }
}

/* ─────────────────────────  Linha de formato (lista, sem card)  ───────────────────────── */

@Composable
private fun FormatRow(
    format: MediaFormat,
    selected: Boolean,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.RadioButton, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RadioButton(selected = selected, onClick = null)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    format.quality,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selected) cs.primary else cs.onSurface
                )
                Text(
                    format.ext.uppercase(),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }
            format.filesize?.let {
                Text(
                    formatFileSize(it),
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.onSurfaceVariant
                )
            }
        }
        HairlineDivider(Modifier.padding(horizontal = 20.dp))
    }
}
