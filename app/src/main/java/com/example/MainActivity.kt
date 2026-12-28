package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.feature.ai.AIAssistantViewModel
import com.example.firebase.configureAppCheck
import com.example.ui.navigation.AtharApp
import com.example.ui.theme.AtharTheme
import com.example.ui.viewmodel.AtharMainViewModel
import com.example.ui.viewmodel.PlatformViewModel

class MainActivity : ComponentActivity() {
    private val mainViewModel: AtharMainViewModel by viewModels {
        val app = application as AtharApplication
        AtharMainViewModel.Factory(app.container)
    }

    private val platformViewModel: PlatformViewModel by viewModels {
        val app = application as AtharApplication
        PlatformViewModel.Factory(app.container)
    }

    private val aiViewModel: AIAssistantViewModel by viewModels {
        val app = application as AtharApplication
        AIAssistantViewModel.Factory(app.container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            val settings by mainViewModel.settingsFlow.collectAsStateWithLifecycle()
            AtharTheme(themeMode = settings.themeMode) {
                AtharApp(
                    viewModel = mainViewModel,
                    platformViewModel = platformViewModel,
                    aiViewModel = aiViewModel
                )
            }
        }
    }
}
