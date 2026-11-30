package com.mediaflow.features.settings

import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.HorizontalDivider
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
import com.mediaflow.core.designsystem.AppCard
import com.mediaflow.core.designsystem.IconBadge
import com.mediaflow.core.designsystem.MediaFlowTheme
import com.mediaflow.core.designsystem.ScreenBackground
import com.mediaflow.core.designsystem.ScreenHeader
import com.mediaflow.core.designsystem.SectionLabel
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

            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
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
                        subtitle = "Maximum simultaneous downloads",
                        tint = cs.secondary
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
                        subtitle = "Progress and completion alerts",
                        tint = cs.tertiary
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
                        tint = cs.tertiary,
                        onClick = { openUrl(context, "https://www.instagram.com/pedro.stack?utm_source=ig_web_button_share_sheet&lqvp=ZDNlZDc0MzIxNw==") }
                    )
                    SettingsDivider()
                    SocialLinkRow(
                        painter = painterResource(R.drawable.ic_github),
                        title = "GitHub",
                        subtitle = "pedro-dev-stack",
                        tint = cs.secondary,
                        onClick = { openUrl(context, "https://github.com/pedro-dev-stack") }
                    )
                }
            }
        }
    }
}

/* ─────────────────────────  Blocos reutilizáveis  ───────────────────────── */

@Composable
private fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionLabel(title)
        AppCard(content = content)
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 74.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    )
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        IconBadge(icon, tint = tint)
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
    tint: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(painter, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        }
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

/* ─────────────────────────  Seletor de tema  ───────────────────────── */

private data class ThemeOption(val key: String, val label: String, val icon: ImageVector)

@Composable
private fun ThemeSelector(selected: String, onSelect: (String) -> Unit) {
    val options = listOf(
        ThemeOption("light", "Light", Icons.Rounded.LightMode),
        ThemeOption("dark", "Dark", Icons.Rounded.DarkMode),
        ThemeOption("system", "System", Icons.Rounded.SettingsBrightness)
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        options.forEach { option ->
            ThemeOptionItem(
                option = option,
                selected = option.key == selected,
                onClick = { onSelect(option.key) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ThemeOptionItem(
    option: ThemeOption,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val extra = MediaFlowTheme.extra
    val contentColor = if (selected) extra.onGradient else cs.onSurfaceVariant

    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .background(if (selected) extra.brush() else androidx.compose.ui.graphics.SolidColor(cs.surfaceContainerHigh))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(option.icon, null, tint = contentColor, modifier = Modifier.size(22.dp))
        Text(option.label, style = MaterialTheme.typography.labelLarge, color = contentColor)
    }
}

/* ─────────────────────────  Stepper  ───────────────────────── */

@Composable
private fun Stepper(value: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(cs.surfaceContainerHigh)
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StepperButton(Icons.Rounded.Remove, "Decrease", enabled = value > min) { onChange(value - 1) }
        Text(
            text = "$value",
            modifier = Modifier.widthIn(min = 28.dp),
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
            .size(34.dp)
            .clip(CircleShape)
            .background(if (enabled) cs.primary.copy(alpha = 0.18f) else Color.Transparent)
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