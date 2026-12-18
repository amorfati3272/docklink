package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.DockViewModel
import com.example.ui.components.rememberIsAndroidTv
import com.example.ui.screens.DockScreen
import com.example.ui.screens.ShortcutsScreen
import com.example.ui.screens.StreamScreen
import com.example.ui.screens.WebHubScreen
import com.example.ui.theme.DockLinkTheme
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCyan

private enum class DockDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DOCK("dock", R.string.nav_dock, Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    STREAM("stream", R.string.nav_stream, Icons.Filled.LiveTv, Icons.Outlined.LiveTv),
    WEB_HUB("web_hub", R.string.nav_web_hub, Icons.Filled.Hub, Icons.Outlined.Hub),
    SHORTCUTS("shortcuts", R.string.nav_shortcuts, Icons.Filled.Apps, Icons.Outlined.Apps)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(ObsidianBg.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(ObsidianBg.toArgb())
        )
        setContent {
            DockLinkTheme(darkTheme = true) {
                DockLinkApp(
                    onKeepScreenOnChanged = { keepOn ->
                        if (keepOn) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun DockLinkApp(
    onKeepScreenOnChanged: (Boolean) -> Unit,
    viewModel: DockViewModel = viewModel()
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: DockDestination.DOCK.route

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val savedDevices by viewModel.savedDevices.collectAsStateWithLifecycle()
    val shortcuts by viewModel.shortcuts.collectAsStateWithLifecycle()
    val sessionLogs by viewModel.sessionLogs.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val adbState by viewModel.adbConnectionState.collectAsStateWithLifecycle()
    val connectedEndpoint by viewModel.connectedEndpoint.collectAsStateWithLifecycle()
    val adbLastError by viewModel.adbLastError.collectAsStateWithLifecycle()
    val streamTelemetry by viewModel.streamTelemetry.collectAsStateWithLifecycle()
    val isMdnsScanning by viewModel.isMdnsScanning.collectAsStateWithLifecycle()
    val discoveredServices by viewModel.discoveredServices.collectAsStateWithLifecycle()
    val isWebHubRunning by viewModel.isWebHubRunning.collectAsStateWithLifecycle()
    val webHubActivePort by viewModel.webHubActivePort.collectAsStateWithLifecycle()
    val webHubClientCount by viewModel.webHubClientCount.collectAsStateWithLifecycle()
    val webHubLastError by viewModel.webHubLastError.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    // Runtime notification permission request for Android 13+ Foreground Service notification
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        viewModel.toggleWebHub()
    }

    LaunchedEffect(settings.keepScreenOn) {
        onKeepScreenOnChanged(settings.keepScreenOn)
    }

    LaunchedEffect(uiState.statusBanner) {
        val msg = uiState.statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val isTv = rememberIsAndroidTv()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = isTv || maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        DockDestination.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = SignalCyan,
                                    selectedTextColor = SignalCyan,
                                    indicatorColor = SignalCyan.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier.testTag("nav_tab_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        DockDestination.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag("nav_rail_${dest.route}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .padding(
                            horizontal = if (isTv) 24.dp else 0.dp,
                            vertical = if (isTv) 12.dp else 0.dp
                        )
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = DockDestination.DOCK.route
                    ) {
                        composable(DockDestination.DOCK.route) {
                            DockScreen(
                                uiState = uiState,
                                savedDevices = savedDevices,
                                adbState = adbState,
                                connectedEndpoint = connectedEndpoint,
                                adbLastError = adbLastError,
                                streamTelemetry = streamTelemetry,
                                isMdnsScanning = isMdnsScanning,
                                discoveredServices = discoveredServices,
                                isWebHubRunning = isWebHubRunning,
                                isTv = isTv,
                                onSelectMode = viewModel::selectRemoteMode,
                                onOpenStream = { navigateTo(DockDestination.STREAM.route) },
                                onToggleMdnsScan = viewModel::toggleMdnsDiscovery,
                                onAddDevice = viewModel::addOrUpdateDevice,
                                onImportDiscovered = viewModel::importDiscoveredService,
                                onConnectDevice = viewModel::connectAdb,
                                onDisconnectAdb = viewModel::disconnectAdb,
                                onDeleteDevice = viewModel::deleteDevice,
                                onRunShellCommand = viewModel::runAdbShellCommand,
                                onResetVirtualDisplay = viewModel::resetVirtualDisplay
                            )
                        }

                        composable(DockDestination.STREAM.route) {
                            StreamScreen(
                                uiState = uiState,
                                streamTelemetry = streamTelemetry,
                                connectedEndpoint = connectedEndpoint,
                                lowLatencyDecoder = settings.lowLatencyDecoder,
                                onAttachSurface = viewModel::attachVideoSurface,
                                onStartStream = viewModel::startStreamSession,
                                onStopStream = viewModel::stopStreamSession,
                                onSelectMode = viewModel::selectRemoteMode,
                                onUpdateConfig = viewModel::updateStreamConfig,
                                onSetLowLatency = viewModel::setLowLatencyDecoder,
                                onSendTouch = viewModel::sendRemoteTouch,
                                onSendKey = viewModel::sendRemoteKey,
                                onSendText = viewModel::sendRemoteText,
                                onTogglePower = viewModel::toggleTargetScreenPower
                            )
                        }

                        composable(DockDestination.WEB_HUB.route) {
                            WebHubScreen(
                                uiState = uiState,
                                settings = settings,
                                isRunning = isWebHubRunning,
                                activePort = webHubActivePort,
                                clientCount = webHubClientCount,
                                lastError = webHubLastError,
                                sessionLogs = sessionLogs,
                                onToggleHub = {
                                    if (!isWebHubRunning && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        viewModel.toggleWebHub()
                                    }
                                },
                                onUpdatePort = viewModel::updateWebHubPort,
                                onRotatePin = viewModel::rotateWebHubPin,
                                onSetKeepScreenOn = viewModel::setKeepScreenOn,
                                onClearLogs = viewModel::clearLogs
                            )
                        }

                        composable(DockDestination.SHORTCUTS.route) {
                            ShortcutsScreen(
                                uiState = uiState,
                                settings = settings,
                                shortcuts = shortcuts,
                                onLaunchShortcut = viewModel::launchShortcut,
                                onProbeHost = viewModel::probeShortcutHost,
                                onUpdateSunshineEndpoint = viewModel::updateSunshineEndpoint,
                                onAddCustomShortcut = viewModel::addCustomShortcut,
                                onDeleteCustomShortcut = viewModel::deleteCustomShortcut,
                                onRefreshEnvironment = viewModel::refreshEnvironment
                            )
                        }
                    }
                }
            }
        }
    }
}
