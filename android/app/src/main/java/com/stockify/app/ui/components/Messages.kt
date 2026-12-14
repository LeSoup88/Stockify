package com.stockify.app.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/** Menampilkan snackbar untuk hasil aksi, mis. "Nama disimpan". Disediakan AppNavigation. */
val LocalShowMessage = staticCompositionLocalOf<(String) -> Unit> { {} }

@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = { Text(text) },
    confirmButton = { TextButton(onConfirm) { Text(confirmText) } },
    dismissButton = { TextButton(onDismiss) { Text("Batal") } },
)
