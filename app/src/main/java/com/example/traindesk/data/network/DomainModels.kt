package com.example.traindesk.data.network

import com.google.gson.annotations.SerializedName

data class CreateClientRequest(
    @SerializedName("first_name") val firstName: String,
    @SerializedName("last_name") val lastName: String,
    @SerializedName("phone") val phone: String,
    @SerializedName("height") val height: Double,
    @SerializedName("weight") val weight: Double,
    @SerializedName("goal") val goal: String,
    @SerializedName("updated_at") val updatedAt: String? = null
)

data class ClientResponse(
    @SerializedName("id") val id: String,
    @SerializedName("user_id") val userId: String,
    @SerializedName("first_name") val firstName: String,
    @SerializedName("last_name") val lastName: String,
    @SerializedName(value = "phone", alternate = ["phone_number", "phoneNumber"]) val phone: String? = null,
    @SerializedName("height") val height: Double,
    @SerializedName("weight") val weight: Double,
    @SerializedName("goal") val goal: String,
    @SerializedName("total_sessions") val totalSessions: Int,
    @SerializedName("left_sessions") val leftSessions: Int,
    @SerializedName("created_at") val createdAt: String,
    @SerializedName("updated_at") val updatedAt: String
)

data class CreateWorkoutRequest(
    @SerializedName("date_time") val dateTime: String,
    @SerializedName("duration_min") val durationMin: Int,
    @SerializedName("price") val price: Double,
    @SerializedName("type") val type: String,
    @SerializedName("status") val status: String,
    @SerializedName("client_ids") val clientIds: List<String>,
    @SerializedName("notes") val notes: String,
    @SerializedName("package_id") val packageId: String? = null,
    @SerializedName("updated_at") val updatedAt: String? = null
)

data class WorkoutResponse(
    @SerializedName("id") val id: String,
    @SerializedName("datetime") val dateTime: String,
    @SerializedName("duration_min") val durationMin: Int,
    @SerializedName("price") val price: Double,
    @SerializedName("type") val type: String,
    @SerializedName("status") val status: String,
    @SerializedName("client_ids") val clientIds: List<String>,
    @SerializedName("notes") val notes: String,
    @SerializedName("package_id") val packageId: String? = null,
    @SerializedName("created_at") val createdAt: String,
    @SerializedName("updated_at") val updatedAt: String
)

data class CreatePackageRequest(
    @SerializedName("client_id") val clientId: String,
    @SerializedName("total_count") val totalCount: Int,
    @SerializedName("price") val price: Double,
    @SerializedName("updated_at") val updatedAt: String? = null
)

data class WorkoutPackageResponse(
    @SerializedName("id") val id: String,
    @SerializedName("trainer_id") val trainerId: String,
    @SerializedName("client_id") val clientId: String,
    @SerializedName("total_count") val totalCount: Int,
    @SerializedName("used_count") val usedCount: Int,
    @SerializedName("is_active") val isActive: Boolean,
    @SerializedName("price") val price: Double,
    @SerializedName("created_at") val createdAt: String,
    @SerializedName("updated_at") val updatedAt: String
)

data class ReportSummaryResponse(
    @SerializedName("started_at") val startedAt: String,
    @SerializedName("ended_at") val endedAt: String,
    @SerializedName("total_workouts") val totalWorkouts: Int,
    @SerializedName("total_duration_min") val totalDurationMin: Int,
    @SerializedName("total_revenue") val totalRevenue: Double,
    @SerializedName("active_clients") val activeClients: Int,
    @SerializedName("by_type") val byType: List<ReportWorkoutTypeSummary>,
    @SerializedName("by_client") val byClient: List<ReportClientActivity>
)

data class ReportWorkoutTypeSummary(
    @SerializedName("type") val type: String,
    @SerializedName("count") val count: Int,
    @SerializedName("total_revenue") val totalRevenue: Double
)

data class ReportClientActivity(
    @SerializedName("client_id") val clientId: String,
    @SerializedName("first_name") val firstName: String,
    @SerializedName("last_name") val lastName: String,
    @SerializedName("workout_count") val workoutCount: Int,
    @SerializedName("total_duration_min") val totalDurationMin: Int
)

data class RegisterRequest(
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String,
    @SerializedName("trainer_name") val trainerName: String
)

data class VerifyEmailRequest(
    @SerializedName("email") val email: String,
    @SerializedName("code") val code: String
)

data class ForgotPasswordRequest(
    @SerializedName("email") val email: String
)

data class ResetPasswordRequest(
    @SerializedName("email") val email: String,
    @SerializedName("code") val code: String,
    @SerializedName("new_password") val newPassword: String
)

data class ChangePasswordRequest(
    @SerializedName("old_password") val oldPassword: String,
    @SerializedName("new_password") val newPassword: String
)

data class UpdateClientRequest(
    @SerializedName("first_name") val firstName: String? = null,
    @SerializedName("last_name") val lastName: String? = null,
    @SerializedName("phone") val phone: String? = null,
    @SerializedName("height") val height: Double? = null,
    @SerializedName("weight") val weight: Double? = null,
    @SerializedName("goal") val goal: String? = null,
    @SerializedName("updated_at") val updatedAt: String? = null
)

data class UpdateWorkoutRequest(
    @SerializedName("date_time") val dateTime: String? = null,
    @SerializedName("duration_min") val durationMin: Int? = null,
    @SerializedName("price") val price: Double? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("client_ids") val clientIds: List<String>? = null,
    @SerializedName("notes") val notes: String? = null,
    @SerializedName("updated_at") val updatedAt: String? = null
)
