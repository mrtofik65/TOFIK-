package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.LanguageMode
import com.example.ui.screens.CommandsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VoiceHomeScreen
import com.example.ui.theme.DeepForestSurface
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.MintNeon
import com.example.ui.theme.ObsidianBg

private enum class TofikTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    VOICE("voice", "Voice", Icons.Rounded.Mic, Icons.Outlined.Mic),
    COMMANDS("commands", "Commands", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    HISTORY("history", "History", Icons.Rounded.History, Icons.Outlined.History),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

@Composable
fun TofikApp(viewModel: TofikViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val history by viewModel.historyMessages.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    val singlePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshPermissionsAndSystemState()
        val lastRequested = lastSinglePermission
        if (lastRequested != null) {
            viewModel.onPermissionResult(lastRequested, granted)
        }
    }

    val multiPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { resultMap ->
        resultMap.forEach { (perm, granted) ->
            viewModel.onPermissionResult(perm, granted)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionsAndSystemState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.RequestPermission -> {
                    lastSinglePermission = event.permission
                    singlePermissionLauncher.launch(event.permission)
                }
                is UiEvent.RequestMultiplePermissions -> {
                    multiPermissionLauncher.launch(event.permissions)
                }
                is UiEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.text)
                }
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val navigateToTab: (TofikTab) -> Unit = { tab ->
        navController.navigate(tab.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = DeepForestSurface,
                        tonalElevation = 4.dp
                    ) {
                        TofikTab.entries.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelLarge) },
                                modifier = Modifier.testTag("nav_${tab.route}"),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MintNeon,
                                    selectedTextColor = MintNeon,
                                    indicatorColor = EmeraldContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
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
                if (useRail) {
                    NavigationRail(
                        containerColor = DeepForestSurface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        TofikTab.entries.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_${tab.route}"),
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MintNeon,
                                    selectedTextColor = MintNeon,
                                    indicatorColor = EmeraldContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = TofikTab.VOICE.route,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(TofikTab.VOICE.route) {
                        VoiceHomeScreen(
                            uiState = uiState,
                            onMicClick = viewModel::onMicButtonPressed,
                            onSubmitText = viewModel::processUserInput,
                            onCycleLanguage = {
                                val modes = LanguageMode.entries
                                val next = modes[(modes.indexOf(uiState.settings.languageMode) + 1) % modes.size]
                                viewModel.setLanguageMode(next)
                            },
                            onReplayReply = viewModel::replayLatestReply,
                            onStopAudio = viewModel::stopAllAudio,
                            onConfirmAction = viewModel::confirmPendingAction,
                            onCancelAction = viewModel::cancelPendingAction,
                            onToggleTorch = viewModel::toggleTorch,
                            onMediaPrev = viewModel::mediaPrev,
                            onMediaPlayPause = viewModel::mediaPlayPause,
                            onMediaNext = viewModel::mediaNext,
                            onVolumeDown = viewModel::volumeDown,
                            onToggleMute = viewModel::toggleMute,
                            onVolumeUp = viewModel::volumeUp,
                            onOpenAccessibilitySettings = viewModel::openAccessibilitySettings
                        )
                    }
                    composable(TofikTab.COMMANDS.route) {
                        CommandsScreen(
                            onRunCommand = { cmd ->
                                navigateToTab(TofikTab.VOICE)
                                viewModel.processUserInput(cmd)
                            }
                        )
                    }
                    composable(TofikTab.HISTORY.route) {
                        HistoryScreen(
                            messages = history,
                            onSpeakMessage = viewModel::speakMessage,
                            onDeleteMessage = viewModel::deleteHistoryMessage,
                            onClearAll = viewModel::clearHistory,
                            onGoToVoice = { navigateToTab(TofikTab.VOICE) }
                        )
                    }
                    composable(TofikTab.SETTINGS.route) {
                        SettingsScreen(
                            uiState = uiState,
                            onLanguageChange = viewModel::setLanguageMode,
                            onAiEngineChange = viewModel::setAiEngineMode,
                            onContinuousChange = viewModel::setContinuousConversation,
                            onAutoSpeakChange = viewModel::setAutoSpeakReplies,
                            onWakeWordChange = viewModel::setWakeWordEnabled,
                            onSelectVoice = viewModel::selectVoice,
                            onSpeechRateChange = viewModel::setSpeechRate,
                            onSpeechPitchChange = viewModel::setSpeechPitch,
                            onTestVoice = viewModel::testHindiVoice,
                            onRequestPermission = { perm ->
                                lastSinglePermission = perm
                                singlePermissionLauncher.launch(perm)
                            },
                            onOpenAccessibilitySettings = viewModel::openAccessibilitySettings,
                            onOpenBatterySettings = viewModel::openBatteryOptimizationSettings,
                            onOpenAppSettings = viewModel::openAppInfoSettings,
                            onClearHistory = viewModel::clearHistory
                        )
                    }
                }
            }
        }
    }
}

private var lastSinglePermission: String? = null
