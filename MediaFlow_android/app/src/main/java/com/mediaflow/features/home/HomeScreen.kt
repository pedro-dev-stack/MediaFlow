package com.mediaflow.features.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Image
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Badge
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mediaflow.R
import com.mediaflow.core.designsystem.AppCard
import com.mediaflow.core.designsystem.GradientButton
import com.mediaflow.core.designsystem.IconBadge
import com.mediaflow.core.designsystem.MediaFlowTheme
import com.mediaflow.core.designsystem.ScreenBackground
import com.mediaflow.core.designsystem.SectionLabel
import com.mediaflow.core.designsystem.CircleIconButton
import com.mediaflow.core.designsystem.shimmer
import org.koin.androidx.compose.koinViewModel

@Composable
fun HomeScreen(
    onNavigateToQueue: () -> Unit,
    onNavigateToLibrary: () -> Unit,
    onNavigateToConverter: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onDetailVisibleChange: (Boolean) -> Unit = {},
    initialUrl: String? = null,
    viewModel: HomeViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val activeCount by viewModel.activeDownloadCount.collectAsState()
    val snackbar = remember { SnackbarHostState() }

    // URL compartilhada via intent
    LaunchedEffect(initialUrl) {
        if (!initialUrl.isNullOrBlank()) {
            viewModel.onUrlChange(initialUrl)
            viewModel.extract(initialUrl)
        }
    }

    // Mensagens pontuais do ViewModel
    LaunchedEffect(Unit) {
        viewModel.events.collect { snackbar.showSnackbar(it) }
    }

    // Voltar do detalhe → volta pra Home (sem fechar o app)
    BackHandler(enabled = state.mediaInfo != null) { viewModel.resetPreview() }

    val media = state.mediaInfo

    // Avisa o NavHost para esconder a bottom bar no detalhe
    DisposableEffect(media != null) {
        onDetailVisibleChange(media != null)
        onDispose { onDetailVisibleChange(false) }
    }

    ScreenBackground(applyInsets = media == null) {
        if (media != null) {
            MediaDetailScreen(
                media = media,
                downloadDirectory = settings?.downloadDirectory ?: "",
                onStartDownload = { m, format, path -> viewModel.download(m, format, path) },
                onNavigateToQueue = {
                    viewModel.resetPreview()
                    onNavigateToQueue()
                },
                onBack = viewModel::resetPreview
            )
        } else {
            HomeContent(
                state = state,
                activeCount = activeCount,
                onUrlChange = viewModel::onUrlChange,
                onAnalyze = { viewModel.extract(state.url) },
                onNavigateToQueue = onNavigateToQueue,
                onNavigateToLibrary = onNavigateToLibrary,
                onNavigateToConverter = onNavigateToConverter,
                onNavigateToHistory = onNavigateToHistory,
                onNavigateToSettings = onNavigateToSettings
            )
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .then(if (media != null) Modifier.navigationBarsPadding().padding(bottom = 88.dp) else Modifier)
                .padding(16.dp)
        )
    }
}

@Composable
private fun HomeContent(
    state: HomeUiState,
    activeCount: Int,
    onUrlChange: (String) -> Unit,
    onAnalyze: () -> Unit,
    onNavigateToQueue: () -> Unit,
    onNavigateToLibrary: () -> Unit,
    onNavigateToConverter: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    val focus = LocalFocusManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        TopBar(onNavigateToSettings)
        Hero()

        UrlCard(
            url = state.url,
            isExtracting = state.isExtracting,
            onUrlChange = onUrlChange,
            onAnalyze = { analyze(focus, onAnalyze) }
        )

        if (state.isExtracting) ExtractionSkeleton()

        state.extractionError?.let { error ->
            ErrorCard(message = error, onRetry = { analyze(focus, onAnalyze) })
        }

        QuickAccess(
            activeCount = activeCount,
            onQueue = onNavigateToQueue,
            onLibrary = onNavigateToLibrary,
            onConvert = onNavigateToConverter,
            onHistory = onNavigateToHistory
        )

        Spacer(Modifier.height(8.dp))
    }
}

private fun analyze(focus: FocusManager, action: () -> Unit) {
    focus.clearFocus()
    action()
}

/* ─────────────────────────  Seções  ───────────────────────── */

@Composable
private fun TopBar(onSettings: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(R.mipmap.ic_launcher),
            contentDescription = "MediaFlow logo",
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(14.dp))
        )
        Spacer(Modifier.width(12.dp))
        Text(
            "MediaFlow",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f)
        )
        CircleIconButton(Icons.Rounded.Settings, "Settings", onSettings)
    }
}

