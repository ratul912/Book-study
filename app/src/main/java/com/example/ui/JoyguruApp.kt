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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Settings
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.SessionPhase
import com.example.data.TaskTimerPhase
import androidx.compose.runtime.key
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BooksScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SessionScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.TaskEditorSheet
import com.example.ui.screens.TasksScreen
import com.example.ui.screens.TimerEditorSheet
import kotlinx.coroutines.delay

private data class NavDestination(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

/** Exact required order: হোম, বই, টাস্ক, ইতিহাস, সেটিংস. */
private val navDestinations = listOf(
    NavDestination(AppTab.HOME, R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    NavDestination(AppTab.BOOKS, R.string.nav_books, Icons.Filled.MenuBook, Icons.Outlined.MenuBook, "nav_books"),
    NavDestination(AppTab.TASKS, R.string.nav_tasks, Icons.Filled.CheckCircle, Icons.Outlined.CheckCircle, "nav_tasks"),
    NavDestination(AppTab.HISTORY, R.string.nav_history, Icons.Filled.History, Icons.Outlined.History, "nav_history"),
    NavDestination(AppTab.SETTINGS, R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings"),
)

@Composable
fun JoyguruApp(viewModel: MainViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val showSplash by viewModel.showSplash.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val authLoading by viewModel.authLoading.collectAsStateWithLifecycle()
    val authError by viewModel.authError.collectAsStateWithLifecycle()
    val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val showSessionDetail by viewModel.showSessionDetail.collectAsStateWithLifecycle()
    val timers by viewModel.timers.collectAsStateWithLifecycle()
    val historyGroups by viewModel.historyGroups.collectAsStateWithLifecycle()
    val todaySavedTotalMs by viewModel.todaySavedTotalMs.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val allTaskCompletions by viewModel.allTaskCompletions.collectAsStateWithLifecycle()
    val todayTaskCompletions by viewModel.todayTaskCompletions.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val sessionSnapshot by viewModel.sessionSnapshot.collectAsStateWithLifecycle()
    val liveRemainingMs by viewModel.liveRemainingMs.collectAsStateWithLifecycle()
    val liveStopwatchMs by viewModel.liveStopwatchMs.collectAsStateWithLifecycle()
    val graceRemainingSeconds by viewModel.graceRemainingSeconds.collectAsStateWithLifecycle()
    val activeTaskSnapshot by viewModel.activeTaskSnapshot.collectAsStateWithLifecycle()
    val liveTaskRemainingMs by viewModel.liveTaskRemainingMs.collectAsStateWithLifecycle()
    val liveTaskElapsedMs by viewModel.liveTaskElapsedMs.collectAsStateWithLifecycle()
    val editorVisible by viewModel.editorVisible.collectAsStateWithLifecycle()
    val editingTimer by viewModel.editingTimer.collectAsStateWithLifecycle()
    val taskEditorVisible by viewModel.taskEditorVisible.collectAsStateWithLifecycle()
    val editingTask by viewModel.editingTask.collectAsStateWithLifecycle()
    val preselectedTaskCategory by viewModel.preselectedTaskCategory.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    var notificationGranted by remember { mutableStateOf(isNotificationGranted(context)) }
    var exactAlarmAllowed by remember { mutableStateOf(isExactAlarmAllowed(context)) }
    var fullScreenIntentAllowed by remember { mutableStateOf(isFullScreenIntentAllowed(context)) }
    var batteryOptimizationIgnored by remember { mutableStateOf(isBatteryOptimizationIgnored(context)) }
    var isResumed by remember { mutableStateOf(true) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationGranted = granted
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
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isResumed = true
                    notificationGranted = isNotificationGranted(context)
                    exactAlarmAllowed = isExactAlarmAllowed(context)
                    fullScreenIntentAllowed = isFullScreenIntentAllowed(context)
                    batteryOptimizationIgnored = isBatteryOptimizationIgnored(context)
                    viewModel.refreshLocalDate()
                    // Immediately sync both Book & Task timers from authoritative wall clock!
                    viewModel.syncTimersNow()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    isResumed = false
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Lightweight UI ticker while resumed so visible digits stay smooth and never stall after screen-on
    val anyTimerRunning = sessionSnapshot.phase == SessionPhase.RUNNING ||
        sessionSnapshot.phase == SessionPhase.RINGING ||
        activeTaskSnapshot.phase == TaskTimerPhase.RUNNING

    LaunchedEffect(isResumed, anyTimerRunning) {
        if (isResumed && anyTimerRunning) {
            while (true) {
                viewModel.syncTimersNow()
                delay(500L)
            }
        }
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

    LaunchedEffect(activeTaskSnapshot.lastNotice) {
        val notice = activeTaskSnapshot.lastNotice ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(notice)
        viewModel.clearTaskNotice()
    }

    if (showSplash) {
        SplashScreen(
            onFinished = {
                viewModel.finishSplash()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !isNotificationGranted(context)) {
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    viewModel.tryAutoSignIn(context)
                }
            },
        )
        return
    }

    val activeUser = currentUser
    if (activeUser == null) {
        AuthScreen(
            isLoading = authLoading,
            errorMessage = authError,
            onGoogleSignIn = { viewModel.startGoogleSignIn(context) },
        )
        return
    }

    key(activeUser.uid) {

    // Back press handling
    when {
        currentTab == AppTab.BOOKS && showSessionDetail -> {
            BackHandler { viewModel.closeSessionDetail() }
        }
        currentTab != AppTab.HOME -> {
            BackHandler { viewModel.selectTab(AppTab.HOME) }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                    ) {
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
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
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
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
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
                                label = { Text(stringResource(dest.labelRes), maxLines = 1) },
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
                            tasks = tasks,
                            todayTaskCompletions = todayTaskCompletions,
                            activeTaskSnapshot = activeTaskSnapshot,
                            liveTaskRemainingMs = liveTaskRemainingMs,
                            liveTaskElapsedMs = liveTaskElapsedMs,
                            notificationPermissionGranted = notificationGranted,
                            onRequestNotificationPermission = requestNotification,
                            onStartSession = viewModel::startSession,
                            onOpenSession = viewModel::openSessionDetail,
                            onOpenBooks = { viewModel.selectTab(AppTab.BOOKS) },
                            onOpenTasks = { viewModel.selectTab(AppTab.TASKS) },
                            onPauseSession = viewModel::pauseSession,
                            onResumeSession = viewModel::resumeSession,
                            onStopAlarm = viewModel::stopAlarmOnly,
                            onStartTask = { task ->
                                viewModel.startTask(task)
                                viewModel.selectTab(AppTab.TASKS)
                            },
                            onPauseTask = viewModel::pauseTask,
                            onResumeTask = viewModel::resumeTask,
                            onFinishTask = viewModel::finishTask,
                            onIncrementMala = viewModel::incrementMala,
                            onAddTimer = viewModel::openAddTimer,
                            modifier = contentModifier,
                        )
                        AppTab.BOOKS -> {
                            if (showSessionDetail) {
                                SessionScreen(
                                    snapshot = sessionSnapshot,
                                    liveRemainingMs = liveRemainingMs,
                                    liveStopwatchMs = liveStopwatchMs,
                                    graceRemainingSeconds = graceRemainingSeconds,
                                    settings = settings,
                                    timerCount = timers.size,
                                    totalPlannedSessionMs = timers.sumOf { it.durationMinutes } * 60_000L,
                                    todaySavedTotalMs = todaySavedTotalMs,
                                    onStartSession = viewModel::startSession,
                                    onGoHome = viewModel::closeSessionDetail,
                                    onPause = viewModel::pauseSession,
                                    onResume = viewModel::resumeSession,
                                    onExtend = viewModel::extendTimer,
                                    onStopAlarmOnly = viewModel::stopAlarmOnly,
                                    onStopSession = viewModel::stopSession,
                                    onDismissSummary = viewModel::dismissCompletedSummary,
                                    modifier = contentModifier,
                                )
                            } else {
                                BooksScreen(
                                    timers = timers,
                                    todaySavedTotalMs = todaySavedTotalMs,
                                    sessionSnapshot = sessionSnapshot,
                                    liveRemainingMs = liveRemainingMs,
                                    liveStopwatchMs = liveStopwatchMs,
                                    onAddTimer = viewModel::openAddTimer,
                                    onEditTimer = viewModel::openEditTimer,
                                    onDeleteTimer = viewModel::deleteTimer,
                                    onMoveUp = viewModel::moveTimerUp,
                                    onMoveDown = viewModel::moveTimerDown,
                                    onStartSession = viewModel::startSession,
                                    onOpenSession = viewModel::openSessionDetail,
                                    modifier = contentModifier,
                                )
                            }
                        }
                        AppTab.TASKS -> TasksScreen(
                            tasks = tasks,
                            todayCompletions = todayTaskCompletions,
                            activeTask = activeTaskSnapshot,
                            liveRemainingMs = liveTaskRemainingMs,
                            liveElapsedMs = liveTaskElapsedMs,
                            onAddTask = viewModel::openAddTask,
                            onEditTask = viewModel::openEditTask,
                            onDeleteTask = viewModel::deleteTask,
                            onStartTask = viewModel::startTask,
                            onPauseTask = viewModel::pauseTask,
                            onResumeTask = viewModel::resumeTask,
                            onFinishTask = viewModel::finishTask,
                            onCancelActiveTask = viewModel::cancelActiveTask,
                            onIncrementMala = viewModel::incrementMala,
                            onDecrementMala = viewModel::decrementMala,
                            onQuickCompleteTask = viewModel::quickCompleteTask,
                            modifier = contentModifier,
                        )
                        AppTab.HISTORY -> HistoryScreen(
                            historyGroups = historyGroups,
                            taskCompletions = allTaskCompletions,
                            todayTotalMs = todaySavedTotalMs + if (sessionSnapshot.isSessionActiveOrPaused) liveStopwatchMs else 0L,
                            onClearHistory = viewModel::clearAllHistory,
                            modifier = contentModifier,
                        )
                        AppTab.SETTINGS -> SettingsScreen(
                            settings = settings,
                            userDisplayName = activeUser.displayName,
                            userEmail = activeUser.email,
                            cloudSyncState = cloudSyncState,
                            notificationPermissionGranted = notificationGranted,
                            exactAlarmAllowed = exactAlarmAllowed,
                            fullScreenIntentAllowed = fullScreenIntentAllowed,
                            batteryOptimizationIgnored = batteryOptimizationIgnored,
                            onSyncNow = { viewModel.syncCloudNow(silent = false) },
                            onSignOut = { viewModel.signOut(context) },
                            onThemeModeChanged = viewModel::setThemeMode,
                            onFontScaleChanged = viewModel::setFontScale,
                            onTaskRemindersEnabledChanged = viewModel::setTaskRemindersEnabled,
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

    if (taskEditorVisible) {
        TaskEditorSheet(
            editingTask = editingTask,
            preselectedCategory = preselectedTaskCategory,
            onDismiss = viewModel::dismissTaskEditor,
            onSave = viewModel::saveTask,
        )
    }
    } // end key(activeUser.uid)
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
