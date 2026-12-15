package com.stockify.app.ui.household

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.stockify.app.ui.components.StockifyTextField

/** Menghapus permanen, jadi nama household wajib diketik. Huruf besar/kecil tidak dibedakan. */
internal fun matchesHousehold(typed: String, name: String) = typed.trim().equals(name.trim(), ignoreCase = true)

@Composable
fun DeleteHouseholdDialog(name: String, confirmText: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    var typed by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hapus $name?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Semua barang dan riwayat akan dihapus permanen. Ketik $name untuk melanjutkan.")
                StockifyTextField("Nama household", typed, { typed = it }, placeholder = name)
            }
        },
        confirmButton = { TextButton(onConfirm, enabled = matchesHousehold(typed, name)) { Text(confirmText) } },
        dismissButton = { TextButton(onDismiss) { Text("Batal") } },
    )
}
