package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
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
            JoyguruTheme {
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
        if (intent?.getBooleanExtra(EXTRA_OPEN_SESSION, false) == true) {
            mainViewModel.selectTab(AppTab.SESSION)
            mainViewModel.finishSplash()
        }
    }

    companion object {
        const val EXTRA_OPEN_SESSION = "extra_open_session"
    }
}
