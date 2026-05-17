package com.example.traindesk.data.network

import com.google.gson.annotations.SerializedName

data class CreateClientRequest(
    @SerializedName("first_name") val firstName: String,
    @SerializedName("last_name") val lastName: String,
    @SerializedName("height") val height: Double, // в Go float64
    @SerializedName("weight") val weight: Double, // в Go float64
    @SerializedName("goal") val goal: String
)

data class ClientResponse(
    @SerializedName("id") val id: String,
    @SerializedName("user_id") val userId: String,
    @SerializedName("first_name") val firstName: String,
    @SerializedName("last_name") val lastName: String,
    @SerializedName("height") val height: Double,
    @SerializedName("weight") val weight: Double,
    @SerializedName("goal") val goal: String,
    @SerializedName("total_sessions") val totalSessions: Int,
    @SerializedName("left_sessions") val leftSessions: Int
)


data class CreateWorkoutRequest(
    @SerializedName("date_time") val dateTime: String, // Передаем строку (RFC3339 или YYYY-MM-DD)
    @SerializedName("duration_min") val durationMin: Int,
    @SerializedName("price") val price: Double,
    @SerializedName("type") val type: String, // "cardio", "strength" и т.д.
    @SerializedName("client_ids") val clientIds: List<String>,
    @SerializedName("notes") val notes: String,
    @SerializedName("package_id") val packageId: String? = null // Может быть null (знак ? в Kotlin)
)

data class WorkoutResponse(
    @SerializedName("id") val id: String,
    @SerializedName("datetime") val dateTime: String,
    @SerializedName("duration_min") val durationMin: Int,
    @SerializedName("price") val price: Double,
    @SerializedName("type") val type: String,
    @SerializedName("client_ids") val clientIds: List<String>,
    @SerializedName("notes") val notes: String
)


data class CreatePackageRequest(
    @SerializedName("client_id") val clientId: String,
    @SerializedName("total_count") val totalCount: Int,
    @SerializedName("price") val price: Double
)

// Для регистрации (Модуль пользователей)
data class RegisterRequest(
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String,
    @SerializedName("trainer_name") val trainerName: String
)

// Для верификации почты
data class VerifyEmailRequest(
    @SerializedName("code") val code: String
)

// Для сброса пароля (запрос на почту)
data class ForgotPasswordRequest(
    @SerializedName("email") val email: String
)

// Для установки нового пароля после сброса
data class ResetPasswordRequest(
    @SerializedName("code") val token: String,
    @SerializedName("new_password") val newPassword: String
)

// Для смены пароля из профиля
data class ChangePasswordRequest(
    @SerializedName("old_password") val oldPassword: String,
    @SerializedName("new_password") val newPassword: String
)

// Для обновления профиля клиента (PATCH) — все поля опциональные (могут быть null)
data class UpdateClientRequest(
    @SerializedName("first_name") val firstName: String? = null,
    @SerializedName("last_name") val lastName: String? = null,
    @SerializedName("height") val height: Double? = null,
    @SerializedName("weight") val weight: Double? = null,
    @SerializedName("goal") val goal: String? = null
)

// Для обновления тренировки (PUT) — тоже делаем поля опциональными для частичного обновления
data class UpdateWorkoutRequest(
    @SerializedName("date_time") val dateTime: String? = null,
    @SerializedName("duration_min") val durationMin: Int? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("client_ids") val clientIds: List<String>? = null,
    @SerializedName("notes") val notes: String? = null
)