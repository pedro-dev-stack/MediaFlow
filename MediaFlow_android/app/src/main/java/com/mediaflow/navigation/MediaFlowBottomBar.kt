package com.mediaflow.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediaflow.core.designsystem.HairlineDivider

/**
 * Bottom bar flat: fundo sólido, linha fina no topo, indicador de 2dp acima do item ativo.
 * Downloads ativos aparecem no próprio rótulo ("Queue · 2"), sem badge.
 */
@Composable
fun MediaFlowBottomBar(
    currentRoute: String?,
    activeDownloads: Int,
    onSelect: (TopLevelDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(cs.background)
    ) {
        HairlineDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            verticalAlignment = Alignment.Top
        ) {
            TopLevelDestination.values().forEach { dest ->
                BottomBarItem(
                    destination = dest,
                    selected = dest.route == currentRoute,
                    count = if (dest == TopLevelDestination.Queue) activeDownloads else 0,
                    onClick = { onSelect(dest) }
                )
            }
        }
    }
}

@Composable
private fun RowScope.BottomBarItem(
    destination: TopLevelDestination,
    selected: Boolean,
    count: Int,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme

    val contentColor by animateColorAsState(
        targetValue = if (selected) cs.primary else cs.onSurfaceVariant,
        animationSpec = tween(200),
        label = "contentColor"
    )
    val indicatorColor by animateColorAsState(
        targetValue = if (selected) cs.primary else Color.Transparent,
        animationSpec = tween(200),
        label = "indicatorColor"
    )

    val label = if (count > 0) {
        "${destination.label} · ${if (count > 9) "9+" else count}"
    } else {
        destination.label
    }

    Column(
        modifier = Modifier
            .weight(1f)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .width(28.dp)
                .height(2.dp)
                .background(indicatorColor)
        )
        Spacer(Modifier.height(10.dp))
        Icon(
            imageVector = destination.icon,
            contentDescription = destination.label,
            tint = contentColor,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
