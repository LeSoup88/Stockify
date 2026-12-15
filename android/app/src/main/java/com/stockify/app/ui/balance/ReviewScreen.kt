package com.stockify.app.ui.balance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import com.stockify.app.R
import com.stockify.app.data.remote.ApiException
import com.stockify.app.data.repository.AccountRepository
import com.stockify.app.data.repository.BalanceRepository
import com.stockify.app.model.PendingSettlement
import com.stockify.app.model.PersonBalance
import com.stockify.app.ui.FormViewModel
import com.stockify.app.ui.appViewModel
import com.stockify.app.ui.components.Avatar
import com.stockify.app.ui.components.ConfirmDialog
import com.stockify.app.ui.components.EmptyState
import com.stockify.app.ui.components.ErrorState
import com.stockify.app.ui.components.InfoBox
import com.stockify.app.ui.components.LoadingState
import com.stockify.app.ui.components.LocalShowMessage
import com.stockify.app.ui.components.PrimaryButton
import com.stockify.app.ui.components.ProofPreview
import com.stockify.app.ui.components.ScreenColumn
import com.stockify.app.ui.components.SecondaryButton
import com.stockify.app.ui.components.StockifyCard
import com.stockify.app.ui.components.StockifyTextField
import com.stockify.app.ui.components.WarningBox
import com.stockify.app.ui.components.largeText
import com.stockify.app.ui.dateTime
import com.stockify.app.ui.rejectReasonError
import com.stockify.app.ui.rupiah
import kotlinx.coroutines.launch

/** Pengajuan yang ditinjau beserta pengajunya. [person] null jika ia sudah tidak tampil di saldo. */
class Review(val settlement: PendingSettlement, val person: PersonBalance?)

/** D4. */
class ReviewViewModel(
    private val account: AccountRepository,
    private val repository: BalanceRepository,
    private val settlementId: String,
    val oldHousehold: String?,
) : FormViewModel() {
    /** null di dalam [Result] = sudah ditanggapi atau dibatalkan. */
    var review by mutableStateOf<Result<Review?>?>(null)
        private set

    /** Tombol Tolak pertama kali membuka field alasan (DESIGN bagian 8). */
    var rejecting by mutableStateOf(false)
        private set
    var reason by mutableStateOf("")
        private set
    var confirming by mutableStateOf(false)

    var done by mutableStateOf<String?>(null)
        private set

    init {
        load()
    }

    fun load() {
        review = null
        viewModelScope.launch {
            review = try {
                val balances = repository.list(account.householdId(oldHousehold))
                val settlement = balances.pending.find { it.id == settlementId }
                Result.success(settlement?.let { s -> Review(s, balances.people.find { it.userId == s.fromUserId }) })
            } catch (e: ApiException) {
                Result.failure(e)
            }
        }
    }

    fun typeReason(value: String) {
        reason = value
        clearError()
    }

    fun confirm() = submit {
        respond {
            val saved = repository.confirm(account.householdId(oldHousehold), settlementId)
            done = "Pelunasan ${rupiah(saved.amount)} dikonfirmasi"
        }
    }

    fun reject() {
        if (!rejecting) {
            rejecting = true
            return
        }
        submit("reason" to rejectReasonError(reason)) {
            respond {
                repository.reject(account.householdId(oldHousehold), settlementId, reason.trim())
                done = "Pengajuan ditolak"
            }
        }
    }

    /** Pengajuan yang baru dibatalkan atau ditanggapi: dimuat ulang, jadi layar menjelaskannya. */
    private suspend fun respond(request: suspend () -> Unit) {
        try {
            request()
        } catch (e: ApiException) {
            if (e.code == "SETTLEMENT_NOT_FOUND" || e.code == "SETTLEMENT_NOT_PENDING") load()
            throw e
        }
    }
}

/** D4. */
@Composable
fun ReviewScreen(settlementId: String, oldHousehold: String?, onBack: () -> Unit, onDone: () -> Unit) {
    val viewModel = appViewModel { ReviewViewModel(it.accountRepository, it.balanceRepository, settlementId, oldHousehold) }
    val showMessage = LocalShowMessage.current
    LaunchedEffect(viewModel.done) {
        viewModel.done?.let {
            showMessage(it)
            onDone()
        }
    }
    val review = viewModel.review?.getOrNull()
    ScreenColumn(
        title = "Tinjau Pengajuan",
        onBack = onBack,
        bottom = {
            if (review != null) {
                viewModel.error?.let { InfoBox(it, isError = true) }
                val buttons = @Composable { modifier: Modifier ->
                    SecondaryButton("Tolak", viewModel::reject, modifier, enabled = !viewModel.busy)
                    PrimaryButton("Konfirmasi", { viewModel.confirming = true }, modifier, enabled = !viewModel.busy)
                }
                // Huruf besar: bertumpuk, supaya "Konfirmasi" tidak terpotong.
                if (largeText) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { buttons(Modifier) }
                else Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { buttons(Modifier.weight(1f)) }
            }
        },
    ) {
        val result = viewModel.review
        when {
            result == null -> LoadingState()
            result.isFailure -> ErrorState(result.exceptionOrNull()?.message.orEmpty(), onRetry = viewModel::load)
            review == null -> EmptyState(R.drawable.ic_check, "Pengajuan ini sudah ditanggapi atau dibatalkan.")
            else -> Content(viewModel, review)
        }
    }
    if (viewModel.confirming && review != null) {
        ConfirmDialog(
            title = "Konfirmasi ${rupiah(review.settlement.amount)}?",
            text = "Tindakan ini tidak bisa dibatalkan.",
            confirmText = "Konfirmasi",
            onConfirm = {
                viewModel.confirming = false
                viewModel.confirm()
            },
            onDismiss = { viewModel.confirming = false },
        )
    }
}

@Composable
private fun Content(viewModel: ReviewViewModel, review: Review) {
    val settlement = review.settlement
    val name = review.person?.name ?: "Mantan anggota"
    // Saldo positif = ia masih berutang kepadaku.
    val debt = review.person?.balance ?: 0L
    StockifyCard {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            review.person?.let { Avatar(it.avatarKey) }
            Column {
                Text(
                    "$name mengajukan pelunasan",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(rupiah(settlement.amount), style = MaterialTheme.typography.displaySmall)
                Text(
                    dateTime(settlement.createdAt) + " · sisa utang " + rupiah(maxOf(debt, 0)),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
    if (settlement.hasProof) ProofPreview(settlement.id, viewModel.oldHousehold)
    else InfoBox("$name tidak melampirkan bukti transfer.")
    WarningBox("Cek mutasi rekening atau e-wallet-mu dulu. Konfirmasi hanya jika uangnya sudah masuk.")
    // API: konfirmasi tetap diterima, karena uangnya memang sudah berpindah.
    if (settlement.amount > debt) {
        WarningBox(
            "Utang $name sekarang ${rupiah(maxOf(debt, 0))}, lebih kecil dari pengajuan ini. Mungkin ada " +
                "pembelian yang dihapus. Jika dikonfirmasi, kamu akan berutang ${rupiah(settlement.amount - debt)} ke $name.",
        )
    }
    if (viewModel.rejecting) {
        StockifyTextField(
            "Alasan penolakan",
            viewModel.reason,
            viewModel::typeReason,
            placeholder = "Mis. nominal kurang, transfer belum masuk",
            error = viewModel.fieldErrors["reason"],
            enabled = !viewModel.busy,
            singleLine = false,
        )
    }
}
