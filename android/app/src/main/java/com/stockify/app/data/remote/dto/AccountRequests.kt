package com.stockify.app.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class RegisterRequest(val name: String, val email: String, val password: String)

@Serializable
data class LoginRequest(val email: String, val password: String)

@Serializable
data class UpdateMeRequest(val name: String? = null, val avatarKey: String? = null)

@Serializable
data class ChangePasswordRequest(val oldPassword: String, val newPassword: String)
