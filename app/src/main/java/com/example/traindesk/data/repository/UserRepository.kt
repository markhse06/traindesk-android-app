package com.example.traindesk.data.repository

import com.example.traindesk.data.local.TokenManager
import com.example.traindesk.data.local.BaseDao
import com.example.traindesk.data.network.ApiService
import com.example.traindesk.data.network.ChangePasswordRequest
import com.example.traindesk.data.network.ForgotPasswordRequest
import com.example.traindesk.data.network.LoginRequest
import com.example.traindesk.data.network.LoginResponse
import com.example.traindesk.data.network.ProfileResponse
import com.example.traindesk.data.network.RegisterRequest
import com.example.traindesk.data.network.RegisterResponse
import com.example.traindesk.data.network.ResetPasswordRequest
import com.example.traindesk.data.network.VerifyEmailRequest
import retrofit2.Response

class UserRepository(
    private val apiService: ApiService,
    private val tokenManager: TokenManager,
    private val baseDao: BaseDao
) {

    suspend fun register(request: RegisterRequest): Response<RegisterResponse> {
        return apiService.register(request)
    }

    suspend fun login(request: LoginRequest): Result<LoginResponse> {
        return try {
            val response = apiService.login(request)
            val loginData = response.body()
            if (response.isSuccessful && loginData != null) {
                val previousUserId = tokenManager.getUserId()
                if (previousUserId != null && previousUserId != loginData.user.id) {
                    baseDao.clearAllLocalData()
                }
                tokenManager.saveTokens(loginData.accessToken, loginData.refreshToken)
                tokenManager.saveUserInfo(loginData.user.id, loginData.user.trainerName)
                Result.success(loginData)
            } else {
                Result.failure(Exception(response.code().toUserAuthMessage()))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun verifyEmail(email: String, code: String): Response<Unit> {
        return apiService.verifyEmail(VerifyEmailRequest(email, code))
    }

    suspend fun forgotPassword(email: String): Response<Unit> {
        return apiService.forgotPassword(ForgotPasswordRequest(email))
    }

    suspend fun resetPassword(email: String, code: String, newPassword: String): Response<Unit> {
        return apiService.resetPassword(ResetPasswordRequest(email, code, newPassword))
    }

    suspend fun getProfile(): Response<ProfileResponse> {
        return apiService.getProfile()
    }

    suspend fun changePassword(oldPass: String, newPass: String): Response<Unit> {
        return apiService.changePassword(ChangePasswordRequest(oldPass, newPass))
    }

    suspend fun logout() {
        tokenManager.clear()
        baseDao.clearAllLocalData()
    }

    fun isUserLoggedIn(): Boolean = tokenManager.isAuthorized()

    private fun Int.toUserAuthMessage(): String = when (this) {
        400 -> "Проверьте email и пароль."
        401 -> "Неверный email или пароль."
        403 -> "Сначала подтвердите email."
        404 -> "Аккаунт с таким email не найден."
        409 -> "Пользователь с таким email уже существует."
        in 500..599 -> "Сервер временно недоступен. Попробуйте позже."
        else -> "Не удалось выполнить вход. Попробуйте еще раз."
    }
}
