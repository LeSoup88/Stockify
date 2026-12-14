package com.stockify.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.stockify.app.AppContainer
import com.stockify.app.StockifyApp
import com.stockify.app.data.remote.ApiException
import kotlinx.coroutines.launch
import kotlinx.serialization.json.jsonPrimitive

/** ViewModel dengan dependensi dari [AppContainer]. */
@Composable
inline fun <reified VM : ViewModel> appViewModel(crossinline create: (AppContainer) -> VM): VM =
    viewModel(
        factory = viewModelFactory {
            initializer { create((this[APPLICATION_KEY] as StockifyApp).container) }
        },
    )

/**
 * Dasar layar berisi form: tombol nonaktif selama mengirim, pesan error per field, dan isian
 * tetap ada saat gagal maupun saat layar diputar.
 */
abstract class FormViewModel : ViewModel() {
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var fieldErrors by mutableStateOf(emptyMap<String, String>())
        private set

    fun clearError() {
        error = null
        fieldErrors = emptyMap()
    }

    /** Isiannya sedang diperbaiki, jadi pesan field itu tidak berlaku lagi. */
    protected fun clearFieldError(field: String) {
        fieldErrors -= field
    }

    /** [checks]: field ke pesan error, null = lolos. Server tetap memeriksa ulang. */
    protected fun submit(vararg checks: Pair<String, String?>, request: suspend () -> Unit) {
        if (busy) return
        error = null
        fieldErrors = checks.mapNotNull { (field, message) -> message?.let { field to it } }.toMap()
        if (fieldErrors.isNotEmpty()) return
        busy = true
        viewModelScope.launch {
            try {
                request()
            } catch (e: ApiException) {
                val fields = e.details?.takeIf { e.code == "VALIDATION_ERROR" }
                if (fields == null) error = e.message
                else fieldErrors = fields.mapValues { it.value.jsonPrimitive.content }
            } finally {
                busy = false
            }
        }
    }
}
