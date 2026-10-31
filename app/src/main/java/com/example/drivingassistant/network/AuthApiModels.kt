package com.example.drivingassistant.network

import com.google.gson.annotations.SerializedName

data class RegisterRequest(
    val username: String,
    val password: String,

    @SerializedName("full_name")
    val fullName: String,

    val email: String? = null
)

data class LoginRequest(
    val username: String,
    val password: String
)

data class UserResponse(
    val id: Long,
    val username: String,

    @SerializedName("full_name")
    val fullName: String,

    val email: String?,

    @SerializedName("created_at")
    val createdAt: String
)

data class AuthResponse(
    @SerializedName("access_token")
    val accessToken: String,

    @SerializedName("token_type")
    val tokenType: String,

    val user: UserResponse
)

data class UpdateProfileRequest(
    @SerializedName("full_name")
    val fullName: String,

    val email: String? = null
)

data class ChangePasswordRequest(
    @SerializedName("current_password")
    val currentPassword: String,

    @SerializedName("new_password")
    val newPassword: String
)
