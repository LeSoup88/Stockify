package com.stockify.app.model

import kotlinx.serialization.Serializable

@Serializable
data class Category(val id: Int, val name: String)

/** Barang umum yang mengisi kategori, ikon, dan satuan saat namanya diketik. */
@Serializable
data class Suggestion(val name: String, val categoryId: Int, val iconKey: String, val unit: String)

/** Daftar tetap dari GET /catalog. */
@Serializable
data class Catalog(
    val categories: List<Category>,
    val units: List<String>,
    val icons: List<String>,
    val avatars: List<String>,
    val suggestions: List<Suggestion>,
)
