package com.example.ui

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SessionScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.TimerEditorSheet

private data class NavDestination(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val navDestinations = listOf(
    NavDestination(AppTab.HOME, R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    NavDestination(AppTab.SESSION, R.string.nav_session, Icons.Filled.Timer, Icons.Outlined.Timer, "nav_session"),
    NavDestination(AppTab.HISTORY, R.string.nav_history, Icons.Filled.History, Icons.Outlined.History, "nav_history"),
    NavDestination(AppTab.SETTINGS, R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings"),
)

@Composable
fun JoyguruApp(viewModel: MainViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val showSplash by viewModel.showSplash.collectAsStateWithLifecycle()
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val timers by viewModel.timers.collectAsStateWithLifecycle()
    val historyGroups by viewModel.historyGroups.collectAsStateWithLifecycle()
    val todaySavedTotalMs by viewModel.todaySavedTotalMs.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val sessionSnapshot by viewModel.sessionSnapshot.collectAsStateWithLifecycle()
    val liveRemainingMs by viewModel.liveRemainingMs.collectAsStateWithLifecycle()
    val liveStopwatchMs by viewModel.liveStopwatchMs.collectAsStateWithLifecycle()
    val graceRemainingSeconds by viewModel.graceRemainingSeconds.collectAsStateWithLifecycle()
    val editorVisible by viewModel.editorVisible.collectAsStateWithLifecycle()
    val editingTimer by viewModel.editingTimer.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    var notificationGranted by remember { mutableStateOf(isNotificationGranted(context)) }
    var exactAlarmAllowed by remember { mutableStateOf(isExactAlarmAllowed(context)) }
    var fullScreenIntentAllowed by remember { mutableStateOf(isFullScreenIntentAllowed(context)) }
    var batteryOptimizationIgnored by remember { mutableStateOf(isBatteryOptimizationIgnored(context)) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationGranted = granted
        if (!granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Keep UI graceful; user can also open settings from Settings screen
        }
    }

    val requestNotification: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (isNotificationGranted(context)) {
                notificationGranted = true
            } else {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            runCatching {
                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
                context.startActivity(intent)
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationGranted = isNotificationGranted(context)
                exactAlarmAllowed = isExactAlarmAllowed(context)
                fullScreenIntentAllowed = isFullScreenIntentAllowed(context)
                batteryOptimizationIgnored = isBatteryOptimizationIgnored(context)
                viewModel.refreshLocalDate()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearToastMessage()
    }

    LaunchedEffect(sessionSnapshot.lastCompletedAutoStartNotice) {
        val notice = sessionSnapshot.lastCompletedAutoStartNotice ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(notice)
        viewModel.clearSessionNotice()
    }

    if (showSplash) {
        SplashScreen(
            onFinished = {
                viewModel.finishSplash()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !isNotificationGranted(context)) {
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
        )
        return
    }

    // Back press on secondary tabs returns cleanly to Home
    if (currentTab != AppTab.HOME) {
        BackHandler { viewModel.selectTab(AppTab.HOME) }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        navDestinations.forEach { dest ->
                            val selected = currentTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        navDestinations.forEach { dest ->
                            val selected = currentTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    val contentModifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp)

                    when (currentTab) {
                        AppTab.HOME -> HomeScreen(
                            timers = timers,
                            todaySavedTotalMs = todaySavedTotalMs,
                            sessionSnapshot = sessionSnapshot,
                            liveRemainingMs = liveRemainingMs,
                            liveStopwatchMs = liveStopwatchMs,
                            notificationPermissionGranted = notificationGranted,
                            onRequestNotificationPermission = requestNotification,
                            onAddTimer = viewModel::openAddTimer,
                            onEditTimer = viewModel::openEditTimer,
                            onDeleteTimer = viewModel::deleteTimer,
                            onMoveUp = viewModel::moveTimerUp,
                            onMoveDown = viewModel::moveTimerDown,
                            onStartSession = viewModel::startSession,
                            onOpenSession = { viewModel.selectTab(AppTab.SESSION) },
                            onPauseSession = viewModel::pauseSession,
                            onResumeSession = viewModel::resumeSession,
                            onStopAlarm = viewModel::stopAlarmOnly,
                            modifier = contentModifier,
                        )
                        AppTab.SESSION -> SessionScreen(
                            snapshot = sessionSnapshot,
                            liveRemainingMs = liveRemainingMs,
                            liveStopwatchMs = liveStopwatchMs,
                            graceRemainingSeconds = graceRemainingSeconds,
                            settings = settings,
                            timerCount = timers.size,
                            totalPlannedSessionMs = timers.sumOf { it.durationMinutes } * 60_000L,
                            todaySavedTotalMs = todaySavedTotalMs,
                            onStartSession = viewModel::startSession,
                            onGoHome = { viewModel.selectTab(AppTab.HOME) },
                            onPause = viewModel::pauseSession,
                            onResume = viewModel::resumeSession,
                            onExtend = viewModel::extendTimer,
                            onStopAlarmOnly = viewModel::stopAlarmOnly,
                            onStopSession = viewModel::stopSession,
                            onDismissSummary = viewModel::dismissCompletedSummary,
                            modifier = contentModifier,
                        )
                        AppTab.HISTORY -> HistoryScreen(
                            historyGroups = historyGroups,
                            todayTotalMs = todaySavedTotalMs + if (sessionSnapshot.isSessionActiveOrPaused) liveStopwatchMs else 0L,
                            onClearHistory = viewModel::clearAllHistory,
                            modifier = contentModifier,
                        )
                        AppTab.SETTINGS -> SettingsScreen(
                            settings = settings,
                            notificationPermissionGranted = notificationGranted,
                            exactAlarmAllowed = exactAlarmAllowed,
                            fullScreenIntentAllowed = fullScreenIntentAllowed,
                            batteryOptimizationIgnored = batteryOptimizationIgnored,
                            onAlarmSoundChanged = viewModel::setAlarmSoundEnabled,
                            onAlarmToneSelected = viewModel::setAlarmTone,
                            onVibrationChanged = viewModel::setVibrationEnabled,
                            onAutoAdvanceChanged = viewModel::setAutoAdvanceBehavior,
                            onRequestNotificationPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationGranted) {
                                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    runCatching {
                                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        }
                                        context.startActivity(intent)
                                    }
                                }
                            },
                            onClearHistory = viewModel::clearAllHistory,
                            modifier = contentModifier,
                        )
                    }
                }
            }
        }
    }

    if (editorVisible) {
        TimerEditorSheet(
            editingTimer = editingTimer,
            onDismiss = viewModel::dismissEditor,
            onSave = viewModel::saveTimer,
        )
    }
}

private fun isNotificationGranted(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
}

private fun isExactAlarmAllowed(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        am?.canScheduleExactAlarms() == true
    } else {
        true
    }
}

private fun isFullScreenIntentAllowed(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.canUseFullScreenIntent() == true
    } else {
        true
    }
}

private fun isBatteryOptimizationIgnored(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    return pm?.isIgnoringBatteryOptimizations(context.packageName) == true
}
