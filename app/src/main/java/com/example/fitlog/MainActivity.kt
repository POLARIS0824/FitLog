package com.example.fitlog

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.navigation.FitLogNavGraph
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

class MainActivity : AppCompatActivity() {
    private val app get() = application as FitLogApp

    override fun onCreate(savedInstanceState: Bundle?) {
        val launchGate = LaunchGate()
        installSplashScreen().setKeepOnScreenCondition {
            !launchGate.isReleased && launchGate.remainingMillis > 0
        }
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            delay(launchGate.remainingMillis.milliseconds)
            launchGate.release()
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { app.vaults.refresh() }
        }
        enableEdgeToEdge()
        setContent {
            FitLogTheme {
                FitLogNavGraph(
                    app = app,
                    launchGate = launchGate,
                    modifier = Modifier.semantics { testTagsAsResourceId = true },
                )
            }
        }
    }
}
