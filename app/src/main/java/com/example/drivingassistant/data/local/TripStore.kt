package com.example.drivingassistant.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.drivingassistant.data.remote.TripEndRequest
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/**
 * 1 hành trình lưu trên điện thoại.
 *
 * serverId = null: chưa tạo được trên máy chủ (bắt đầu lúc mất mạng).
 * endRequest = null: hành trình đang chạy; có giá trị: đã kết thúc, chờ gửi lên máy chủ.
 */
data class StoredTrip(
    val localId: String,
    val userId: Long?,
    val serverId: Long?,
    val startedAt: String,
    val startLatitude: Double?,
    val startLongitude: Double?,

    // Xe đang chọn lúc bắt đầu, gửi kèm khi tạo hành trình trên máy chủ sau (lúc mất mạng)
    val vehicleId: String? = null,
    val vehicleName: String? = null,

    // Điện thoại lúc bắt đầu (tên máy có thể đổi sau, giữ tên lúc ghi)
    val deviceId: String? = null,
    val deviceName: String? = null,

    // Số liệu gần nhất, dùng để kết thúc hộ hành trình khi app bị tắt giữa chừng
    val distanceKm: Double = 0.0,
    val averageSpeedKmh: Double? = null,
    val maxSpeedKmh: Double? = null,
    val lastLatitude: Double? = null,
    val lastLongitude: Double? = null,
    val lastUpdatedAt: String? = null,

    val endRequest: TripEndRequest? = null
)

/**
 * Hành trình đang chạy + các hành trình đã kết thúc nhưng chưa gửi được lên máy chủ.
 * Lưu trong SharedPreferences nên không mất khi app bị tắt hoặc mất mạng.
 */
object TripStore {

    private const val PREFS_NAME = "trip_store"
    private const val KEY_ACTIVE = "active_trip"
    private const val KEY_PENDING = "pending_trips"

    private val gson = Gson()

    private val pendingType =
        object : TypeToken<List<StoredTrip>>() {}.type

    private var prefs: SharedPreferences? = null

    private var active: StoredTrip? = null

    private var pending: List<StoredTrip> = emptyList()

    @Synchronized
    fun init(context: Context) {
        if (prefs != null) {
            return
        }

        val preferences =
            context.applicationContext.getSharedPreferences(
                PREFS_NAME,
                Context.MODE_PRIVATE
            )

        prefs = preferences

        active = try {
            preferences.getString(KEY_ACTIVE, null)
                ?.let { gson.fromJson(it, StoredTrip::class.java) }
        } catch (e: Exception) {
            null
        }

        pending = try {
            preferences.getString(KEY_PENDING, null)
                ?.let { gson.fromJson<List<StoredTrip>>(it, pendingType) }
                ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun active(): StoredTrip? = active

    @Synchronized
    fun pending(): List<StoredTrip> = pending

    @Synchronized
    fun saveActive(trip: StoredTrip?) {
        active = trip

        prefs?.edit()
            ?.putString(KEY_ACTIVE, trip?.let { gson.toJson(it) })
            ?.apply()
    }

    /**
     * Chuyển hành trình đang chạy sang danh sách chờ gửi.
     * Ghi đồng bộ (commit) để không mất khi app bị tắt ngay sau đó.
     */
    @Synchronized
    fun finishActive(endRequest: TripEndRequest): StoredTrip? {
        val trip = active?.copy(endRequest = endRequest) ?: return null

        active = null
        pending = pending + trip

        prefs?.edit()
            ?.remove(KEY_ACTIVE)
            ?.putString(KEY_PENDING, gson.toJson(pending))
            ?.commit()

        return trip
    }

    @Synchronized
    fun updatePending(trip: StoredTrip) {
        pending = pending.map { if (it.localId == trip.localId) trip else it }
        savePending()
    }

    @Synchronized
    fun removePending(localId: String) {
        pending = pending.filterNot { it.localId == localId }
        savePending()
    }

    private fun savePending() {
        prefs?.edit()
            ?.putString(KEY_PENDING, gson.toJson(pending))
            ?.commit()
    }
}
