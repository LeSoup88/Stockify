package com.stockify.app.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.stockify.app.R
import com.stockify.app.ui.appViewModel
import com.stockify.app.ui.components.Illustration
import com.stockify.app.ui.components.InfoBox
import com.stockify.app.ui.components.Logo
import com.stockify.app.ui.components.PasswordField
import com.stockify.app.ui.components.PrimaryButton
import com.stockify.app.ui.components.ScreenColumn
import com.stockify.app.ui.components.StockifyTextField

/** A1. */
@Composable
fun LoginScreen(sessionExpired: Boolean, onRegister: () -> Unit) {
    val viewModel = appViewModel { LoginViewModel(it.accountRepository) }
    ScreenColumn(bottom = { SwitchLink("Belum punya akun?", "Daftar", onRegister) }) {
        Illustration(R.drawable.ic_house, R.drawable.ic_box, R.drawable.ic_shopping_cart)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Logo()
            Text("Stockify", style = MaterialTheme.typography.headlineMedium)
        }
        Text(
            "Stok rumah, daftar belanja, dan patungan dalam satu tempat.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (sessionExpired) InfoBox("Silakan masuk lagi")
        viewModel.error?.let { InfoBox(it, isError = true) }
        StockifyTextField(
            "Email",
            viewModel.email,
            { viewModel.email = it },
            placeholder = "nama@email.com",
            error = viewModel.fieldErrors["email"],
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
        )
        PasswordField(
            "Password",
            viewModel.password,
            { viewModel.password = it },
            error = viewModel.fieldErrors["password"],
            onDone = viewModel::login,
        )
        PrimaryButton("Masuk", viewModel::login, enabled = !viewModel.busy)
    }
}

@Composable
internal fun SwitchLink(question: String, action: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Pertanyaan boleh turun baris pada huruf besar, tombolnya tidak boleh terpotong per huruf.
        Text(question, Modifier.weight(1f, fill = false), color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick) { Text(action, maxLines = 1, softWrap = false) }
    }
}
