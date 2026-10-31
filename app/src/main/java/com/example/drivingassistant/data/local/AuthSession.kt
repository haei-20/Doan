package com.example.drivingassistant.data.local

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.drivingassistant.network.UserResponse

/**
 * Người dùng đang đăng nhập (token + thông tin cơ bản), lưu trong SharedPreferences
 * để mở lại app không phải đăng nhập lại.
 * Các giá trị là Compose state: đăng xuất / hết phiên thì app tự về màn Đăng nhập.
 */
object AuthSession {

    private const val PREFS_NAME = "auth_session"
    private const val KEY_TOKEN = "token"
    private const val KEY_USER_ID = "user_id"
    private const val KEY_USERNAME = "username"
    private const val KEY_FULL_NAME = "full_name"
    private const val KEY_EMAIL = "email"

    private var prefs: SharedPreferences? = null

    private val mainHandler = Handler(Looper.getMainLooper())

    data class User(
        val id: Long,
        val username: String,
        val fullName: String,
        val email: String?
    )

    // Interceptor đọc token trên luồng mạng nên để @Volatile
    @Volatile
    var token: String? = null
        private set

    var user by mutableStateOf<User?>(null)
        private set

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
        val savedUsername = preferences.getString(KEY_USERNAME, null)

        if (savedToken != null && savedUsername != null) {
            token = savedToken
            user = User(
                id = preferences.getLong(KEY_USER_ID, 0L),
                username = savedUsername,
                fullName = preferences.getString(KEY_FULL_NAME, null) ?: savedUsername,
                email = preferences.getString(KEY_EMAIL, null)
            )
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
        this.user = User(
            id = user.id,
            username = user.username,
            fullName = user.fullName,
            email = user.email
        )

        prefs?.edit()
            ?.putLong(KEY_USER_ID, user.id)
            ?.putString(KEY_USERNAME, user.username)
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

        if (Looper.myLooper() == Looper.getMainLooper()) {
            user = null
        } else {
            mainHandler.post { user = null }
        }
    }
}
