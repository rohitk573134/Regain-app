package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.ui.FocusFlowApp
import com.example.ui.FocusRoutes
import com.example.ui.MainViewModel
import com.example.widget.FocusGlanceWidgetProvider

class MainActivity : ComponentActivity() {
    private val mainViewModel: MainViewModel by viewModels()
    private var requestedRoute by mutableStateOf<String?>(null)
    private var routeRequestNonce by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        consumeIntentRoute(intent)
        setContent {
            FocusFlowApp(
                viewModel = mainViewModel,
                requestedRoute = requestedRoute,
                routeRequestNonce = routeRequestNonce
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeIntentRoute(intent)
    }

    private fun consumeIntentRoute(intent: Intent?) {
        if (intent?.getBooleanExtra(FocusGlanceWidgetProvider.EXTRA_OPEN_FOCUS_TAB, false) == true) {
            requestedRoute = FocusRoutes.FOCUS
            routeRequestNonce += 1
        }
    }
}
