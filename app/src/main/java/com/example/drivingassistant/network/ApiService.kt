package com.example.drivingassistant.network

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

interface ApiService {

    @GET("health")
    suspend fun getHealth(): HealthResponse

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
}