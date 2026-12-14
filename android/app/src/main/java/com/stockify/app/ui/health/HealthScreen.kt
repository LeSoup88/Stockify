package com.stockify.app.ui.health

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

/** Layar sementara tahap 0, diganti layar Login di tahap 1. */
@Composable
fun HealthScreen(viewModel: HealthViewModel = viewModel(factory = HealthViewModel.Factory)) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when (val current = state) {
                HealthUiState.Loading -> CircularProgressIndicator()
                HealthUiState.Connected -> Text("Server terhubung")
                is HealthUiState.Error -> {
                    Text(current.message)
                    Button(onClick = viewModel::check) { Text("Coba lagi") }
                }
            }
        }
    }
}
