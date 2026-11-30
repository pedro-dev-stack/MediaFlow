package com.mediaflow

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.lifecycle.ViewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.mediaflow.core.designsystem.Theme
import com.mediaflow.core.permissions.RequestNotificationPermission
import com.mediaflow.core.permissions.StoragePermission
import com.mediaflow.core.utils.handleIntentUrl
import com.mediaflow.domain.model.DownloadStatus
import com.mediaflow.domain.usecase.ObserveDownloadsUseCase
import com.mediaflow.domain.usecase.ObserveSettingsUseCase
import com.mediaflow.features.converter.ConverterScreen
import com.mediaflow.features.history.HistoryScreen
import com.mediaflow.features.home.HomeScreen
import com.mediaflow.features.library.LibraryScreen
import com.mediaflow.features.queue.QueueScreen
import com.mediaflow.features.settings.SettingsScreen
import com.mediaflow.navigation.MediaFlowBottomBar
import com.mediaflow.navigation.MediaFlowScreen
import com.mediaflow.navigation.TopLevelDestination
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.map
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {

    private val mainViewModel: MainViewModel by viewModels()
    private val observeSettings: ObserveSettingsUseCase by inject()
    private val observeDownloads: ObserveDownloadsUseCase by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Edge-to-edge: o Theme configura barras transparentes e ícones claros/escuros
        WindowCompat.setDecorFitsSystemWindows(window, false)

        setContent {
            val settings by remember { observeSettings() }.collectAsState(initial = null)
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (settings?.theme) {
                "light" -> false
                "system" -> systemDark
                else -> true
            }

            Theme(darkTheme = darkTheme) {
                RequestNotificationPermission()
                StoragePermissionRequest()
                MediaFlowApp(mainViewModel, observeDownloads)
            }
        }

        // Só processa o intent inicial uma vez (não de novo ao girar a tela)
        if (savedInstanceState == null) handleNewIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNewIntent(intent)
    }

    private fun handleNewIntent(intent: Intent) {
        val url = handleIntentUrl(intent)
        if (url != null) {
            mainViewModel.handleSharedUrl(url)
        }
    }
}

@Composable
fun StoragePermissionRequest() {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        try {
            val activity = context as? android.app.Activity
            if (activity != null) {
                StoragePermission.request(activity)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Permissão não crítica — segue sem ela
        }
    }
}

class MainViewModel : ViewModel() {
    val sharedUrl = mutableStateOf<String?>(null)

    fun handleSharedUrl(url: String) {
        sharedUrl.value = url
    }

    fun consumeSharedUrl(): String? {
        val url = sharedUrl.value
        sharedUrl.value = null
        return url
    }
}

/* ─────────────────────────  App + Navegação  ───────────────────────── */

private val TERMINAL_STATUSES = setOf(
    DownloadStatus.COMPLETED,
    DownloadStatus.FAILED,
    DownloadStatus.CANCELLED
)

private val TOP_LEVEL_ROUTES = TopLevelDestination.values().map { it.route }.toSet()

/** Navegação entre abas: preserva estado e não empilha duplicatas. */
private fun NavController.navigateTopLevel(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun MediaFlowApp(
    viewModel: MainViewModel,
    observeDownloads: ObserveDownloadsUseCase
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val sharedUrl by viewModel.sharedUrl
    var detailVisible by remember { mutableStateOf(false) }

    val activeDownloads by remember {
        observeDownloads().map { jobs -> jobs.count { it.status !in TERMINAL_STATUSES } }
    }.collectAsState(initial = 0)

    val showBottomBar = !detailVisible && currentRoute in TOP_LEVEL_ROUTES

    // Link compartilhado com o app aberto em outra aba → vai para a Home
    LaunchedEffect(sharedUrl) {
        if (sharedUrl != null && navController.currentDestination?.route != MediaFlowScreen.Home.route) {
            navController.navigateTopLevel(MediaFlowScreen.Home.route)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // Os insets são tratados por cada tela (ScreenBackground) e pela bottom bar
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            AnimatedVisibility(
                visible = showBottomBar,
                enter = slideInVertically(tween(260)) { it } + fadeIn(tween(200)),
                exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(150))
            ) {
                MediaFlowBottomBar(
                    currentRoute = currentRoute,
                    activeDownloads = activeDownloads,
                    onSelect = { dest ->
                        if (dest.route != currentRoute) navController.navigateTopLevel(dest.route)
                    }
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = MediaFlowScreen.Home.route,
            // consumeWindowInsets evita padding duplicado da navigation bar nas telas
            modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding),
            enterTransition = {
                fadeIn(tween(240, delayMillis = 60)) +
                    scaleIn(tween(240, delayMillis = 60), initialScale = 0.97f)
            },
            exitTransition = { fadeOut(tween(100)) },
            popEnterTransition = {
                fadeIn(tween(240, delayMillis = 60)) +
                    scaleIn(tween(240, delayMillis = 60), initialScale = 0.97f)
            },
            popExitTransition = { fadeOut(tween(100)) }
        ) {
            composable(MediaFlowScreen.Home.route) {
                HomeScreen(
                    onNavigateToQueue = { navController.navigateTopLevel(MediaFlowScreen.Queue.route) },
                    onNavigateToLibrary = { navController.navigateTopLevel(MediaFlowScreen.Library.route) },
                    onNavigateToConverter = { navController.navigateTopLevel(MediaFlowScreen.Converter.route) },
                    onNavigateToHistory = {
                        navController.navigate(MediaFlowScreen.History.route) { launchSingleTop = true }
                    },
                    onNavigateToSettings = { navController.navigateTopLevel(MediaFlowScreen.Settings.route) },
                    onDetailVisibleChange = { detailVisible = it },
                    initialUrl = sharedUrl
                )
                // A Home já capturou o valor acima; agora consome para não reprocessar
                LaunchedEffect(sharedUrl) {
                    if (sharedUrl != null) viewModel.consumeSharedUrl()
                }
            }
            composable(MediaFlowScreen.Queue.route) {
                QueueScreen(
                    onNavigateToHome = { navController.navigateTopLevel(MediaFlowScreen.Home.route) }
                )
            }
            composable(MediaFlowScreen.Library.route) {
                LibraryScreen(
                    onNavigateToHome = { navController.navigateTopLevel(MediaFlowScreen.Home.route) }
                )
            }
            composable(MediaFlowScreen.Converter.route) {
                ConverterScreen(
                    onNavigateToHome = { navController.navigateTopLevel(MediaFlowScreen.Home.route) }
                )
            }
            composable(
                route = MediaFlowScreen.History.route,
                enterTransition = {
                    slideInHorizontally(tween(320)) { it / 3 } + fadeIn(tween(320))
                },
                popExitTransition = {
                    slideOutHorizontally(tween(280)) { it / 3 } + fadeOut(tween(200))
                }
            ) {
                HistoryScreen(
                    onNavigateToHome = {
                        if (!navController.popBackStack()) {
                            navController.navigateTopLevel(MediaFlowScreen.Home.route)
                        }
                    }
                )
            }
            composable(MediaFlowScreen.Settings.route) {
                SettingsScreen(
                    onNavigateToHome = { navController.navigateTopLevel(MediaFlowScreen.Home.route) }
                )
            }
        }
    }
}