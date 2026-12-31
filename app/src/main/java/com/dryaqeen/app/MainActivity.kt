package com.dryaqeen.app

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dryaqeen.app.core.document.IncomingFileEvent
import com.dryaqeen.app.core.document.IncomingFileHandler
import com.dryaqeen.app.domain.model.UserSettings
import com.dryaqeen.app.domain.repository.SettingsRepository
import com.dryaqeen.app.presentation.components.PinkSplashScreen
import com.dryaqeen.app.presentation.navigation.DrYaqeenAppScaffold
import com.dryaqeen.app.presentation.theme.DrYaqeenTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Single-activity host enabling edge-to-edge layout, animated Pink Edition splash intro,
 * Android file-association handling (ACTION_VIEW / ACTION_SEND), and reactive
 * Light Pink / Dark Pink / Warm Rose Paper themes.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var incomingFileHandler: IncomingFileHandler

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }
        setContent {
            val settings by settingsRepository.userSettings.collectAsStateWithLifecycle(
                initialValue = UserSettings(),
            )
            var showSplash by rememberSaveable { mutableStateOf(incomingFileHandler.pendingFile.value == null) }

            DrYaqeenTheme(
                themeMode = settings.themeMode,
                motionQuality = settings.motionQuality,
            ) {
                Crossfade(targetState = showSplash, label = "splash_transition") { splash ->
                    if (splash) {
                        val (_, greeting) = com.dryaqeen.app.domain.model.WelcomeMessageEngine.currentGreeting(emptyList())
                        PinkSplashScreen(greetingText = greeting, onFinished = { showSplash = false })
                    } else {
                        DrYaqeenAppScaffold(displayMode = settings.displayMode)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action ?: return
        val uri: Uri? = when (action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
            }
            else -> null
        }
        if (uri == null) return

        // Try taking persistable read permission when offered
        if ((intent.flags and Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION) != 0) {
            runCatching {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }

        val displayName = runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        }.getOrNull()
            ?: uri.lastPathSegment?.substringAfterLast('/')
            ?: "مستند وارد"

        val mimeType = intent.type ?: runCatching { contentResolver.getType(uri) }.getOrNull()
        incomingFileHandler.enqueue(
            IncomingFileEvent(
                uriString = uri.toString(),
                displayName = displayName,
                mimeType = mimeType,
                action = if (action == Intent.ACTION_SEND) "SEND" else "VIEW",
            ),
        )
    }
}
