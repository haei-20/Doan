package com.example.drivingassistant.data.local

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import com.example.drivingassistant.data.remote.UserResponse
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Người dùng đang đăng nhập (token + thông tin cơ bản), lưu trong SharedPreferences
 * để mở lại app không phải đăng nhập lại.
 * Người dùng có StateFlow [userFlow]: đăng xuất / hết phiên thì app tự về màn Đăng nhập.
 */
object AuthSession {

    private const val PREFS_NAME = "auth_session"
    private const val KEY_TOKEN = "token"
    private const val KEY_USER_ID = "user_id"
    private const val KEY_FULL_NAME = "full_name"
    private const val KEY_EMAIL = "email"

    private var prefs: SharedPreferences? = null

    private val mainHandler = Handler(Looper.getMainLooper())

    data class User(
        val id: Long,
        val email: String,
        val fullName: String
    )

    // Interceptor đọc token trên luồng mạng nên để @Volatile
    @Volatile
    var token: String? = null
        private set

    private val _user = MutableStateFlow<User?>(null)
    val userFlow: StateFlow<User?> = _user.asStateFlow()
    val user: User?
        get() = _user.value

    val isLoggedIn: Boolean
        get() = user != null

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

        val savedToken = preferences.getString(KEY_TOKEN, null)
        val savedEmail = preferences.getString(KEY_EMAIL, null)

        if (savedToken != null && savedEmail != null) {
            token = savedToken
            _user.value = User(
                id = preferences.getLong(KEY_USER_ID, 0L),
                email = savedEmail,
                fullName = preferences.getString(KEY_FULL_NAME, null) ?: savedEmail
            )
            AppSettings.openAccount(user?.id)
        }
    }

    fun login(token: String, user: UserResponse) {
        this.token = token

        prefs?.edit()
            ?.putString(KEY_TOKEN, token)
            ?.apply()

        updateUser(user)
    }

    fun updateUser(user: UserResponse) {
        // Xe theo tài khoản: đổi xe trước, giao diện thấy người dùng mới là thấy đúng xe
        AppSettings.openAccount(user.id)

        _user.value = User(
            id = user.id,
            email = user.email,
            fullName = user.fullName
        )

        prefs?.edit()
            ?.putLong(KEY_USER_ID, user.id)
            ?.putString(KEY_FULL_NAME, user.fullName)
            ?.putString(KEY_EMAIL, user.email)
            ?.apply()
    }

    /**
     * Xoá phiên đăng nhập. Gọi được từ mọi luồng (interceptor gọi trên luồng mạng).
     */
    fun clear() {
        token = null
        prefs?.edit()?.clear()?.apply()
        AppSettings.openAccount(null)

        if (Looper.myLooper() == Looper.getMainLooper()) {
            _user.value = null
        } else {
            mainHandler.post { _user.value = null }
        }
    }
}
