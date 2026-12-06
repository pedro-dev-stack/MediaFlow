package com.mediaflow.features.settings

import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediaflow.R
import com.mediaflow.core.designsystem.HairlineDivider
import com.mediaflow.core.designsystem.ScreenBackground
import com.mediaflow.core.designsystem.ScreenHeader
import com.mediaflow.core.designsystem.SectionLabel
import com.mediaflow.core.designsystem.UnderlineTab
import org.koin.androidx.compose.koinViewModel

@Composable
fun SettingsScreen(
    onNavigateToHome: () -> Unit = {},
    viewModel: SettingsViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsState()
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current

    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.let { treeUriToPath(it) }?.let { viewModel.setDownloadDirectory(it) }
    }

    ScreenBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp)
        ) {
            ScreenHeader(
                title = "Settings",
                subtitle = "Customize how MediaFlow looks and behaves."
            )

            Column(verticalArrangement = Arrangement.spacedBy(32.dp)) {
                SettingsSection("Storage") {
                    SettingRow(
                        icon = Icons.Rounded.Folder,
                        title = "Download folder",
                        subtitle = state.downloadDirectory.ifEmpty { "Default Downloads folder" },
                        onClick = { folderPicker.launch(null) }
                    ) {
                        Icon(Icons.Rounded.ChevronRight, null, tint = cs.onSurfaceVariant)
                    }
                }

                SettingsSection("Appearance") {
                    ThemeSelector(
                        selected = state.theme,
                        onSelect = { viewModel.setTheme(it) }
                    )
                }

                SettingsSection("Downloads") {
                    SettingRow(
                        icon = Icons.Rounded.Speed,
                        title = "Concurrent downloads",
                        subtitle = "Maximum simultaneous downloads"
                    ) {
                        Stepper(
                            value = state.maxConcurrentDownloads,
                            min = SettingsViewModel.MIN_CONCURRENT,
                            max = SettingsViewModel.MAX_CONCURRENT,
                            onChange = { viewModel.setMaxConcurrentDownloads(it) }
                        )
                    }
                    SettingsDivider()
                    SettingRow(
                        icon = Icons.Rounded.Notifications,
                        title = "Notifications",
                        subtitle = "Progress and completion alerts"
                    ) {
                        Switch(
                            checked = state.notificationsEnabled,
                            onCheckedChange = { viewModel.setNotificationsEnabled(it) },
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = cs.primary,
                                checkedThumbColor = cs.onPrimary
                            )
                        )
                    }
                }

                SettingsSection("About") {
                    SettingRow(
                        icon = Icons.Rounded.Info,
                        title = "Version",
                        subtitle = null
                    ) {
                        Text("1.0.0", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                    }
                    SettingsDivider()
                    SettingRow(
                        icon = Icons.Rounded.Bolt,
                        title = "About",
                        subtitle = null
                    ) {
                        Text("MediaFlow", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                    }
                    SettingsDivider()
                    SocialLinkRow(
                        painter = painterResource(R.drawable.ic_instagram),
                        title = "Instagram",
                        subtitle = "@pedro.stack",
                        onClick = { openUrl(context, "https://www.instagram.com/pedro.stack?utm_source=ig_web_button_share_sheet&lqvp=ZDNlZDc0MzIxNw==") }
                    )
                    SettingsDivider()
                    SocialLinkRow(
                        painter = painterResource(R.drawable.ic_github),
                        title = "GitHub",
                        subtitle = "pedro-dev-stack",
                        onClick = { openUrl(context, "https://github.com/pedro-dev-stack") }
                    )
                }
            }
        }
    }
}

/* ─────────────────────────  Blocos reutilizáveis  ───────────────────────── */

/** Seção: rótulo + linhas separadas por hairlines (sem card). */
@Composable
private fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        SectionLabel(title, Modifier.padding(horizontal = 20.dp))
        Spacer(Modifier.height(8.dp))
        SettingsDivider()
        Column(content = content)
        SettingsDivider()
    }
}

@Composable
private fun SettingsDivider() {
    HairlineDivider(Modifier.padding(horizontal = 20.dp))
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        trailing()
    }
}

@Composable
private fun SocialLinkRow(
    painter: Painter,
    title: String,
    subtitle: String?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            painter,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            Icons.Rounded.ChevronRight,
            null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

/* ─────────────────────────  Seletor de tema (abas com sublinhado)  ───────────────────────── */

private data class ThemeOption(val key: String, val label: String, val icon: ImageVector)

@Composable
private fun ThemeSelector(selected: String, onSelect: (String) -> Unit) {
    val options = listOf(
        ThemeOption("light", "Light", Icons.Rounded.LightMode),
        ThemeOption("dark", "Dark", Icons.Rounded.DarkMode),
        ThemeOption("system", "System", Icons.Rounded.SettingsBrightness)
    )
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        options.forEach { option ->
            UnderlineTab(
                label = option.label,
                selected = option.key == selected,
                onClick = { onSelect(option.key) },
                modifier = Modifier.weight(1f),
                icon = option.icon,
                role = Role.RadioButton
            )
        }
    }
}

/* ─────────────────────────  Stepper  ───────────────────────── */

@Composable
private fun Stepper(value: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        StepperButton(Icons.Rounded.Remove, "Decrease", enabled = value > min) { onChange(value - 1) }
        Text(
            text = "$value",
            modifier = Modifier.widthIn(min = 36.dp),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        StepperButton(Icons.Rounded.Add, "Increase", enabled = value < max) { onChange(value + 1) }
    }
}

@Composable
private fun StepperButton(icon: ImageVector, description: String, enabled: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .border(1.dp, if (enabled) cs.primary else cs.outlineVariant, CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = if (enabled) cs.primary else cs.onSurface.copy(alpha = 0.38f),
            modifier = Modifier.size(18.dp)
        )
    }
}

private fun openUrl(context: android.content.Context, url: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

/* ─────────────────────────  Helper  ───────────────────────── */

/**
 * `uri.path` de uma árvore SAF vem como "/tree/primary:Download" (não é um caminho real).
 * Converte "primary:Download" → "/storage/emulated/0/Download".
 */
private fun treeUriToPath(uri: Uri): String? {
    val docId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
        ?: return uri.path
    val parts = docId.split(":", limit = 2)
    val volume = parts[0]
    val relative = parts.getOrElse(1) { "" }
    val root = if (volume.equals("primary", ignoreCase = true)) "/storage/emulated/0" else "/storage/$volume"
    return if (relative.isEmpty()) root else "$root/$relative"
}
