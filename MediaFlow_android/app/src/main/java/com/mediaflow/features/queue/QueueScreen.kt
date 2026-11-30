package com.mediaflow.features.queue

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.mediaflow.core.designsystem.AppCard
import com.mediaflow.core.designsystem.CircleIconButton
import com.mediaflow.core.designsystem.EmptyState
import com.mediaflow.core.designsystem.GradientButton
import com.mediaflow.core.designsystem.MediaFlowTheme
import com.mediaflow.core.designsystem.ScreenBackground
import com.mediaflow.core.designsystem.ScreenHeader
import com.mediaflow.core.designsystem.SectionLabel
import com.mediaflow.core.designsystem.StatusPill
import com.mediaflow.domain.model.DownloadJob
import com.mediaflow.domain.model.DownloadStatus
import org.koin.androidx.compose.koinViewModel

private val TERMINAL = setOf(DownloadStatus.COMPLETED, DownloadStatus.FAILED, DownloadStatus.CANCELLED)
private val RETRYABLE = setOf(DownloadStatus.FAILED, DownloadStatus.CANCELLED)

@Composable
fun QueueScreen(
    onNavigateToHome: () -> Unit = {},
    viewModel: QueueViewModel = koinViewModel()
) {
    val ui by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    ScreenBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenHeader(
                title = "Downloads",
                subtitle = when {
                    ui.isEmpty -> "Your download queue"
                    ui.active.isNotEmpty() -> "${ui.active.size} in progress · ${ui.total} total"
                    else -> "${ui.total} finished"
                },
                actions = {
                    if (ui.finished.isNotEmpty()) {
                        CircleIconButton(
                            icon = Icons.Rounded.DeleteSweep,
                            contentDescription = "Clear finished",
                            onClick = { viewModel.clearFinished() }
                        )
                    }
                }
            )

            if (ui.isEmpty) {
                EmptyState(
                    icon = Icons.Rounded.FileDownload,
                    title = "No downloads yet",
                    message = "Paste a link on Home and pick a format.",
                    modifier = Modifier.weight(1f),
                    action = {
                        GradientButton(
                            text = "Paste a link",
                            onClick = onNavigateToHome,
                            icon = Icons.Rounded.Link
                        )
                    }
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (ui.active.isNotEmpty()) {
                        item(key = "header-active") {
                            SectionLabel("In progress · ${ui.active.size}", Modifier.padding(top = 4.dp))
                        }
                        items(ui.active, key = { it.id }) { job ->
                            DownloadJobCard(
                                job = job,
                                onCancel = { viewModel.cancel(job.id) },
                                onRetry = { viewModel.retry(job.id, context) },
                                onRemove = { viewModel.remove(job.id) }
                            )
                        }
                    }
                    if (ui.finished.isNotEmpty()) {
                        item(key = "header-finished") {
                            SectionLabel("Finished · ${ui.finished.size}", Modifier.padding(top = 10.dp))
                        }
                        items(ui.finished, key = { it.id }) { job ->
                            DownloadJobCard(
                                job = job,
                                onCancel = { viewModel.cancel(job.id) },
                                onRetry = { viewModel.retry(job.id, context) },
                                onRemove = { viewModel.remove(job.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

/* ─────────────────────────  Card de download  ───────────────────────── */

@Composable
private fun DownloadJobCard(
    job: DownloadJob,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onRemove: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val extra = MediaFlowTheme.extra

    val status = job.status
    val isTerminal = status in TERMINAL
    val isCompleted = status == DownloadStatus.COMPLETED
    val isFailed = status == DownloadStatus.FAILED
    val isProcessing = status == DownloadStatus.PROCESSING

    val (statusLabel, statusColor) = when (status) {
        DownloadStatus.PENDING -> "Queued" to cs.onSurfaceVariant
        DownloadStatus.DOWNLOADING -> "Downloading" to cs.primary
        DownloadStatus.PROCESSING -> "Processing" to cs.secondary
        DownloadStatus.COMPLETED -> "Completed" to extra.success
        DownloadStatus.FAILED -> "Failed" to cs.error
        DownloadStatus.CANCELLED -> "Cancelled" to cs.onSurfaceVariant
    }

    val progressText = when (status) {
        DownloadStatus.PENDING -> "Waiting in queue"
        DownloadStatus.PROCESSING -> "Processing…"
        DownloadStatus.COMPLETED -> "100%"
        else -> "${job.progress}%"
    }

    val target = if (isCompleted) 1f else (job.progress / 100f).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(target, tween(400), label = "jobProgress")

    val barBrush: Brush = when {
        isFailed -> SolidColor(cs.error)
        isCompleted -> SolidColor(extra.success)
        status == DownloadStatus.CANCELLED -> SolidColor(cs.outline)
        else -> extra.brush()
    }

    AppCard(borderColor = if (isFailed) cs.error.copy(alpha = 0.5f) else null) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                JobThumbnail(url = job.mediaInfo.thumbnail, completed = isCompleted)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        job.mediaInfo.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${job.mediaInfo.sourceName} • ${job.format.quality} • ${job.format.ext.uppercase()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    StatusPill(statusLabel, statusColor)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(progressText, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                    if (!isTerminal) {
                        job.speed?.let {
                            Text(it, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                        }
                    }
                }
                if (isProcessing) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                        color = cs.secondary,
                        trackColor = cs.surfaceContainerHighest
                    )
                } else {
                    GradientProgressBar(progress = animatedProgress, brush = barBrush)
                }
            }

            job.error?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = cs.error)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
            ) {
                if (!isTerminal) {
                    JobAction(Icons.Rounded.Close, "Cancel", cs.onSurfaceVariant, onCancel)
                }
                if (status in RETRYABLE) {
                    JobAction(Icons.Rounded.Refresh, "Retry", cs.primary, onRetry)
                }
                if (isTerminal) {
                    JobAction(Icons.Rounded.Delete, "Remove", cs.onSurfaceVariant, onRemove)
                }
            }
        }
    }
}

@Composable
private fun JobThumbnail(url: String?, completed: Boolean) {
    val cs = MaterialTheme.colorScheme
    val extra = MediaFlowTheme.extra

    Box(
        modifier = Modifier
            .size(width = 88.dp, height = 58.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(cs.surfaceContainerHighest),
        contentAlignment = Alignment.Center
    ) {
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(Icons.Rounded.Movie, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(24.dp))
        }
        if (completed) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(extra.success),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Check, null, tint = extra.onSuccess, modifier = Modifier.size(13.dp))
            }
        }
    }
}

@Composable
private fun GradientProgressBar(progress: Float, brush: Brush, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .clip(CircleShape)
                .background(brush)
        )
    }
}

@Composable
private fun JobAction(icon: ImageVector, label: String, color: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.12f))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = color)
    }
}