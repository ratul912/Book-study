package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AppTab
import com.example.ui.JoyguruApp
import com.example.ui.MainViewModel
import com.example.ui.theme.JoyguruTheme

class MainActivity : ComponentActivity() {
    private val mainViewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)
        setContent {
            val settings by mainViewModel.settings.collectAsStateWithLifecycle()
            JoyguruTheme(
                themeMode = settings.themeMode,
                fontScaleOption = settings.fontScale,
                dynamicColor = false,
            ) {
                JoyguruApp(viewModel = mainViewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        when {
            intent?.getBooleanExtra(EXTRA_OPEN_TASKS, false) == true -> {
                mainViewModel.selectTab(AppTab.TASKS)
                mainViewModel.finishSplash()
            }
            intent?.getBooleanExtra(EXTRA_OPEN_SESSION, false) == true -> {
                mainViewModel.openSessionDetail()
                mainViewModel.finishSplash()
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_SESSION = "extra_open_session"
        const val EXTRA_OPEN_TASKS = "extra_open_tasks"
    }
}
