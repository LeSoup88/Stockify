package com.stockify.app.ui.purchase

import com.stockify.app.model.Person
import com.stockify.app.model.Purchase
import com.stockify.app.model.PurchaseLine
import com.stockify.app.ui.localDate
import java.time.LocalDate

/** "Kamu" untuk diri sendiri (DESIGN bagian 7). */
fun Person.label(myId: String?) = if (userId == myId) "Kamu" else name

/** Barang pribadi orang lain tidak dikirim namanya oleh server. */
fun PurchaseLine.title() = if (isMasked) "Barang pribadi ${owner?.name}" else name.orEmpty()

/** "Bersama", "Pribadi · Kamu", atau "2 botol · Pribadi · Ani". */
fun PurchaseLine.description(myId: String?) = listOfNotNull(
    quantity?.let { "$it $unit" },
    if (owner == null) "Bersama" else "Pribadi · ${owner.label(myId)}",
).joinToString(" · ")

/** "Galon, Barang pribadi Ani" */
fun Purchase.title() = lines.joinToString(", ") { it.title() }

/** Riwayat dikelompokkan per tanggal di zona waktu HP, terbaru dulu. */
fun List<Purchase>.byDay(): List<Pair<LocalDate, List<Purchase>>> =
    groupBy { localDate(it.purchasedAt) }.toList()
