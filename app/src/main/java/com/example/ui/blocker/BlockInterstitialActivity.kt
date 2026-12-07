package com.example.ui.blocker

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.FocusFlowApplication
import com.example.MainActivity
import com.example.R
import com.example.ui.theme.FocusFlowTheme
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking

class BlockInterstitialActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                goToHomeScreen()
            }
        })

        val appName = intent.getStringExtra(EXTRA_APP_NAME) ?: "This app"
        val reasonTitle = intent.getStringExtra(EXTRA_REASON_TITLE) ?: "App Paused"
        val reasonDetail = intent.getStringExtra(EXTRA_REASON_DETAIL) ?: "Protect your attention."
        val strictMode = intent.getBooleanExtra(EXTRA_STRICT_MODE, false)
        val cooldownSec = intent.getIntExtra(EXTRA_COOLDOWN_SEC, 20)

        val app = application as FocusFlowApplication
        val themeMode = runBlocking { app.repository.getPreferencesSnapshot().themeMode }

        setContent {
            FocusFlowTheme(themeMode = themeMode) {
                BlockInterstitialScreen(
                    blockedAppName = appName,
                    reasonTitle = reasonTitle,
                    reasonDetail = reasonDetail,
                    strictModeEnabled = strictMode,
                    cooldownSeconds = cooldownSec,
                    onReturnHome = { goToHomeScreen() },
                    onOpenFocusFlow = {
                        startActivity(Intent(this, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        })
                        finish()
                    }
                )
            }
        }
    }

    private fun goToHomeScreen() {
        val home = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(home)
        finish()
    }

    companion object {
        const val EXTRA_APP_NAME = "extra_app_name"
        const val EXTRA_PACKAGE_NAME = "extra_package_name"
        const val EXTRA_REASON_TITLE = "extra_reason_title"
        const val EXTRA_REASON_DETAIL = "extra_reason_detail"
        const val EXTRA_STRICT_MODE = "extra_strict_mode"
        const val EXTRA_COOLDOWN_SEC = "extra_cooldown_sec"
    }
}

@Composable
fun BlockInterstitialScreen(
    blockedAppName: String,
    reasonTitle: String,
    reasonDetail: String,
    strictModeEnabled: Boolean,
    cooldownSeconds: Int,
    onReturnHome: () -> Unit,
    onOpenFocusFlow: () -> Unit
) {
    var breatheSeconds by remember { mutableIntStateOf(if (strictModeEnabled) cooldownSeconds else 5) }

    LaunchedEffect(breatheSeconds) {
        if (breatheSeconds > 0) {
            delay(1000L)
            breatheSeconds -= 1
        }
    }

    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 520.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_mascot_companion),
                    contentDescription = "FocusFlow mindful owl companion",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(132.dp)
                        .clip(CircleShape)
                )

                Spacer(modifier = Modifier.height(20.dp))

                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = if (strictModeEnabled) "STRICT MODE • $reasonTitle" else reasonTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "$blockedAppName is paused",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = reasonDetail,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = if (strictModeEnabled) Icons.Rounded.Lock else Icons.Rounded.SelfImprovement,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (breatheSeconds > 0) {
                                "Take a slow breath (${breatheSeconds}s)"
                            } else {
                                "Your future self thanks you for staying intentional."
                            },
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))

                Button(
                    onClick = onReturnHome,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("interstitial_return_home")
                ) {
                    Text("Return to Home Screen")
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedButton(
                    onClick = onOpenFocusFlow,
                    enabled = !strictModeEnabled || breatheSeconds == 0,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("interstitial_open_app")
                ) {
                    Text(
                        if (strictModeEnabled && breatheSeconds > 0) {
                            "Open FocusFlow (${breatheSeconds}s)"
                        } else {
                            "Open FocusFlow Dashboard"
                        }
                    )
                }
            }
        }
    }
}
