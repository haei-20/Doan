package com.example.drivingassistant.data.repository

import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.local.AuthSession
import com.example.drivingassistant.data.local.TripStore
import com.example.drivingassistant.data.local.VehicleProfile
import com.example.drivingassistant.data.remote.ApiService
import com.example.drivingassistant.data.remote.toProfile
import com.example.drivingassistant.data.remote.toRequest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException
import java.util.UUID

/**
 * Đồng bộ xe của tài khoản đang đăng nhập với máy chủ. Người dùng sửa xe là lưu trên máy
 * ngay ([AppSettings]), rồi gửi lên sau; mất mạng thì lần đồng bộ tới gửi lại.
 *
 * Các hàm ném lỗi khi thất bại (mất mạng: IOException, máy chủ từ chối: HttpException).
 */
object VehicleSync {

    // Số lần đổi tên / đổi mã khi máy chủ báo trùng
    private const val MAX_ATTEMPTS = 20

    // Giao diện, bắt đầu hành trình và WorkManager có thể gọi cùng lúc -> chạy lần lượt
    private val mutex = Mutex()

    /** Gửi các xe đã sửa trên máy, rồi tải danh sách xe của tài khoản. */
    suspend fun sync(api: ApiService) = mutex.withLock {
        val userId = AuthSession.user?.id ?: return@withLock

        upload(api, userId)

        AppSettings.mergeServerVehicles(userId, api.getVehicles().map { it.toProfile() })
    }

    /** Chỉ gửi các xe đang chờ; không còn xe nào chờ thì không gọi mạng. */
    suspend fun uploadPending(api: ApiService) = mutex.withLock {
        val userId = AuthSession.user?.id ?: return@withLock

        upload(api, userId)
    }

    /**
     * Xoá xe trên máy chủ (kèm hành trình, cảnh báo) rồi mới xoá trên máy. Cần có mạng: xoá
     * không hoàn tác được nên không để chờ gửi sau.
     */
    suspend fun delete(api: ApiService, vehicleId: String) = mutex.withLock {
        val response = api.deleteVehicle(vehicleId)

        // 404: xe chưa từng gửi lên, hoặc đã xoá ở điện thoại khác
        if (!response.isSuccessful && response.code() != 404) {
            throw HttpException(response)
        }

        AppSettings.deleteVehicle(vehicleId)
        TripStore.removePendingOfVehicle(vehicleId)
    }

    private suspend fun upload(api: ApiService, userId: Long) {
        AppSettings.unsyncedVehicles(userId).forEach { uploadOne(api, userId, it) }
    }

    private suspend fun uploadOne(api: ApiService, userId: Long, original: VehicleProfile) {
        var vehicle = original

        for (attempt in 1..MAX_ATTEMPTS) {
            try {
                api.saveVehicle(vehicle.id, vehicle.toRequest())
                AppSettings.markSynced(userId, vehicle)
                return

            } catch (e: HttpException) {
                val changed =
                    when {
                        attempt == MAX_ATTEMPTS -> throw e

                        // Trùng tên với xe đã thêm ở điện thoại khác lúc máy này mất mạng
                        e.code() == 409 ->
                            vehicle.copy(name = numberedName(original.name, attempt + 1))

                        // Mã xe thuộc tài khoản khác (bản cũ dùng chung xe theo máy)
                        e.code() == 403 ->
                            vehicle.copy(id = UUID.randomUUID().toString())

                        else -> throw e
                    }

                AppSettings.replaceUnsynced(userId, vehicle.id, changed)
                TripStore.changeVehicleId(vehicle.id, changed.id)
                vehicle = changed
            }
        }
    }

    private fun numberedName(name: String, number: Int): String {
        val suffix = " ($number)"

        return name.take(VehicleProfile.MAX_NAME_LENGTH - suffix.length) + suffix
    }
}
