package com.example.drivingassistant.service

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Looper
import androidx.core.content.ContextCompat
import com.example.drivingassistant.data.model.GpsData
import com.example.drivingassistant.data.model.GpsStatus
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority

class LocationTracker(
    private val context: Context
) : LocationSource {

    private val fusedLocationClient =
        LocationServices.getFusedLocationProviderClient(context)

    private var locationCallback: LocationCallback? = null

    @SuppressLint("MissingPermission")
    override fun start(
        onLocationUpdate: (GpsData) -> Unit
    ) {

        if (!hasLocationPermission()) {
            onLocationUpdate(
                GpsData(
                    status = GpsStatus.NO_PERMISSION
                )
            )
            return
        }

        val locationRequest =
            LocationRequest.Builder(
                Priority.PRIORITY_HIGH_ACCURACY,
                1000L
            )
                .setMinUpdateIntervalMillis(500L)
                .build()

        val callback = object : LocationCallback() {

            override fun onLocationResult(
                locationResult: LocationResult
            ) {
                val location =
                    locationResult.lastLocation ?: return

                val accuracy =
                    if (location.hasAccuracy()) {
                        location.accuracy
                    } else {
                        null
                    }

                val speedKmh =
                    if (location.hasSpeed()) {
                        location.speed * 3.6f
                    } else {
                        0f
                    }

                val status =
                    when {
                        accuracy == null ->
                            GpsStatus.WAITING

                        accuracy <= 30f ->
                            GpsStatus.GOOD

                        else ->
                            GpsStatus.WEAK
                    }

                onLocationUpdate(
                    GpsData(
                        latitude = location.latitude,
                        longitude = location.longitude,
                        speedKmh = speedKmh.coerceAtLeast(0f),
                        accuracyMeters = accuracy,
                        status = status,
                        fixElapsedMs = location.elapsedRealtimeNanos / 1_000_000L,
                        hasSpeed = location.hasSpeed()
                    )
                )
            }
        }

        locationCallback = callback

        fusedLocationClient.requestLocationUpdates(
            locationRequest,
            callback,
            Looper.getMainLooper()
        )
    }

    override fun stop() {
        locationCallback?.let { callback ->
            fusedLocationClient.removeLocationUpdates(callback)
        }

        locationCallback = null
    }

    private fun hasLocationPermission(): Boolean {

        val fineLocation =
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

        val coarseLocation =
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

        return fineLocation || coarseLocation
    }
}