package com.stockify.app.ui.shopping

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.stockify.app.R
import com.stockify.app.ui.components.MenuRow

/** N1. Catat pembelian diaktifkan di tahap 3, bersama layar C2. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddMenu(onDismiss: () -> Unit, onAddItem: () -> Unit, onAddEntry: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Surface(
            Modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            shape = MaterialTheme.shapes.large,
        ) {
            Column {
                MenuRow(R.drawable.ic_box, "Tambah barang", "Barang baru di stok rumah", onClick = onAddItem)
                HorizontalDivider(color = MaterialTheme.colorScheme.background)
                MenuRow(
                    R.drawable.ic_shopping_cart,
                    "Tambah ke Shopping List",
                    "Yang perlu dibeli berikutnya",
                    onClick = onAddEntry,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.background)
                MenuRow(R.drawable.ic_receipt_text, "Catat pembelian", "Segera hadir", enabled = false, onClick = {})
            }
        }
    }
}
