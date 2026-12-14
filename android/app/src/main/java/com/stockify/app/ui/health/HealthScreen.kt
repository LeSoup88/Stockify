package com.stockify.app.ui.health

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.stockify.app.R
import com.stockify.app.ui.components.EmptyState
import com.stockify.app.ui.components.ErrorState
import com.stockify.app.ui.components.LoadingState

/** Layar sementara tahap 0, diganti layar Login di tahap 1. */
@Composable
fun HealthScreen(viewModel: HealthViewModel = viewModel(factory = HealthViewModel.Factory)) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Text("Stockify", style = MaterialTheme.typography.headlineMedium)
            when (val current = state) {
                HealthUiState.Loading -> LoadingState()
                HealthUiState.Connected -> EmptyState(
                    icon = R.drawable.ic_check,
                    message = "Server terhubung",
                    actionText = "Periksa lagi",
                    onAction = viewModel::check,
                )
                is HealthUiState.Error -> ErrorState(current.message, onRetry = viewModel::check)
            }
        }
    }
}
