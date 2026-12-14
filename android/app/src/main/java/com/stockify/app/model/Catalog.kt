package com.stockify.app.model

import kotlinx.serialization.Serializable

/** Daftar tetap dari GET /catalog. Kategori, satuan, ikon, dan saran dipakai mulai tahap 2. */
@Serializable
data class Catalog(val avatars: List<String>)
