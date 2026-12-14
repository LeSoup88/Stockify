package com.stockify.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Kartu putih biasa, tanpa bayangan. */
@Composable
fun StockifyCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Card(MaterialTheme.colorScheme.surface, modifier, content)

/** Kartu biru sorot untuk angka penting: total, saldo, kode. */
@Composable
fun SummaryCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Card(MaterialTheme.colorScheme.primaryContainer, modifier, content)

@Composable
private fun Card(color: Color, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = color) {
        Column(Modifier.padding(16.dp), content = content)
    }
}
