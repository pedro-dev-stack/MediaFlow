package com.mediaflow.features.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediaflow.core.designsystem.CircleIconButton
import com.mediaflow.core.designsystem.EmptyState
import com.mediaflow.core.designsystem.HairlineDivider
import com.mediaflow.core.designsystem.ScreenBackground
import com.mediaflow.core.designsystem.ScreenHeader
import com.mediaflow.core.designsystem.SearchField
import com.mediaflow.core.designsystem.SectionLabel
import com.mediaflow.core.utils.formatFileSize
import com.mediaflow.core.utils.openMediaFile
import com.mediaflow.data.local.entity.HistoryEntity
import org.koin.androidx.compose.koinViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val AUDIO_EXTS = setOf("mp3", "m4a", "aac", "opus", "ogg", "wav", "flac")

@Composable
fun HistoryScreen(
    onNavigateToHome: () -> Unit = {},
    viewModel: HistoryViewModel = koinViewModel()
) {
    val history by viewModel.history.collectAsState()
    val visible by viewModel.visibleHistory.collectAsState()
    val query by viewModel.query.collectAsState()
    var confirmClear by remember { mutableStateOf(false) }

    ScreenBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenHeader(
                title = "History",
                subtitle = if (history.isEmpty()) "Everything you've downloaded."
                else "${history.size} ${if (history.size == 1) "download" else "downloads"}",
                onBack = onNavigateToHome,
                actions = {
                    if (history.isNotEmpty()) {
                        CircleIconButton(
                            icon = Icons.Rounded.DeleteSweep,
                            contentDescription = "Clear all",
                            onClick = { confirmClear = true }
                        )
                    }
                }
            )

            if (history.isEmpty()) {
                EmptyState(
                    icon = Icons.Rounded.History,
                    title = "Nothing here yet",
                    message = "Completed downloads will appear here.",
                    modifier = Modifier.weight(1f)
                )
            } else {
                SearchField(
                    value = query,
                    onValueChange = viewModel::onQueryChange,
                    placeholder = "Search title, source or format",
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                if (visible.isEmpty()) {
                    EmptyState(
                        icon = Icons.Rounded.SearchOff,
                        title = "No results",
                        message = "Nothing matches \"$query\".",
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    HistoryList(visible, Modifier.weight(1f))
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear history?") },
            text = { Text("This removes the list only. Your downloaded files stay on the device.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearAll()
                    confirmClear = false
                }) { Text("Clear all", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun HistoryList(entries: List<HistoryEntity>, modifier: Modifier = Modifier) {
    val groups = remember(entries) { entries.groupBy { startOfDay(it.completedAt) } }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.Top
    ) {
        groups.forEach { (day, dayEntries) ->
            item(key = "header-$day") {
                SectionLabel(dayLabel(day), Modifier.padding(top = 24.dp, bottom = 4.dp))
            }
            items(dayEntries, key = { it.id }) { entry -> HistoryItem(entry) }
        }
    }
}

@Composable
private fun HistoryItem(entry: HistoryEntity) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val isAudio = entry.ext.lowercase() in AUDIO_EXTS
    val time = remember(entry.completedAt) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(entry.completedAt))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            // Tocar abre o arquivo no player/galeria do sistema
            .clickable(role = Role.Button) { openMediaFile(context, entry.outputPath) }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = if (isAudio) Icons.Rounded.MusicNote else Icons.Rounded.Movie,
                contentDescription = null,
                tint = cs.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp).size(22.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${entry.sourceName} • ${entry.quality} • ${entry.ext.uppercase()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    // Antes mostrava a URI crua do MediaStore (content://media/...)
                    formatFileSize(entry.fileSize),
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant.copy(alpha = 0.65f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(time, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
        }
        HairlineDivider()
    }
}

/* ─────────  helpers de data  ───────── */

private const val DAY_MS = 86_400_000.0

private fun startOfDay(timestamp: Long): Long =
    Calendar.getInstance().apply {
        timeInMillis = timestamp
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

private fun dayLabel(dayStart: Long): String {
    val diff = ((startOfDay(System.currentTimeMillis()) - dayStart) / DAY_MS).roundToInt()
    return when (diff) {
        0 -> "Today"
        1 -> "Yesterday"
        else -> SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(dayStart))
    }
}
