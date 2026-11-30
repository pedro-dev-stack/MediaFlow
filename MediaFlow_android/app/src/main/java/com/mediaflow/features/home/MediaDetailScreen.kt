package com.mediaflow.features.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.mediaflow.core.designsystem.AppCard
import com.mediaflow.core.designsystem.CircleIconButton
import com.mediaflow.core.designsystem.GradientButton
import com.mediaflow.core.designsystem.MediaFlowTheme
import com.mediaflow.core.designsystem.SectionLabel
import com.mediaflow.core.designsystem.StatusPill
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

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = navBottom + 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { DetailHero(media, onBack) }

            item {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = media.title,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill(media.sourceName, cs.primary)
                        StatusPill("${media.formats.size} formats", cs.onSurfaceVariant, showDot = false)
                    }
                }
            }

            item {
                TypeToggle(
                    selected = selectedType,
                    audioCount = audioFormats.size,
                    videoCount = videoFormats.size,
                    onSelect = { selectedType = it },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }

            item { SectionLabel("Choose quality", Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) }

            if (currentFormats.isEmpty()) {
                item {
                    Text(
                        "No formats available.",
                        modifier = Modifier.padding(horizontal = 20.dp),
                        color = cs.onSurfaceVariant
                    )
                }
            }

            items(currentFormats) { format ->
                FormatRow(
                    format = format,
                    selected = format.formatId == selectedFormat?.formatId,
                    onClick = { selectedFormat = format },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        }

        // Barra fixa de download
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, cs.background.copy(alpha = 0.92f), cs.background)
                    )
                )
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 16.dp)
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

/* ─────────────────────────  Hero  ───────────────────────── */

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
            Box(Modifier.fillMaxSize().background(MediaFlowTheme.extra.brush()))
        }

        // Scrim: topo escuro (botão voltar) → base funde com o fundo
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.55f),
                        0.4f to Color.Transparent,
                        1f to cs.background
                    )
                )
        )

        if (onBack != null) {
            CircleIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                onClick = onBack,
                modifier = Modifier.statusBarsPadding().padding(12.dp).align(Alignment.TopStart),
                container = Color.Black.copy(alpha = 0.45f),
                tint = Color.White
            )
        }

        media.duration?.let { dur ->
            Text(
                text = formatDuration(dur),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.7f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

/* ─────────────────────────  Toggle Vídeo / Áudio  ───────────────────────── */

@Composable
private fun TypeToggle(
    selected: MediaType,
    audioCount: Int,
    videoCount: Int,
    onSelect: (MediaType) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ToggleItem(
            label = "Video ($videoCount)",
            icon = Icons.Rounded.Movie,
            selected = selected == MediaType.Video,
            enabled = videoCount > 0,
            onClick = { onSelect(MediaType.Video) }
        )
        ToggleItem(
            label = "Audio ($audioCount)",
            icon = Icons.Rounded.MusicNote,
            selected = selected == MediaType.Audio,
            enabled = audioCount > 0,
            onClick = { onSelect(MediaType.Audio) }
        )
    }
}

@Composable
private fun RowScope.ToggleItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val extra = MediaFlowTheme.extra
    val contentColor = when {
        !enabled -> cs.onSurface.copy(alpha = 0.38f)
        selected -> extra.onGradient
        else -> cs.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .weight(1f)
            .clip(MaterialTheme.shapes.medium)
            .then(if (selected && enabled) Modifier.background(extra.brush()) else Modifier)
            .clickable(enabled = enabled, role = Role.Tab, onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = contentColor, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = contentColor)
    }
}

/* ─────────────────────────  Linha de formato  ───────────────────────── */

@Composable
private fun FormatRow(
    format: MediaFormat,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    AppCard(modifier = modifier, onClick = onClick, selected = selected) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(start = 4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(format.quality, style = MaterialTheme.typography.titleSmall)
                Text(
                    format.ext.uppercase(),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }
            format.filesize?.let {
                StatusPill(formatFileSize(it), cs.onSurfaceVariant, showDot = false)
            }
        }
    }
}