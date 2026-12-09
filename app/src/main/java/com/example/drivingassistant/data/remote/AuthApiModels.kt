package com.example.drivingassistant.data.remote

import com.google.gson.annotations.SerializedName

data class RegisterRequest(
    val email: String,
    val password: String,

    @SerializedName("full_name")
    val fullName: String
)

data class LoginRequest(
    val email: String,
    val password: String
)

data class UserResponse(
    val id: Long,
    val email: String,

    @SerializedName("full_name")
    val fullName: String,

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
    val fullName: String
)

data class ChangePasswordRequest(
    @SerializedName("current_password")
    val currentPassword: String,

    @SerializedName("new_password")
    val newPassword: String
)

data class DeleteAccountRequest(
    val password: String
)

data class ForgotPasswordRequest(
    val email: String
)

data class ResetPasswordRequest(
    val email: String,
    val code: String,

    @SerializedName("new_password")
    val newPassword: String
)

data class MessageResponse(
    val message: String
)
