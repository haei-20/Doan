package com.example.drivingassistant.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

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

    @PATCH("auth/me")
    suspend fun updateMe(
        @Body request: UpdateProfileRequest
    ): UserResponse

    // DELETE có body: Retrofit chỉ cho qua @HTTP(hasBody = true)
    @HTTP(method = "DELETE", path = "auth/me", hasBody = true)
    suspend fun deleteMe(
        @Body request: DeleteAccountRequest
    ): Response<Unit>

    @POST("auth/change-password")
    suspend fun changePassword(
        @Body request: ChangePasswordRequest
    ): Response<Unit>

    // ----- Xe -----

    @GET("vehicles")
    suspend fun getVehicles(): List<VehicleResponse>

    /** Thêm xe hoặc ghi đè xe đã có; mã xe do app tạo. */
    @PUT("vehicles/{vehicleId}")
    suspend fun saveVehicle(
        @Path("vehicleId") vehicleId: String,
        @Body request: VehicleRequest
    ): VehicleResponse

    /** Xoá xe cùng toàn bộ hành trình và cảnh báo của xe. */
    @DELETE("vehicles/{vehicleId}")
    suspend fun deleteVehicle(
        @Path("vehicleId") vehicleId: String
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

    /** vehicleId = null: hành trình của tất cả xe. */
    @GET("trips")
    suspend fun getTrips(
        @Query("vehicle_id") vehicleId: String? = null
    ): List<TripResponse>


    @GET("trips/{tripId}")
    suspend fun getTripDetail(
        @Path("tripId") tripId: Long
    ): TripDetailResponse


    @GET("trips/{tripId}/warnings")
    suspend fun getTripWarnings(
        @Path("tripId") tripId: Long
    ): List<WarningResponse>

    // ----- Thống kê -----

    /** vehicleId = null: thống kê tất cả xe. */
    @GET("stats/warnings")
    suspend fun getWarningStats(
        @Query("vehicle_id") vehicleId: String? = null
    ): WarningStatsResponse
}
