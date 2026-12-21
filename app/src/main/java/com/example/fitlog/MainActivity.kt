package com.example.fitlog

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.vault.AppPreferences
import com.example.fitlog.core.vault.AppThemeMode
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
            val prefs by app.appPreferences.preferences.collectAsStateWithLifecycle(
                initialValue = AppPreferences(),
            )
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (prefs.themeMode) {
                AppThemeMode.SYSTEM -> systemDark
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }
            LaunchedEffect(darkTheme) {
                val barStyle = if (darkTheme) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle,
                )
            }
            FitLogTheme(darkTheme = darkTheme) {
                FitLogNavGraph(
                    app = app,
                    launchGate = launchGate,
                    modifier = Modifier.semantics { testTagsAsResourceId = true },
                )
            }
        }
    }
}
