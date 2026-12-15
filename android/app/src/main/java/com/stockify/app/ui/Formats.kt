package com.stockify.app.ui

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// DESIGN bagian 7. Selalu berbahasa Indonesia, apa pun bahasa perangkatnya.

private val INDONESIAN = Locale.forLanguageTag("id-ID")

/** "Rp15.000" */
fun rupiah(amount: Long) = "Rp" + String.format(INDONESIAN, "%,d", amount)

private val FULL_DATE = DateTimeFormatter.ofPattern("d MMM yyyy", INDONESIAN)

/** "26 Nov 2026" */
fun fullDate(date: LocalDate): String = date.format(FULL_DATE)

private val DATE_TIME = DateTimeFormatter.ofPattern("d MMM yyyy, HH.mm", INDONESIAN)

/** "26 Nov 2026, 14.20" di zona waktu HP. */
fun dateTime(iso: String, zone: ZoneId = ZoneId.systemDefault()): String =
    Instant.parse(iso).atZone(zone).format(DATE_TIME)

/** Waktu dari server (UTC) menjadi tanggal di zona waktu HP. */
fun localDate(iso: String, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
    Instant.parse(iso).atZone(zone).toLocalDate()

private val DAY = DateTimeFormatter.ofPattern("d MMM", INDONESIAN)

/** Judul kelompok riwayat: "Hari ini · 15 Des", "24 Nov", atau "24 Nov 2025" untuk tahun lain. */
fun dayLabel(date: LocalDate, today: LocalDate) = when {
    date == today -> "Hari ini · " + date.format(DAY)
    date.year == today.year -> date.format(DAY)
    else -> fullDate(date)
}

private val MONTH = DateTimeFormatter.ofPattern("LLLL yyyy", INDONESIAN)

/** "Desember 2026" */
fun monthLabel(date: LocalDate): String = date.format(MONTH)