@Composable
private fun Hero() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Save any media,", style = MaterialTheme.typography.headlineLarge)
        Text(
            "in a few taps.",
            style = MaterialTheme.typography.headlineLarge.copy(brush = MediaFlowTheme.extra.brush())
        )
        Text(
            "Paste a link to preview and download audio or video.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun UrlCard(
    url: String,
    isExtracting: Boolean,
    onUrlChange: (String) -> Unit,
    onAnalyze: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val clipboard = LocalClipboardManager.current

    AppCard(shape = MaterialTheme.shapes.extraLarge) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = url,
                onValueChange = onUrlChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Paste a video or audio URL") },
                leadingIcon = { Icon(Icons.Rounded.Link, null) },
                trailingIcon = {
                    if (url.isNotEmpty()) {
                        IconButton(onClick = { onUrlChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { onAnalyze() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = cs.primary,
                    unfocusedBorderColor = cs.outlineVariant,
                    focusedContainerColor = cs.surfaceContainerHigh,
                    unfocusedContainerColor = cs.surfaceContainerHigh
                )
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilledTonalButton(
                    onClick = {
                        val text = clipboard.getText()?.text?.trim() ?: return@FilledTonalButton
                        if (text.startsWith("http")) onUrlChange(text)
                    },
                    modifier = Modifier.height(54.dp),
                    shape = MaterialTheme.shapes.large
                ) {
                    Icon(Icons.Rounded.ContentPaste, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Paste")
                }
                GradientButton(
                    text = if (isExtracting) "Analyzing…" else "Analyze",
                    onClick = onAnalyze,
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Search,
                    enabled = url.isNotBlank(),
                    loading = isExtracting
                )
            }
        }
    }
}

@Composable
private fun ErrorCard(message: String, onRetry: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    AppCard(
        containerColor = cs.errorContainer.copy(alpha = 0.30f),
        borderColor = cs.error.copy(alpha = 0.45f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            IconBadge(Icons.Rounded.Warning, tint = cs.error)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Extraction failed", style = MaterialTheme.typography.titleSmall, color = cs.onErrorContainer)
                Text(message, style = MaterialTheme.typography.bodySmall, color = cs.onErrorContainer)
            }
            TextButton(onClick = onRetry) { Text("Retry") }
        }
    }
}

@Composable
private fun QuickAccess(
    activeCount: Int,
    onQueue: () -> Unit,
    onLibrary: () -> Unit,
    onConvert: () -> Unit,
    onHistory: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val extra = MediaFlowTheme.extra

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionLabel("Quick access")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuickTile(
                title = "Queue",
                subtitle = if (activeCount > 0) "$activeCount active" else "No active downloads",
                icon = Icons.Rounded.FileDownload,
                tint = cs.primary,
                badgeCount = activeCount,
                onClick = onQueue,
                modifier = Modifier.weight(1f)
            )
            QuickTile(
                title = "Library",
                subtitle = "Your files",
                icon = Icons.Rounded.VideoLibrary,
                tint = cs.secondary,
                onClick = onLibrary,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuickTile(
                title = "Convert",
                subtitle = "Change formats",
                icon = Icons.Rounded.Transform,
                tint = cs.tertiary,
                onClick = onConvert,
                modifier = Modifier.weight(1f)
            )
            QuickTile(
                title = "History",
                subtitle = "Past downloads",
                icon = Icons.Rounded.History,
                tint = extra.warning,
                onClick = onHistory,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun QuickTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeCount: Int = 0
) {
    AppCard(modifier = modifier, onClick = onClick) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                IconBadge(icon, tint = tint)
                if (badgeCount > 0) {
                    Badge(containerColor = MaterialTheme.colorScheme.primary) { Text("$badgeCount") }
                }
            }
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ExtractionSkeleton() {
    AppCard {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).shimmer())
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.fillMaxWidth(0.75f).height(20.dp).clip(MaterialTheme.shapes.small).shimmer())
            Box(Modifier.fillMaxWidth(0.4f).height(14.dp).clip(MaterialTheme.shapes.small).shimmer())
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(2) {
                    Box(Modifier.weight(1f).height(40.dp).clip(MaterialTheme.shapes.medium).shimmer())
                }
            }
            Box(Modifier.fillMaxWidth().height(52.dp).clip(MaterialTheme.shapes.large).shimmer())
        }
    }
}