package com.stockify.app.model

import kotlinx.serialization.Serializable

const val OWNER = "owner"

@Serializable
data class Member(
    val userId: String,
    val name: String,
    val avatarKey: String,
    val role: String,
    val joinedAt: String,
)

@Serializable
data class InviteCodeResult(val inviteCode: String)

@Serializable
data class Household(val id: String, val name: String, val inviteCode: String, val members: List<Member>) {
    fun roleOf(userId: String?) = members.find { it.userId == userId }?.role
}
