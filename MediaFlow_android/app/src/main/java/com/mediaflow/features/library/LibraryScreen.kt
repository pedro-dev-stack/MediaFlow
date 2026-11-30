package com.mediaflow.features.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mediaflow.R
import com.mediaflow.core.designsystem.AppCard
import com.mediaflow.core.designsystem.FeatureRow
import com.mediaflow.core.designsystem.HeroPanel
import com.mediaflow.core.designsystem.ScreenBackground
import com.mediaflow.core.designsystem.ScreenHeader
import com.mediaflow.core.designsystem.SectionLabel

@Composable
fun LibraryScreen(onNavigateToHome: () -> Unit) {
    val cs = MaterialTheme.colorScheme

    ScreenBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp)
        ) {
            ScreenHeader(
                title = stringResource(R.string.library),
                subtitle = "Everything you've saved",
                onBack = onNavigateToHome
            )

            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                HeroPanel(
                    icon = Icons.Rounded.Folder,
                    title = stringResource(R.string.library_empty),
                    message = "Downloaded videos and audio will appear here.",
                    badge = "Coming soon"
                )

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionLabel("What's coming")
                    AppCard {
                        FeatureRow(
                            icon = Icons.Rounded.VideoLibrary,
                            title = "Video & Audio tabs",
                            description = "Browse your media organized by type"
                        )
                        Divider()
                        FeatureRow(
                            icon = Icons.Rounded.Search,
                            title = "Search & sorting",
                            description = "Find anything by name, date or size",
                            tint = cs.secondary
                        )
                        Divider()
                        FeatureRow(
                            icon = Icons.Rounded.PlayArrow,
                            title = "Built-in playback",
                            description = "Play files without leaving the app",
                            tint = cs.tertiary
                        )
                        Divider()
                        FeatureRow(
                            icon = Icons.Rounded.Share,
                            title = "Quick sharing",
                            description = "Send your files in one tap"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Divider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 74.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    )
}