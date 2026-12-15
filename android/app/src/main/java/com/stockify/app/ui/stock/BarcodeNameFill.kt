package com.stockify.app.ui.stock

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.stockify.app.data.repository.OpenFoodFactsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Mengisi nama dari barcode. Hanya satu pencarian yang hidup: scan baru, atau pengguna mengetik
 * nama sendiri ([cancel]), membatalkan pencarian sebelumnya, jadi jawaban terlambat tidak menimpa isian.
 */
class BarcodeNameFill(
    private val scope: CoroutineScope,
    private val repository: OpenFoodFactsRepository,
    private val onFound: (String) -> Unit,
    private val onMissing: () -> Unit,
) {
    var searching by mutableStateOf(false)
        private set
    private var job: Job? = null

    fun scan(barcode: String) {
        job?.cancel()
        searching = true
        job = scope.launch {
            val name = repository.nameOf(barcode)
            searching = false
            if (name == null) onMissing() else onFound(name)
        }
    }

    fun cancel() {
        job?.cancel()
        searching = false
    }
}
