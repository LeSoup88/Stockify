package com.stockify.app.model

/** Satu baris di form C2. [item] null = barang bebas; [entryId] = entri bebas yang ikut ditutup. */
data class FormLine(
    val key: Int,
    val name: String,
    val item: Item? = null,
    val entryId: String? = null,
    val price: String = "",
    val quantity: String = "",
) {
    val isPersonal get() = item?.isPersonal == true
    val isTracked get() = item?.quantity != null
    val amount get() = price.toLongOrNull() ?: 0
}

/** Pembagian yang sama dengan server (B2, B3), untuk pratinjau. Barang pribadi di form selalu milik [me]. */
fun splitBill(lines: List<FormLine>, payerId: String, participantIds: Collection<String>, me: String): Map<String, Long> {
    val shares = mutableMapOf<String, Long>()
    fun add(userId: String, amount: Long) {
        shares[userId] = (shares[userId] ?: 0) + amount
    }
    val (personal, shared) = lines.partition { it.isPersonal }
    if (shared.isNotEmpty() && participantIds.isNotEmpty()) {
        val total = shared.sumOf { it.amount }
        val base = total / participantIds.size
        participantIds.forEach { add(it, base) }
        val rest = total - base * participantIds.size
        if (rest > 0) add(payerId, rest)
    }
    personal.sumOf { it.amount }.let { if (it > 0) add(me, it) }
    return shares
}

const val MAX_LINES = 50
private const val MAX_PRICE = 100_000_000L
private const val MAX_TOTAL = 1_000_000_000L

/** Aturan yang sama dengan server, dengan nama field yang sama pula. */
fun purchaseChecks(lines: List<FormLine>, participantIds: Collection<String>): List<Pair<String, String?>> =
    lines.flatMapIndexed { i, line ->
        listOf(
            "lines.$i.price" to when {
                line.price.isEmpty() -> "Isi harganya."
                line.amount > MAX_PRICE -> "Maksimal Rp100.000.000."
                else -> null
            },
            "lines.$i.quantity" to
                "Isi 1–9999.".takeIf { line.isTracked && (line.quantity.toIntOrNull() ?: 0) !in 1..9999 },
        )
    } + listOf(
        "lines" to when {
            lines.isEmpty() -> "Tambahkan minimal satu barang."
            lines.sumOf { it.amount } > MAX_TOTAL -> "Total belanja maksimal Rp1.000.000.000."
            else -> null
        },
        "participantIds" to "Pilih minimal satu peserta patungan."
            .takeIf { participantIds.isEmpty() && lines.any { !it.isPersonal } },
    )
