package com.stockify.app.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class HouseholdNameRequest(val name: String)

@Serializable
data class JoinRequest(val inviteCode: String)
