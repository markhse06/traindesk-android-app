package com.example.traindesk.data.network

import com.google.gson.annotations.SerializedName

data class LoginRequest(
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String
)

data class LoginResponse(
    @SerializedName("access_token") val accessToken: String,
    @SerializedName("refresh_token") val refreshToken: String,
    @SerializedName("user") val user: RegisterResponse
)

data class TokenPairResponse(
    @SerializedName("access_token") val accessToken: String,
    @SerializedName("refresh_token") val refreshToken: String
)

data class RegisterResponse(
    @SerializedName("id") val id: String,
    @SerializedName("email") val email: String,
    @SerializedName("trainer_name") val trainerName: String
)

data class ProfileResponse(
    @SerializedName("id") val id: String,
    @SerializedName("email") val email: String,
    @SerializedName("trainer_name") val trainerName: String
)

data class RefreshRequest(
    @SerializedName("refresh_token") val refreshToken: String
)

data class ErrorResponse(
    @SerializedName("error") val error: String
)
