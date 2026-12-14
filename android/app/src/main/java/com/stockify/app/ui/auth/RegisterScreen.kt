package com.stockify.app.ui.auth

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import com.stockify.app.R
import com.stockify.app.ui.appViewModel
import com.stockify.app.ui.components.Illustration
import com.stockify.app.ui.components.InfoBox
import com.stockify.app.ui.components.PasswordField
import com.stockify.app.ui.components.PrimaryButton
import com.stockify.app.ui.components.ScreenColumn
import com.stockify.app.ui.components.StockifyTextField

/** A2. */
@Composable
fun RegisterScreen(onBack: () -> Unit) {
    val viewModel = appViewModel { RegisterViewModel(it.accountRepository) }
    ScreenColumn(onBack = onBack, bottom = { SwitchLink("Sudah punya akun?", "Masuk", onBack) }) {
        Illustration(R.drawable.ic_house_plus, R.drawable.ic_box)
        Text("Buat akun baru", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Catat stok, belanja, dan patungan bareng teman serumah.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        viewModel.error?.let { InfoBox(it, isError = true) }
        StockifyTextField(
            "Nama",
            viewModel.name,
            { viewModel.name = it },
            placeholder = "Nama panggilan",
            error = viewModel.fieldErrors["name"],
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next,
            ),
        )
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
            onDone = viewModel::register,
        )
        PrimaryButton("Daftar", viewModel::register, enabled = !viewModel.busy)
    }
}
