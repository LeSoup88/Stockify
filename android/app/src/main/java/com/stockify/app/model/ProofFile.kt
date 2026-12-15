package com.stockify.app.model

/** Batas dari server (API.md). Vercel menolak kiriman di atas 4,5 MB sebelum sampai ke server kita. */
const val MAX_PROOF_BYTES = 4 * 1024 * 1024

/** Gambar bukti transfer yang dipilih, dibaca penuh ke memori supaya bertahan saat layar diputar. */
class ProofFile(val bytes: ByteArray, val contentType: String)

/** null = muat. Dibaca dari [MAX_PROOF_BYTES]+1 byte, jadi gambar raksasa tidak pernah dibaca seluruhnya. */
fun proofSizeError(size: Int): String? = when {
    size == 0 -> "Gambar tidak bisa dibaca. Pilih gambar lain."
    size > MAX_PROOF_BYTES -> "Gambar terlalu besar (maksimal 4 MB). Pilih gambar lain atau kecilkan dulu."
    else -> null
}
