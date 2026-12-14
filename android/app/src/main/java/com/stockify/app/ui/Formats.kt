package com.stockify.app.ui

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// DESIGN bagian 7. Selalu berbahasa Indonesia, apa pun bahasa perangkatnya.

private val INDONESIAN = Locale.forLanguageTag("id-ID")

/** "Rp15.000" */
fun rupiah(amount: Long) = "Rp" + String.format(INDONESIAN, "%,d", amount)

private val FULL_DATE = DateTimeFormatter.ofPattern("d MMM yyyy", INDONESIAN)

/** "26 Nov 2026" */
fun fullDate(date: LocalDate): String = date.format(FULL_DATE)
