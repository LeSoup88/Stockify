package com.stockify.app.ui.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stockify.app.R
import com.stockify.app.ui.appViewModel
import com.stockify.app.ui.components.Avatar
import com.stockify.app.ui.components.ConfirmDialog
import com.stockify.app.ui.components.DangerButton
import com.stockify.app.ui.components.ErrorState
import com.stockify.app.ui.components.LoadingState
import com.stockify.app.ui.components.ScreenColumn
import com.stockify.app.ui.components.StockifyCard
import com.stockify.app.ui.components.StockifyTextField

/** E4. */
@Composable
fun ProfileScreen(onBack: () -> Unit, onAvatar: () -> Unit, onPassword: () -> Unit) {
    val viewModel = appViewModel { ProfileViewModel(it.accountRepository) }
    val me by viewModel.me.collectAsStateWithLifecycle()
    var confirmLogout by rememberSaveable { mutableStateOf(false) }

    ScreenColumn(
        title = "Profil",
        onBack = onBack,
        bottom = { DangerButton("Keluar dari akun", onClick = { confirmLogout = true }) },
    ) {
        val user = me?.user
        val error = viewModel.loadError
        if (user == null) {
            if (error == null) LoadingState() else ErrorState(error, onRetry = viewModel::load)
            return@ScreenColumn
        }
        StockifyCard {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(user.avatarKey, size = 64.dp)
                Column {
                    Text(user.name, style = MaterialTheme.typography.titleLarge)
                    Text(user.email, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Surface(shape = MaterialTheme.shapes.large) {
            Column {
                MenuRow(R.drawable.ic_pencil, "Ubah nama") { viewModel.newName = user.name }
                HorizontalDivider(color = MaterialTheme.colorScheme.background)
                MenuRow(R.drawable.ic_user, "Ganti avatar", onAvatar)
                HorizontalDivider(color = MaterialTheme.colorScheme.background)
                MenuRow(R.drawable.ic_lock, "Ganti password", onPassword)
            }
        }
    }

    viewModel.newName?.let { name ->
        AlertDialog(
            onDismissRequest = { viewModel.newName = null },
            title = { Text("Ubah nama") },
            text = {
                StockifyTextField(
                    "Nama",
                    name,
                    { viewModel.newName = it },
                    error = viewModel.fieldErrors["name"] ?: viewModel.error,
                )
            },
            confirmButton = {
                TextButton(viewModel::saveName, enabled = !viewModel.busy) { Text("Simpan") }
            },
            dismissButton = { TextButton({ viewModel.newName = null }) { Text("Batal") } },
        )
    }
    if (confirmLogout) {
        ConfirmDialog(
            title = "Keluar dari akun?",
            text = "Kamu perlu masuk lagi untuk memakai Stockify di HP ini.",
            confirmText = "Keluar",
            onConfirm = {
                confirmLogout = false
                viewModel.logout()
            },
            onDismiss = { confirmLogout = false },
        )
    }
}

@Composable
private fun MenuRow(icon: Int, text: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 56.dp).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null)
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
    }
}
