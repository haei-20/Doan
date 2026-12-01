package com.example.drivingassistant.screen.summary

import androidx.lifecycle.ViewModel
import com.example.drivingassistant.data.repository.Repositories
import com.example.drivingassistant.data.repository.TripRepository
import com.example.drivingassistant.network.TripSummary

class TripSummaryViewModel(
    repository: TripRepository = Repositories.trips
) : ViewModel() {

    // Số liệu chuyến vừa kết thúc (null nếu app vừa khởi động lại)
    val summary: TripSummary? = repository.lastSummary
}
