package com.dryaqeen.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dryaqeen.app.domain.model.UserSettings
import com.dryaqeen.app.domain.repository.SettingsRepository
import com.dryaqeen.app.presentation.components.PinkSplashScreen
import com.dryaqeen.app.presentation.navigation.DrYaqeenAppScaffold
import com.dryaqeen.app.presentation.theme.DrYaqeenTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Single-activity host enabling edge-to-edge layout, animated Pink Edition splash intro,
 * and reactive Light Pink / Dark Pink / Warm Rose Paper themes.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var settingsRepository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by settingsRepository.userSettings.collectAsStateWithLifecycle(
                initialValue = UserSettings(),
            )
            var showSplash by rememberSaveable { mutableStateOf(true) }

            DrYaqeenTheme(themeMode = settings.themeMode) {
                Crossfade(targetState = showSplash, label = "splash_transition") { splash ->
                    if (splash) {
                        PinkSplashScreen(onFinished = { showSplash = false })
                    } else {
                        DrYaqeenAppScaffold()
                    }
                }
            }
        }
    }
}
