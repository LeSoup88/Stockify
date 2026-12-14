package com.stockify.app.ui

// Aturan yang sama dengan backend (API.md), agar pesan muncul lebih cepat.

private val EMAIL = Regex("""[^@\s]+@[^@\s]+\.[^@\s]+""")

fun nameError(name: String) =
    "Nama harus 1–50 karakter.".takeIf { name.trim().length !in 1..50 }

fun emailError(email: String) =
    "Email tidak valid.".takeIf { email.trim().length > 254 || !EMAIL.matches(email.trim()) }

fun newPasswordError(password: String) = when {
    password.length < 8 -> "Password minimal 8 karakter."
    password.toByteArray().size > 72 -> "Password terlalu panjang."
    else -> null
}

fun requiredError(value: String) = "Wajib diisi.".takeIf { value.isEmpty() }
