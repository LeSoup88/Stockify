package com.stockify.app.ui.household

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.stockify.app.ui.appViewModel
import com.stockify.app.ui.components.ErrorState
import com.stockify.app.ui.components.InfoBox
import com.stockify.app.ui.components.LoadingState
import com.stockify.app.ui.components.LocalShowMessage
import com.stockify.app.ui.components.PrimaryButton
import com.stockify.app.ui.components.ScreenColumn
import com.stockify.app.ui.components.SecondaryButton
import com.stockify.app.ui.components.StockifyCard
import com.stockify.app.ui.components.StockifyTextField
import com.stockify.app.ui.components.SummaryCard

/** E2, hanya untuk owner. Kelola anggota dan hapus household menyusul di tahap 5. */
@Composable
fun ManageHouseholdScreen(onBack: () -> Unit, onRemoved: () -> Unit) {
    val viewModel = appViewModel {
        ManageHouseholdViewModel(it.accountRepository, it.householdRepository)
    }
    val showMessage = LocalShowMessage.current
    LaunchedEffect(viewModel.removed) { if (viewModel.removed) onRemoved() }
    LaunchedEffect(viewModel.message) {
        viewModel.message?.let {
            viewModel.message = null
            showMessage(it)
        }
    }
    ScreenColumn(title = "Kelola Household", onBack = onBack) {
        val household = viewModel.household
        val loadError = viewModel.loadError
        if (household == null) {
            if (loadError == null) LoadingState() else ErrorState(loadError, onRetry = viewModel::load)
            return@ScreenColumn
        }
        viewModel.error?.let { InfoBox(it, isError = true) }
        StockifyCard {
            StockifyTextField(
                "Nama household",
                viewModel.name,
                { viewModel.name = it },
                error = viewModel.fieldErrors["name"],
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { viewModel.rename() }),
            )
            PrimaryButton(
                "Simpan nama",
                viewModel::rename,
                Modifier.padding(top = 12.dp),
                enabled = !viewModel.busy,
            )
        }
        SummaryCard {
            Text("Kode undangan", style = MaterialTheme.typography.titleMedium)
            Text(household.inviteCode, style = MaterialTheme.typography.displaySmall)
            Text("Kode lama langsung tidak berlaku.", style = MaterialTheme.typography.bodySmall)
            SecondaryButton(
                "Reset kode",
                viewModel::resetCode,
                Modifier.padding(top = 12.dp),
                enabled = !viewModel.busy,
            )
        }
    }
}
