package com.dryaqeen.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.dryaqeen.app.core.database.AcademicYearEntity
import com.dryaqeen.app.core.database.AssistantDao
import com.dryaqeen.app.core.database.DictionaryDao
import com.dryaqeen.app.core.database.LibraryDao
import com.dryaqeen.app.core.database.SemesterEntity
import com.dryaqeen.app.data.local.InitialAssistantSeedData
import com.dryaqeen.app.data.local.InitialSeedData
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Application entry point configuring Hilt DI, WorkManager worker factory,
 * and idempotent seeding of subjects, verified dictionary, authentic adhkar,
 * personalized welcome messages, and achievements.
 */
@HiltAndroidApp
class DrYaqeenApp : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var libraryDao: LibraryDao
    @Inject lateinit var dictionaryDao: DictionaryDao
    @Inject lateinit var assistantDao: AssistantDao
    @Inject lateinit var settingsDao: com.dryaqeen.app.core.database.SettingsDao
    @Inject lateinit var preferences: com.dryaqeen.app.data.local.UserPreferencesDataStore

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            migrateLegacyGeminiModels()
            seedDefaultsIfEmpty()
        }
    }

    /**
     * Migrates any legacy, empty, or malformed Gemini model ID in DataStore & Room
     * (`user_settings`) to GeminiConfig.DEFAULT_PRIMARY_MODEL without touching any other
     * preference or the Android Keystore API key.
     */
    private suspend fun migrateLegacyGeminiModels() {
        runCatching { preferences.migrateLegacyModelIfNeeded() }
        runCatching {
            val row = settingsDao.getSettings()
            if (row != null) {
                val migrated = com.dryaqeen.app.core.ai.GeminiConfig.migratePrimaryModel(row.aiModel)
                if (row.aiModel != migrated) {
                    settingsDao.updateAiModel(migrated)
                }
            }
        }
    }

    private suspend fun seedDefaultsIfEmpty() {
        if (libraryDao.countYears() == 0) {
            val yearId = libraryDao.insertYear(
                AcademicYearEntity(
                    name = "السنة الدراسية الحالية",
                    semester = "الفصل الدراسي الأول",
                    sortOrder = 1,
                ),
            )
            assistantDao.insertSemester(SemesterEntity(yearId = yearId, name = "الفصل الدراسي الأول", isActive = true))
            InitialSeedData.defaultSubjects(yearId).forEach { subject ->
                libraryDao.insertSubject(subject)
            }
        }
        if (dictionaryDao.count() == 0) {
            dictionaryDao.upsertAll(InitialSeedData.initialDictionary())
        }
        if (assistantDao.countAdhkar() == 0) {
            assistantDao.insertAdhkar(InitialAssistantSeedData.defaultAdhkar())
        }
        if (assistantDao.countWelcomeMessages() == 0) {
            assistantDao.insertWelcomeMessages(InitialAssistantSeedData.defaultWelcomeMessages())
        }
        // Always run idempotent IGNORE insert so upgrades from v1.0/v1.1 receive new Ultimate badges
        assistantDao.insertAchievements(InitialAssistantSeedData.defaultAchievements())
    }
}
