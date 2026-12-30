package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.firebase.configureAppCheck
import com.example.service.TofikWakeWordService
import com.example.ui.TofikApp
import com.example.ui.TofikViewModel
import com.example.ui.theme.TofikTheme

class MainActivity : ComponentActivity() {

    private val tofikViewModel: TofikViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or ViewModel operations.
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        setContent {
            TofikTheme {
                TofikApp(viewModel = tofikViewModel)
            }
        }

        handleWakeIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWakeIntent(intent)
    }

    private fun handleWakeIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(TofikWakeWordService.EXTRA_WAKE_TRIGGERED, false) == true) {
            val command = intent.getStringExtra(TofikWakeWordService.EXTRA_WAKE_COMMAND).orEmpty()
            intent.removeExtra(TofikWakeWordService.EXTRA_WAKE_TRIGGERED)
            intent.removeExtra(TofikWakeWordService.EXTRA_WAKE_COMMAND)
            tofikViewModel.handleWakeWordTrigger(command)
        }
    }
}
