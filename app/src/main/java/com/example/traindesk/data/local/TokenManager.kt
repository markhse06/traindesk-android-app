package com.example.traindesk.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class TokenManager(context: Context) {

    // Создаем защищенный мастер-ключ, который будет жить в Android Keystore
    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    // Инициализируем зашифрованные настройки вместо обычных
    private val prefs: SharedPreferences = EncryptedSharedPreferences.create(
        context,
        "secure_traindesk_prefs",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    companion object {
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_TRAINER_NAME = "trainer_name"
    }

    // Сохранение токенов (данные автоматически зашифруются перед записью на диск)
    fun saveTokens(accessToken: String, refreshToken: String) {
        prefs.edit().apply {
            putString(KEY_ACCESS_TOKEN, accessToken)
            putString(KEY_REFRESH_TOKEN, refreshToken)
            apply()
        }
    }

    // Сохранение информации о тренере
    fun saveUserInfo(userId: String, trainerName: String) {
        prefs.edit().apply {
            putString(KEY_USER_ID, userId)
            putString(KEY_TRAINER_NAME, trainerName)
            apply()
        }
    }

    // Чтение токенов (дешифрация происходит автоматически "под капотом")
    fun getAccessToken(): String? = prefs.getString(KEY_ACCESS_TOKEN, null)

    fun getRefreshToken(): String? = prefs.getString(KEY_REFRESH_TOKEN, null)

    fun getUserId(): String? = prefs.getString(KEY_USER_ID, null)

    fun getTrainerName(): String? = prefs.getString(KEY_TRAINER_NAME, null)

    // Проверка авторизации
    fun isAuthorized(): Boolean {
        return getAccessToken() != null
    }

    // Безопасная очистка данных сессии
    fun clear() {
        prefs.edit().clear().apply()
    }
}