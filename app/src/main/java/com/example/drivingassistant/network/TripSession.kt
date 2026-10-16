package com.example.drivingassistant.network

object TripSession {

    var currentTripId: Long? = null
        private set

    fun startTrip(tripId: Long) {
        currentTripId = tripId
    }

    fun clear() {
        currentTripId = null
    }
}