package com.stockify.app.ui.household

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.stockify.app.model.Member
import com.stockify.app.ui.appViewModel
import com.stockify.app.ui.components.Avatar
import com.stockify.app.ui.components.ConfirmDialog
import com.stockify.app.ui.components.DangerButton
import com.stockify.app.ui.components.ErrorState
import com.stockify.app.ui.components.InfoBox
import com.stockify.app.ui.components.LoadingState
import com.stockify.app.ui.components.LocalShowMessage
import com.stockify.app.ui.components.PrimaryButton
import com.stockify.app.ui.components.ScreenColumn
import com.stockify.app.ui.components.SecondaryButton
import com.stockify.app.ui.components.SmallButton
import com.stockify.app.ui.components.StockifyCard
import com.stockify.app.ui.components.StockifyTextField
import com.stockify.app.ui.components.SummaryCard
import com.stockify.app.ui.components.largeText
import com.stockify.app.ui.fullDate
import com.stockify.app.ui.localDate

/** E2, hanya untuk owner. */
@Composable
fun ManageHouseholdScreen(onBack: () -> Unit, onDeleted: () -> Unit) {
    val viewModel = appViewModel {
        ManageHouseholdViewModel(it.accountRepository, it.householdRepository)
    }
    val showMessage = LocalShowMessage.current
    LaunchedEffect(viewModel.message) {
        viewModel.message?.let {
            viewModel.message = null
            showMessage(it)
        }
    }
    LaunchedEffect(viewModel.demoted) { if (viewModel.demoted) onBack() }
    LaunchedEffect(viewModel.deleted) { if (viewModel.deleted) onDeleted() }
    val household = viewModel.household
    ScreenColumn(
        title = "Kelola Household",
        onBack = onBack,
        bottom = {
            if (household != null) {
                viewModel.error?.let { InfoBox(it, isError = true) }
                DangerButton("Hapus household", { viewModel.confirming = ManageAction.Delete }, enabled = !viewModel.busy)
            }
        },
    ) {
        val loadError = viewModel.loadError
        if (household == null) {
            if (loadError == null) LoadingState() else ErrorState(loadError, onRetry = viewModel::load)
            return@ScreenColumn
        }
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
        if (viewModel.others.isNotEmpty()) {
            Text("Anggota", style = MaterialTheme.typography.titleMedium)
            for (member in viewModel.others) MemberCard(member, viewModel)
            Text(
                "Anggota yang dikeluarkan tetap tercatat di riwayat tagihan beserta utangnya.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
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
    when (val action = viewModel.confirming) {
        null -> Unit
        is ManageAction.Transfer -> Confirm(
            viewModel,
            action,
            "Jadikan ${action.member.name} owner?",
            "Kamu akan menjadi anggota biasa.",
            "Jadikan owner",
        )
        is ManageAction.Remove -> Confirm(
            viewModel,
            action,
            "Keluarkan ${action.member.name}?",
            // Owner tidak boleh tahu saldo orang lain (PRD bagian 7), jadi kalimatnya bersyarat.
            "Barang pribadinya dihapus dan kode undangan diganti. Jika saldonya belum nol, ia tetap bisa melunasi utang-piutangnya.",
            "Keluarkan",
        )
        ManageAction.Delete -> DeleteHouseholdDialog(
            household?.name.orEmpty(),
            "Hapus",
            onConfirm = { viewModel.confirm(action) },
            onDismiss = { viewModel.confirming = null },
        )
    }
}

@Composable
private fun Confirm(viewModel: ManageHouseholdViewModel, action: ManageAction, title: String, text: String, confirmText: String) =
    ConfirmDialog(title, text, confirmText, { viewModel.confirm(action) }, { viewModel.confirming = null })

@Composable
private fun MemberCard(member: Member, viewModel: ManageHouseholdViewModel) {
    StockifyCard {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(member.avatarKey)
            Column(Modifier.weight(1f)) {
                Text(member.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    "Member · bergabung ${fullDate(localDate(member.joinedAt))}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        val buttons = @Composable { modifier: Modifier ->
            SmallButton("Jadikan owner", { viewModel.confirming = ManageAction.Transfer(member) }, modifier, !viewModel.busy)
            SmallButton("Keluarkan", { viewModel.confirming = ManageAction.Remove(member) }, modifier, !viewModel.busy, danger = true)
        }
        // Huruf besar: bertumpuk, supaya kata tidak terpotong.
        if (largeText) Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { buttons(Modifier.fillMaxWidth()) }
        else Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { buttons(Modifier.weight(1f)) }
    }
}
