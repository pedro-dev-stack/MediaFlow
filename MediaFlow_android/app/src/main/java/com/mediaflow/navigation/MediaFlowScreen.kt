package com.mediaflow.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector

sealed interface MediaFlowScreen {
    val route: String

    @kotlinx.serialization.Serializable
    data object Home : MediaFlowScreen {
        override val route = "home"
    }

    @kotlinx.serialization.Serializable
    data object Queue : MediaFlowScreen {
        override val route = "queue"
    }

    @kotlinx.serialization.Serializable
    data object History : MediaFlowScreen {
        override val route = "history"
    }

    @kotlinx.serialization.Serializable
    data object Settings : MediaFlowScreen {
        override val route = "settings"
    }

    @kotlinx.serialization.Serializable
    data class MediaDetail(
        val mediaId: String
    ) : MediaFlowScreen {
        override val route = "media_detail/$mediaId"
    }

}

/** Destinos que aparecem como abas na bottom bar. O Histórico abre por cima (Home → History). */
enum class TopLevelDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    Home(MediaFlowScreen.Home.route, "Home", Icons.Rounded.Home),
    Queue(MediaFlowScreen.Queue.route, "Queue", Icons.Rounded.FileDownload),
    Settings(MediaFlowScreen.Settings.route, "Settings", Icons.Rounded.Settings)
}