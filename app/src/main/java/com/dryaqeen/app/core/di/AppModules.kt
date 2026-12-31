package com.dryaqeen.app.core.di

import android.content.Context
import androidx.room.Room
import com.dryaqeen.app.core.common.AppDispatchers
import com.dryaqeen.app.core.common.DefaultAppDispatchers
import com.dryaqeen.app.core.database.AiDao
import com.dryaqeen.app.core.database.DictionaryDao
import com.dryaqeen.app.core.database.DrYaqeenDatabase
import com.dryaqeen.app.core.database.FlashcardDao
import com.dryaqeen.app.core.database.LibraryDao
import com.dryaqeen.app.core.database.ReaderDao
import com.dryaqeen.app.core.database.SettingsDao
import com.dryaqeen.app.core.network.GeminiApiService
import com.dryaqeen.app.data.repository.AiRepositoryImpl
import com.dryaqeen.app.data.repository.DictionaryRepositoryImpl
import com.dryaqeen.app.data.repository.FlashcardRepositoryImpl
import com.dryaqeen.app.data.repository.LibraryRepositoryImpl
import com.dryaqeen.app.data.repository.ReaderRepositoryImpl
import com.dryaqeen.app.data.repository.SettingsRepositoryImpl
import com.dryaqeen.app.domain.repository.AiRepository
import com.dryaqeen.app.domain.repository.DictionaryRepository
import com.dryaqeen.app.domain.repository.FlashcardRepository
import com.dryaqeen.app.domain.repository.LibraryRepository
import com.dryaqeen.app.domain.repository.ReaderRepository
import com.dryaqeen.app.domain.repository.SettingsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): DrYaqeenDatabase =
        Room.databaseBuilder(
            context,
            DrYaqeenDatabase::class.java,
            DrYaqeenDatabase.DATABASE_NAME,
        )
            .addMigrations(*DrYaqeenDatabase.ALL_MIGRATIONS)
            .addCallback(DrYaqeenDatabase.DURABILITY_CALLBACK)
            .build()

    @Provides fun provideSettingsDao(db: DrYaqeenDatabase): SettingsDao = db.settingsDao()
    @Provides fun provideLibraryDao(db: DrYaqeenDatabase): LibraryDao = db.libraryDao()
    @Provides fun provideReaderDao(db: DrYaqeenDatabase): ReaderDao = db.readerDao()
    @Provides fun provideAiDao(db: DrYaqeenDatabase): AiDao = db.aiDao()
    @Provides fun provideFlashcardDao(db: DrYaqeenDatabase): FlashcardDao = db.flashcardDao()
    @Provides fun provideDictionaryDao(db: DrYaqeenDatabase): DictionaryDao = db.dictionaryDao()
    @Provides fun provideAssistantDao(db: DrYaqeenDatabase): com.dryaqeen.app.core.database.AssistantDao = db.assistantDao()
    @Provides fun provideSyncDao(db: DrYaqeenDatabase): com.dryaqeen.app.core.database.SyncDao = db.syncDao()
}

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
        explicitNulls = false
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(com.dryaqeen.app.core.ai.GeminiConfig.CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(com.dryaqeen.app.core.ai.GeminiConfig.READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(com.dryaqeen.app.core.ai.GeminiConfig.WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        // Intentionally NO HTTP body/header logging interceptor so x-goog-api-key is never logged.
        // Redact header helper is also enforced in GeminiClient diagnostic strings.
        .build()

    @Provides
    @Singleton
    fun provideGeminiApiService(
        okHttpClient: OkHttpClient,
        json: Json,
    ): GeminiApiService = Retrofit.Builder()
        .baseUrl("${com.dryaqeen.app.core.ai.GeminiConfig.DEVELOPER_API_HOST}/")
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(GeminiApiService::class.java)

    @Provides
    @Singleton
    fun provideDispatchers(): AppDispatchers = DefaultAppDispatchers()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds @Singleton abstract fun bindSettings(impl: SettingsRepositoryImpl): SettingsRepository
    @Binds @Singleton abstract fun bindLibrary(impl: LibraryRepositoryImpl): LibraryRepository
    @Binds @Singleton abstract fun bindReader(impl: ReaderRepositoryImpl): ReaderRepository
    @Binds @Singleton abstract fun bindAi(impl: AiRepositoryImpl): AiRepository
    @Binds @Singleton abstract fun bindFlashcards(impl: FlashcardRepositoryImpl): FlashcardRepository
    @Binds @Singleton abstract fun bindDictionary(impl: DictionaryRepositoryImpl): DictionaryRepository
    @Binds @Singleton abstract fun bindAssistant(impl: com.dryaqeen.app.data.repository.AssistantRepositoryImpl): com.dryaqeen.app.domain.repository.AssistantRepository
}
