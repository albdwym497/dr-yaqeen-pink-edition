package com.dryaqeen.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dryaqeen.app.domain.model.AiConnectionMode
import com.dryaqeen.app.domain.model.DisplayMode
import com.dryaqeen.app.domain.model.InputPolicy
import com.dryaqeen.app.domain.model.MotionQuality
import com.dryaqeen.app.domain.model.NightModePreset
import com.dryaqeen.app.domain.model.ThemeMode
import com.dryaqeen.app.domain.model.UserSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "dr_yaqeen_user_prefs",
)

/**
 * Non-secret user preferences persisted with Jetpack Preferences DataStore.
 */
@Singleton
class UserPreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val NIGHT_INTENSITY = floatPreferencesKey("night_intensity")
        val NIGHT_PRESET = stringPreferencesKey("night_preset")
        val INPUT_POLICY = stringPreferencesKey("input_policy")
        val SHAPE_SNAP = booleanPreferencesKey("shape_snap")
        val AI_MODEL = stringPreferencesKey("ai_model")
        val AI_MODE = stringPreferencesKey("ai_mode")
        val PROXY_URL = stringPreferencesKey("proxy_url")
        val PREFERRED_LANG = stringPreferencesKey("preferred_lang")
        val DEFAULT_BRUSH_COLOR = longPreferencesKey("default_brush_color")
        val DEFAULT_BRUSH_SIZE = floatPreferencesKey("default_brush_size")
        val WELCOME_ENABLED = booleanPreferencesKey("welcome_enabled")
        val ADHKAR_REMINDERS = booleanPreferencesKey("adhkar_reminders")
        val STUDY_REMINDERS = booleanPreferencesKey("study_reminders")
        val POMODORO_FOCUS = intPreferencesKey("pomodoro_focus")
        val POMODORO_BREAK = intPreferencesKey("pomodoro_break")
        val MOTION_QUALITY = stringPreferencesKey("motion_quality")
        val DISPLAY_MODE = stringPreferencesKey("display_mode")
        val AUTO_SYNC = booleanPreferencesKey("auto_sync")
        val WIFI_ONLY_SYNC = booleanPreferencesKey("wifi_only_sync")
        val CELEBRATION_SOUND = booleanPreferencesKey("celebration_sound")
        val QUIET_HOURS = booleanPreferencesKey("quiet_hours")
    }

    val settingsFlow: Flow<UserSettings> = context.settingsDataStore.data.map { p ->
        UserSettings(
            themeMode = runCatching { ThemeMode.valueOf(p[Keys.THEME_MODE] ?: "LIGHT") }.getOrDefault(ThemeMode.LIGHT),
            nightModeIntensity = (p[Keys.NIGHT_INTENSITY] ?: 0.85f).coerceIn(0.35f, 1f),
            nightModePreset = runCatching { NightModePreset.valueOf(p[Keys.NIGHT_PRESET] ?: "ORIGINAL") }
                .getOrDefault(NightModePreset.ORIGINAL),
            inputPolicy = runCatching { InputPolicy.valueOf(p[Keys.INPUT_POLICY] ?: "STYLUS_DRAW_FINGER_PAN") }
                .getOrDefault(InputPolicy.STYLUS_DRAW_FINGER_PAN),
            shapeSnapEnabled = p[Keys.SHAPE_SNAP] ?: true,
            aiModel = p[Keys.AI_MODEL]?.takeIf { it.isNotBlank() } ?: "gemini-2.5-flash",
            aiConnectionMode = runCatching { AiConnectionMode.valueOf(p[Keys.AI_MODE] ?: "BYOK_DIRECT") }
                .getOrDefault(AiConnectionMode.BYOK_DIRECT),
            proxyBaseUrl = p[Keys.PROXY_URL] ?: "",
            preferredLanguage = p[Keys.PREFERRED_LANG] ?: "ar",
            defaultBrushColor = p[Keys.DEFAULT_BRUSH_COLOR] ?: 0xFF49313DL,
            defaultBrushSize = p[Keys.DEFAULT_BRUSH_SIZE] ?: 4.5f,
            welcomeMessagesEnabled = p[Keys.WELCOME_ENABLED] ?: true,
            adhkarRemindersEnabled = p[Keys.ADHKAR_REMINDERS] ?: false,
            studyRemindersEnabled = p[Keys.STUDY_REMINDERS] ?: false,
            pomodoroFocusMinutes = (p[Keys.POMODORO_FOCUS] ?: 25).coerceIn(5, 120),
            pomodoroBreakMinutes = (p[Keys.POMODORO_BREAK] ?: 5).coerceIn(1, 45),
            motionQuality = runCatching { MotionQuality.valueOf(p[Keys.MOTION_QUALITY] ?: "FULL_3D") }
                .getOrDefault(MotionQuality.FULL_3D),
            displayMode = runCatching { DisplayMode.valueOf(p[Keys.DISPLAY_MODE] ?: "AUTO") }
                .getOrDefault(DisplayMode.AUTO),
            autoSyncEnabled = p[Keys.AUTO_SYNC] ?: true,
            wifiOnlySync = p[Keys.WIFI_ONLY_SYNC] ?: true,
            celebrationSoundEnabled = p[Keys.CELEBRATION_SOUND] ?: true,
            quietHoursEnabled = p[Keys.QUIET_HOURS] ?: true,
        )
    }

    suspend fun save(settings: UserSettings) {
        context.settingsDataStore.edit { p ->
            p[Keys.THEME_MODE] = settings.themeMode.name
            p[Keys.NIGHT_INTENSITY] = settings.nightModeIntensity
            p[Keys.NIGHT_PRESET] = settings.nightModePreset.name
            p[Keys.INPUT_POLICY] = settings.inputPolicy.name
            p[Keys.SHAPE_SNAP] = settings.shapeSnapEnabled
            p[Keys.AI_MODEL] = settings.aiModel.trim().ifBlank { "gemini-2.5-flash" }
            p[Keys.AI_MODE] = settings.aiConnectionMode.name
            p[Keys.PROXY_URL] = settings.proxyBaseUrl.trim()
            p[Keys.PREFERRED_LANG] = settings.preferredLanguage
            p[Keys.DEFAULT_BRUSH_COLOR] = settings.defaultBrushColor
            p[Keys.DEFAULT_BRUSH_SIZE] = settings.defaultBrushSize
            p[Keys.WELCOME_ENABLED] = settings.welcomeMessagesEnabled
            p[Keys.ADHKAR_REMINDERS] = settings.adhkarRemindersEnabled
            p[Keys.STUDY_REMINDERS] = settings.studyRemindersEnabled
            p[Keys.POMODORO_FOCUS] = settings.pomodoroFocusMinutes.coerceIn(5, 120)
            p[Keys.POMODORO_BREAK] = settings.pomodoroBreakMinutes.coerceIn(1, 45)
            p[Keys.MOTION_QUALITY] = settings.motionQuality.name
            p[Keys.DISPLAY_MODE] = settings.displayMode.name
            p[Keys.AUTO_SYNC] = settings.autoSyncEnabled
            p[Keys.WIFI_ONLY_SYNC] = settings.wifiOnlySync
            p[Keys.CELEBRATION_SOUND] = settings.celebrationSoundEnabled
            p[Keys.QUIET_HOURS] = settings.quietHoursEnabled
        }
    }
}
