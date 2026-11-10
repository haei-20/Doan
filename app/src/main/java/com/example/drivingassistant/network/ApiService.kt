package com.example.drivingassistant.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

interface ApiService {

    // ----- Người dùng / đăng nhập -----

    @POST("auth/register")
    suspend fun register(
        @Body request: RegisterRequest
    ): AuthResponse

    @POST("auth/login")
    suspend fun login(
        @Body request: LoginRequest
    ): AuthResponse

    @POST("auth/logout")
    suspend fun logout(): Response<Unit>

    @POST("auth/forgot-password")
    suspend fun forgotPassword(
        @Body request: ForgotPasswordRequest
    ): MessageResponse

    @POST("auth/reset-password")
    suspend fun resetPassword(
        @Body request: ResetPasswordRequest
    ): Response<Unit>

    @GET("auth/me")
    suspend fun getMe(): UserResponse

    @PATCH("auth/me")
    suspend fun updateMe(
        @Body request: UpdateProfileRequest
    ): UserResponse

    @POST("auth/change-password")
    suspend fun changePassword(
        @Body request: ChangePasswordRequest
    ): Response<Unit>

    // ----- Hành trình / cảnh báo -----

    @POST("trips")
    suspend fun createTrip(
        @Body request: TripCreateRequest
    ): TripResponse

    @PATCH("trips/{tripId}/end")
    suspend fun endTrip(
        @Path("tripId") tripId: Long,
        @Body request: TripEndRequest
    ): TripResponse

    @POST("trips/{tripId}/warnings")
    suspend fun createWarning(
        @Path("tripId") tripId: Long,
        @Body request: WarningCreateRequest
    ): WarningResponse

    @GET("trips")
    suspend fun getTrips(): List<TripResponse>


    @GET("trips/{tripId}")
    suspend fun getTripDetail(
        @Path("tripId") tripId: Long
    ): TripDetailResponse


    @GET("trips/{tripId}/warnings")
    suspend fun getTripWarnings(
        @Path("tripId") tripId: Long
    ): List<WarningResponse>

    // ----- Thống kê -----

    @GET("stats/warnings")
    suspend fun getWarningStats(): WarningStatsResponse


    @GET("stats/vehicles")
    suspend fun getVehicleStats(): VehicleStatsResponse
}