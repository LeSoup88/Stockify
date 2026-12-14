package com.stockify.app.ui.navigation

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stockify.app.data.remote.ApiException
import com.stockify.app.data.repository.AccountRepository
import com.stockify.app.model.Me
import com.stockify.app.ui.appViewModel
import com.stockify.app.ui.components.ErrorState
import com.stockify.app.ui.components.LoadingState
import com.stockify.app.ui.components.ScreenColumn
import kotlinx.coroutines.launch

class GateViewModel(private val repository: AccountRepository) : ViewModel() {
    var me by mutableStateOf<Me?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    init {
        load()
    }

    fun load() {
        error = null
        viewModelScope.launch {
            try {
                me = repository.refreshMe()
            } catch (e: ApiException) {
                error = e.message
            }
        }
    }
}

/** Setelah masuk: bertanya ke server apakah pengguna sudah punya household. */
@Composable
fun GateScreen(onReady: (Me) -> Unit) {
    val viewModel = appViewModel { GateViewModel(it.accountRepository) }
    LaunchedEffect(viewModel.me) { viewModel.me?.let(onReady) }
    ScreenColumn {
        Text("Stockify", style = MaterialTheme.typography.headlineMedium)
        val error = viewModel.error
        if (error == null) LoadingState() else ErrorState(error, onRetry = viewModel::load)
    }
}
