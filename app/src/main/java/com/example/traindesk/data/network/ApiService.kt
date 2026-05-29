package com.example.traindesk.data.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface ApiService {
    @POST("api/v1/user/register")
    suspend fun register(@Body request: RegisterRequest): Response<RegisterResponse>

    @POST("api/v1/user/login")
    suspend fun login(@Body request: LoginRequest): Response<LoginResponse>

    @POST("api/v1/user/verify-email")
    suspend fun verifyEmail(@Body request: VerifyEmailRequest): Response<Unit>

    @POST("api/v1/user/forgot-password")
    suspend fun forgotPassword(@Body request: ForgotPasswordRequest): Response<Unit>

    @POST("api/v1/user/reset-password")
    suspend fun resetPassword(@Body request: ResetPasswordRequest): Response<Unit>

    @POST("api/v1/user/refresh")
    suspend fun refreshToken(@Body request: RefreshRequest): Response<TokenPairResponse>

    @GET("api/v1/user/profile")
    suspend fun getProfile(): Response<ProfileResponse>

    @POST("api/v1/user/profile/change-password")
    suspend fun changePassword(@Body request: ChangePasswordRequest): Response<Unit>

    @GET("api/v1/workouts")
    suspend fun getWorkouts(
        @Query("started_at") startedAt: String? = null,
        @Query("ended_at") endedAt: String? = null
    ): Response<List<WorkoutResponse>>

    @POST("api/v1/workouts")
    suspend fun createWorkout(@Body request: CreateWorkoutRequest): Response<WorkoutResponse>

    @GET("api/v1/workouts/{id}")
    suspend fun getWorkoutById(@Path("id") id: String): Response<WorkoutResponse>

    @PUT("api/v1/workouts/{id}")
    suspend fun updateWorkout(
        @Path("id") id: String,
        @Body request: UpdateWorkoutRequest
    ): Response<WorkoutResponse>

    @DELETE("api/v1/workouts/{id}")
    suspend fun deleteWorkout(@Path("id") id: String): Response<Unit>

    @GET("api/v1/clients")
    suspend fun getClients(): Response<List<ClientResponse>>

    @POST("api/v1/clients")
    suspend fun createClient(@Body request: CreateClientRequest): Response<ClientResponse>

    @GET("api/v1/clients/{id}")
    suspend fun getClientById(@Path("id") id: String): Response<ClientResponse>

    @PATCH("api/v1/clients/{id}")
    suspend fun updateClient(
        @Path("id") id: String,
        @Body request: UpdateClientRequest
    ): Response<ClientResponse>

    @DELETE("api/v1/clients/{id}")
    suspend fun deleteClient(@Path("id") id: String): Response<Unit>

    @POST("api/v1/packages")
    suspend fun createPackage(@Body request: CreatePackageRequest): Response<WorkoutPackageResponse>

    @GET("api/v1/packages/{client_id}")
    suspend fun getActivePackages(@Path("client_id") clientId: String): Response<List<WorkoutPackageResponse>>

    @GET("api/v1/reports/summary")
    suspend fun getReportSummary(
        @Query("started_at") startedAt: String? = null,
        @Query("ended_at") endedAt: String? = null
    ): Response<ReportSummaryResponse>
}
