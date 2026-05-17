package com.example.traindesk.data.network

import com.example.traindesk.data.local.TokenManager
import okhttp3.Interceptor
import okhttp3.Response
import kotlinx.coroutines.runBlocking

class AuthInterceptor(private val tokenManager: TokenManager) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val requestBuilder = originalRequest.newBuilder()

        // 1. Подкладываем Access Token во все защищенные запросы, если он есть
        tokenManager.getAccessToken()?.let { token ->
            requestBuilder.addHeader("Authorization", "Bearer $token")
        }

        val response = chain.proceed(requestBuilder.build())

        // 2. Если сервер ответил 401 Unauthorized — токен протух, пытаемся обновиться!
        if (response.code == 401) {
            val refreshToken = tokenManager.getRefreshToken()
            if (refreshToken != null) {
                response.close() // Закрываем старый ответ

                // Синхронно запускаем корутину для сетевого запроса рефреша
                // Используем отдельный Retrofit экземпляр без этого интерцептора, чтобы избежать рекурсии
                val refreshService = retrofit2.Retrofit.Builder()
                    .baseUrl("http://10.0.2.2:8080/")
                    .addConverterFactory(retrofit2.converter.gson.GsonConverterFactory.create())
                    .build()
                    .create(ApiService::class.java)

                val newTokensResponse = runBlocking {
                    refreshService.refreshToken(RefreshRequest(refreshToken))
                }

                if (newTokensResponse.isSuccessful && newTokensResponse.body() != null) {
                    val body = newTokensResponse.body()!!

                    // Перезаписываем новые токены в шифрованные префсы
                    tokenManager.saveTokens(body.accessToken, body.refreshToken)

                    // Повторяем исходный запрос уже с новым токеном
                    val newRequest = originalRequest.newBuilder()
                        .header("Authorization", "Bearer ${body.accessToken}")
                        .build()
                    return chain.proceed(newRequest)
                } else {
                    // Если даже рефреш протух — принудительно разлогиниваем тренера
                    tokenManager.clear()
                }
            }
        }

        return response
    }
}