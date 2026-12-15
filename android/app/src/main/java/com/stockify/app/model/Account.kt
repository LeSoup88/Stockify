package com.stockify.app.model

import kotlinx.serialization.Serializable

@Serializable
data class User(val id: String, val name: String, val email: String, val avatarKey: String)

@Serializable
data class AuthResult(val token: String, val user: User)

@Serializable
data class UserResult(val user: User)

@Serializable
data class TokenResult(val token: String)

@Serializable
data class ActiveHousehold(
    val id: String,
    val name: String,
    val role: String,
    val memberCount: Int,
    /** Tab Saldo tampil: tidak solo, atau masih ada urusan dengan mantan anggota. */
    val showBalances: Boolean = false,
)

/** Household yang sudah kutinggalkan, tetapi saldonya belum selesai (kartu N2). */
@Serializable
data class OutstandingHousehold(val id: String, val name: String)

/** Jawaban GET /me. */
@Serializable
data class Me(
    val user: User,
    val activeHousehold: ActiveHousehold? = null,
    val outstandingHouseholds: List<OutstandingHousehold> = emptyList(),
)
