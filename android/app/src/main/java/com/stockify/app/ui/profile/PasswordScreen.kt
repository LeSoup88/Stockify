package com.stockify.app.ui.profile

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.input.ImeAction
import com.stockify.app.ui.appViewModel
import com.stockify.app.ui.components.InfoBox
import com.stockify.app.ui.components.LocalShowMessage
import com.stockify.app.ui.components.PasswordField
import com.stockify.app.ui.components.PrimaryButton
import com.stockify.app.ui.components.ScreenColumn

/** E6. */
@Composable
fun PasswordScreen(onBack: () -> Unit) {
    val viewModel = appViewModel { PasswordViewModel(it.accountRepository) }
    val showMessage = LocalShowMessage.current
    LaunchedEffect(viewModel.done) {
        if (viewModel.done) {
            showMessage("Password diganti")
            onBack()
        }
    }
    ScreenColumn(
        title = "Ganti Password",
        onBack = onBack,
        bottom = { PrimaryButton("Simpan", viewModel::save, enabled = !viewModel.busy) },
    ) {
        Text(
            "HP lain yang memakai akunmu harus masuk lagi.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        viewModel.error?.let { InfoBox(it, isError = true) }
        PasswordField(
            "Password lama",
            viewModel.oldPassword,
            { viewModel.oldPassword = it },
            placeholder = "",
            error = viewModel.fieldErrors["oldPassword"],
            imeAction = ImeAction.Next,
        )
        PasswordField(
            "Password baru",
            viewModel.newPassword,
            { viewModel.newPassword = it },
            error = viewModel.fieldErrors["newPassword"],
            onDone = viewModel::save,
        )
    }
}
