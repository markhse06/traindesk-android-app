package com.example.traindesk.data.repository

import com.example.traindesk.data.local.TokenManager
import com.example.traindesk.data.network.*
import retrofit2.Response

class UserRepository(
    private val apiService: ApiService,
    private val tokenManager: TokenManager
) {

    // 1. Регистрация тренера
    suspend fun register(request: RegisterRequest): Response<RegisterResponse> {
        return apiService.register(request)
    }

    // 2. Логин тренера с автосохранением сессии
    suspend fun login(request: LoginRequest): Result<LoginResponse> {
        return try {
            val response = apiService.login(request)
            if (response.isSuccessful && response.body() != null) {
                val loginData = response.body()!!

                // Безопасно сохраняем JWT токены и инфу о тренере
                tokenManager.saveTokens(loginData.accessToken, loginData.refreshToken)
                tokenManager.saveUserInfo(loginData.user.id, loginData.user.trainerName)

                Result.success(loginData)
            } else {
                Result.failure(Exception("Ошибка авторизации: ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // 3. Верификация почты кодом
    suspend fun verifyEmail(code: String): Response<Unit> {
        return apiService.verifyEmail(VerifyEmailRequest(code))
    }

    // 4. Запрос на сброс пароля
    suspend fun forgotPassword(email: String): Response<Unit> {
        return apiService.forgotPassword(ForgotPasswordRequest(email))
    }

    // 5. Установка нового пароля
    suspend fun resetPassword(token: String, newPassword: String): Response<Unit> {
        return apiService.resetPassword(ResetPasswordRequest(token, newPassword))
    }

    // 6. Получение защищенного профиля
    suspend fun getProfile(): Response<RegisterResponse> {
        return apiService.getProfile()
    }

    // 7. Смена пароля изнутри приложения
    suspend fun changePassword(oldPass: String, newPass: String): Response<Unit> {
        return apiService.changePassword(ChangePasswordRequest(oldPass, newPass))
    }

    // 8. Выход из аккаунта (разлогин)
    fun logout() {
        tokenManager.clear()
    }

    // Проверка текущей сессии
    fun isUserLoggedIn(): Boolean = tokenManager.isAuthorized()
}