package com.example.drivingassistant.testing

import com.example.drivingassistant.data.remote.ApiService
import com.example.drivingassistant.data.remote.AuthResponse
import com.example.drivingassistant.data.remote.ChangePasswordRequest
import com.example.drivingassistant.data.remote.DeleteAccountRequest
import com.example.drivingassistant.data.remote.ForgotPasswordRequest
import com.example.drivingassistant.data.remote.LoginRequest
import com.example.drivingassistant.data.remote.MessageResponse
import com.example.drivingassistant.data.remote.RegisterRequest
import com.example.drivingassistant.data.remote.ResetPasswordRequest
import com.example.drivingassistant.data.remote.TripCreateRequest
import com.example.drivingassistant.data.remote.TripDetailResponse
import com.example.drivingassistant.data.remote.TripEndRequest
import com.example.drivingassistant.data.remote.TripResponse
import com.example.drivingassistant.data.remote.UpdateProfileRequest
import com.example.drivingassistant.data.remote.UserResponse
import com.example.drivingassistant.data.remote.VehicleRequest
import com.example.drivingassistant.data.remote.VehicleResponse
import com.example.drivingassistant.data.remote.WarningCreateRequest
import com.example.drivingassistant.data.remote.WarningResponse
import com.example.drivingassistant.data.remote.WarningStatsResponse
import kotlinx.coroutines.CompletableDeferred
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/** API giả: ghi lại các lệnh đã gọi, trả dữ liệu hoặc lỗi theo cài đặt của test. */
class FakeApi : ApiService {

    /** Tên các hàm đã gọi, theo thứ tự. */
    val calls = mutableListOf<String>()

    /** Dữ liệu gửi đi của lệnh gần nhất. */
    var lastRequest: Any? = null

    /** Lỗi ném ra ở mọi hàm; failOn khác null thì chỉ ném ở hàm đó. */
    var error: Throwable? = null
    var failOn: String? = null

    /** Khác null: lệnh chờ tới khi test cho chạy tiếp (giả lập mạng chậm). */
    var gate: CompletableDeferred<Unit>? = null

    /** Kết quả các lệnh trả Response<Unit> (đổi mật khẩu, xoá tài khoản...). */
    var unitResponse: Response<Unit> = Response.success(Unit)

    var trips: List<TripResponse> = emptyList()
    var tripDetail: TripDetailResponse? = null
    var warnings: List<WarningResponse> = emptyList()

    /** Xe trên máy chủ, theo thứ tự thêm. */
    val vehicles = linkedMapOf<String, VehicleResponse>()

    /** Lỗi trả lần lượt cho các lệnh saveVehicle tới (trùng tên, trùng mã...). */
    val saveVehicleErrors = ArrayDeque<Throwable>()

    val statsVehicleIds = mutableListOf<String?>()

    private suspend fun <T> reply(name: String, request: Any? = null, value: () -> T): T {
        calls += name
        lastRequest = request

        gate?.await()

        val failure = error

        if (failure != null && (failOn == null || failOn == name)) {
            throw failure
        }

        return value()
    }

    private val authResponse = AuthResponse("token", "bearer", testUser)

    override suspend fun register(request: RegisterRequest) =
        reply("register", request) { authResponse }

    override suspend fun login(request: LoginRequest) =
        reply("login", request) { authResponse }

    override suspend fun logout() = reply("logout") { unitResponse }

    override suspend fun forgotPassword(request: ForgotPasswordRequest) =
        reply("forgotPassword", request) { MessageResponse("Đã gửi mã") }

    override suspend fun resetPassword(request: ResetPasswordRequest) =
        reply("resetPassword", request) { unitResponse }

    override suspend fun updateMe(request: UpdateProfileRequest): UserResponse =
        reply("updateMe", request) { testUser.copy(fullName = request.fullName) }

    override suspend fun deleteMe(request: DeleteAccountRequest) =
        reply("deleteMe", request) { unitResponse }

    override suspend fun changePassword(request: ChangePasswordRequest) =
        reply("changePassword", request) { unitResponse }

    override suspend fun getVehicles() =
        reply("getVehicles") { vehicles.values.toList() }

    override suspend fun saveVehicle(vehicleId: String, request: VehicleRequest): VehicleResponse =
        reply("saveVehicle", request) {
            saveVehicleErrors.removeFirstOrNull()?.let { throw it }

            VehicleResponse(
                id = vehicleId,
                name = request.name,
                bumperOffsetMeters = request.bumperOffsetMeters,
                cameraHeightMeters = request.cameraHeightMeters,
                referenceHeightMeters = request.referenceHeightMeters,
                horizonOffsetPx = request.horizonOffsetPx,
                horizonLandscape = request.horizonLandscape,
                calibratedFocalPx = request.calibratedFocalPx,
                calibratedDeviceId = request.calibratedDeviceId
            ).also { vehicles[vehicleId] = it }
        }

    override suspend fun deleteVehicle(vehicleId: String) =
        reply("deleteVehicle", vehicleId) {
            if (unitResponse.isSuccessful) vehicles.remove(vehicleId)
            unitResponse
        }

    override suspend fun createTrip(request: TripCreateRequest) =
        reply("createTrip", request) { trip(id = 42) }

    override suspend fun endTrip(tripId: Long, request: TripEndRequest) =
        reply("endTrip", request) { trip(id = tripId) }

    override suspend fun createWarning(tripId: Long, request: WarningCreateRequest) =
        reply("createWarning", request) { warning(id = 1) }

    override suspend fun getTrips(vehicleId: String?) = reply("getTrips") { trips }

    override suspend fun getTripDetail(tripId: Long) =
        reply("getTripDetail", tripId) { tripDetail!! }

    override suspend fun getTripWarnings(tripId: Long) =
        reply("getTripWarnings", tripId) { warnings }

    override suspend fun getWarningStats(vehicleId: String?): WarningStatsResponse {
        statsVehicleIds += vehicleId

        return reply("getWarningStats") { WarningStatsResponse(totalTrips = 3, totalWarnings = 9) }
    }
}

val offline = IOException("mất mạng")

/** Lỗi máy chủ, body theo dạng backend trả về. */
fun <T> errorResponse(code: Int, detail: String): Response<T> =
    Response.error(code, """{"detail": "$detail"}""".toResponseBody())

fun serverError(code: Int, detail: String) =
    HttpException(errorResponse<Any>(code, detail))

fun trip(
    id: Long,
    startedAt: String = "2026-11-10T08:00:00+07:00",
    vehicleId: String = "xe-1",
    vehicleName: String = "Xe 1"
) = TripResponse(
    id = id,
    startedAt = startedAt,
    endedAt = null,
    distanceKm = null, averageSpeedKmh = null, maxSpeedKmh = null,
    vehicleId = vehicleId,
    vehicleName = vehicleName
)

fun tripDetail(id: Long) = TripDetailResponse(
    id = id,
    startedAt = "2026-11-10T08:00:00+07:00",
    endedAt = null,
    distanceKm = null, averageSpeedKmh = null, maxSpeedKmh = null,
    vehicleId = "xe-1", vehicleName = "Xe 1",
    totalWarnings = 2, attentionWarnings = 1, dangerWarnings = 1
)

fun warning(id: Long, occurredAt: String = "2026-11-10T08:05:00+07:00") = WarningResponse(
    id = id,
    tripId = 1,
    warningType = "COLLISION",
    severity = "DANGER",
    message = null,
    speedKmh = null, details = null,
    occurredAt = occurredAt
)
