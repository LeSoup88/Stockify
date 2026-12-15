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

/** Tanpa 0, O, 1, I, sama dengan server. */
private const val INVITE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
const val INVITE_LENGTH = 6

/** Huruf kecil diterima; karakter di luar daftar kode dibuang saat diketik atau ditempel. */
fun cleanInviteCode(input: String) =
    input.uppercase().filter { it in INVITE_ALPHABET }.take(INVITE_LENGTH)

fun inviteCodeError(code: String) =
    "Kode undangan terdiri dari 6 huruf atau angka.".takeIf { code.length != INVITE_LENGTH }

fun householdNameError(name: String) =
    "Nama household harus 1–50 karakter.".takeIf { name.trim().length !in 1..50 }

fun requiredError(value: String) = "Wajib diisi.".takeIf { value.isEmpty() }

/** Juga untuk entri bebas di Shopping List. */
fun itemNameError(name: String) =
    "Nama barang harus 1–60 karakter.".takeIf { name.trim().length !in 1..60 }

/** Jumlah stok dan batas minimum. */
const val MAX_QUANTITY = 9999

fun stockNumberError(digits: String) =
    "Isi angka 0–$MAX_QUANTITY.".takeIf { (digits.toIntOrNull() ?: -1) !in 0..MAX_QUANTITY }

/** Nominal pelunasan: Rp1 sampai sisa utang (B12). [digits] dari MoneyField. */
fun settlementAmountError(digits: String, max: Long) = when {
    (digits.toLongOrNull() ?: 0) < 1 -> "Isi nominal minimal Rp1."
    digits.toLong() > max -> "Maksimal ${rupiah(max)}, sebesar sisa utang."
    else -> null
}

/** Alasan penolakan 1–200 karakter. */
fun rejectReasonError(reason: String) = when {
    reason.isBlank() -> "Tulis alasan penolakan."
    reason.trim().length > 200 -> "Maksimal 200 karakter."
    else -> null
}
