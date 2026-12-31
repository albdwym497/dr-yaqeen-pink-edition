package com.dryaqeen.app.core.security

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dryaqeen.app.core.common.AppResult
import com.dryaqeen.app.core.common.ErrorCode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.secretsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "dr_yaqeen_secure_prefs",
)

/**
 * Stores only Keystore-encrypted IV + ciphertext inside private DataStore excluded from backups.
 * Never logs, caches on disk in plaintext, or exposes keys to Room.
 */
@Singleton
class SecureApiKeyStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val crypto: KeystoreCryptoManager,
) {
    private val keyIv = stringPreferencesKey("gemini_api_key_iv")
    private val keyCipher = stringPreferencesKey("gemini_api_key_cipher")

    suspend fun saveKey(rawKey: String): AppResult<Unit> {
        val cleaned = com.dryaqeen.app.core.ai.GeminiConfig.sanitizeApiKey(rawKey)
        if (cleaned.isEmpty()) {
            return AppResult.Error("المفتاح فارغ. أدخلي مفتاح Gemini API صالحاً.", code = ErrorCode.INVALID_FORMAT)
        }
        return runCatching {
            val (iv, cipher) = crypto.encrypt(cleaned)
            context.secretsDataStore.edit { prefs ->
                prefs[keyIv] = iv
                prefs[keyCipher] = cipher
            }
            Unit
        }.fold(
            onSuccess = { AppResult.Success(Unit) },
            onFailure = { AppResult.Error("تعذر تشفير المفتاح وحفظه عبر Android Keystore.", it, ErrorCode.IO) },
        )
    }

    suspend fun getKey(): String? {
        return runCatching {
            val prefs = context.secretsDataStore.data.first()
            val iv = prefs[keyIv] ?: return null
            val cipher = prefs[keyCipher] ?: return null
            com.dryaqeen.app.core.ai.GeminiConfig.sanitizeApiKey(crypto.decrypt(iv, cipher))
                .takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    suspend fun hasKey(): Boolean =
        context.secretsDataStore.data.map { !it[keyCipher].isNullOrBlank() }.first()

    suspend fun clearKey(): AppResult<Unit> = runCatching {
        context.secretsDataStore.edit { prefs ->
            prefs.remove(keyIv)
            prefs.remove(keyCipher)
        }
        Unit
    }.fold(
        onSuccess = { AppResult.Success(Unit) },
        onFailure = { AppResult.Error("تعذر حذف المفتاح المخزن.", it, ErrorCode.IO) },
    )
}
