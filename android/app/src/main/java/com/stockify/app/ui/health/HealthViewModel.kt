package com.stockify.app.ui.health

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.stockify.app.StockifyApp
import com.stockify.app.data.remote.ApiException
import com.stockify.app.data.repository.HealthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface HealthUiState {
    data object Loading : HealthUiState
    data object Connected : HealthUiState
    data class Error(val message: String) : HealthUiState
}

class HealthViewModel(private val repository: HealthRepository) : ViewModel() {
    private val _state = MutableStateFlow<HealthUiState>(HealthUiState.Loading)
    val state = _state.asStateFlow()

    init {
        check()
    }

    fun check() {
        _state.value = HealthUiState.Loading
        viewModelScope.launch {
            _state.value = try {
                repository.check()
                HealthUiState.Connected
            } catch (e: ApiException) {
                HealthUiState.Error(e.message)
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as StockifyApp
                HealthViewModel(app.container.healthRepository)
            }
        }
    }
}
