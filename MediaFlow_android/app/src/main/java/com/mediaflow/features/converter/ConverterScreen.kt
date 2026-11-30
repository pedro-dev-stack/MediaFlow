package com.mediaflow.features.converter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material.icons.rounded.Tune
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
fun ConverterScreen(onNavigateToHome: () -> Unit) {
    val cs = MaterialTheme.colorScheme

    ScreenBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp)
        ) {
            ScreenHeader(
                title = stringResource(R.string.converter_title),
                subtitle = "Convert between media formats",
                onBack = onNavigateToHome
            )

            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                HeroPanel(
                    icon = Icons.Rounded.Transform,
                    title = "Select a file to convert",
                    message = "Change format, extract audio and fine-tune quality — all on your device.",
                    badge = "Coming soon"
                )

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionLabel("What's coming")
                    AppCard {
                        FeatureRow(
                            icon = Icons.Rounded.SwapHoriz,
                            title = "Format conversion",
                            description = "MP4, MKV, WebM, MP3, M4A and more"
                        )
                        Divider()
                        FeatureRow(
                            icon = Icons.Rounded.GraphicEq,
                            title = "Audio extraction",
                            description = "Pull the soundtrack out of any video",
                            tint = cs.secondary
                        )
                        Divider()
                        FeatureRow(
                            icon = Icons.Rounded.Tune,
                            title = "Quality controls",
                            description = "Bitrate, resolution and compression",
                            tint = cs.tertiary
                        )
                        Divider()
                        FeatureRow(
                            icon = Icons.Rounded.Bolt,
                            title = "FFmpeg powered",
                            description = "Fast, reliable, offline processing"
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