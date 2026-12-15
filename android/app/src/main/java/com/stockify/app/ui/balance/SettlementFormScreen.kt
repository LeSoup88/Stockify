package com.stockify.app.ui.balance

import android.content.ContentResolver
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewModelScope
import com.stockify.app.R
import com.stockify.app.data.remote.ApiException
import com.stockify.app.data.repository.AccountRepository
import com.stockify.app.data.repository.BalanceRepository
import com.stockify.app.data.remote.decodeSampled
import com.stockify.app.model.BalanceDetail
import com.stockify.app.model.MAX_PROOF_BYTES
import com.stockify.app.model.ProofFile
import com.stockify.app.model.proofSizeError
import com.stockify.app.ui.FormViewModel
import com.stockify.app.ui.appViewModel
import com.stockify.app.ui.components.Avatar
import com.stockify.app.ui.components.ConfirmDialog
import com.stockify.app.ui.components.EmptyState
import com.stockify.app.ui.components.ErrorState
import com.stockify.app.ui.components.InfoBox
import com.stockify.app.ui.components.LoadingState
import com.stockify.app.ui.components.LocalShowMessage
import com.stockify.app.ui.components.MoneyField
import com.stockify.app.ui.components.PrimaryButton
import com.stockify.app.ui.components.ScreenColumn
import com.stockify.app.ui.components.StockifyCard
import com.stockify.app.ui.components.SummaryCard
import com.stockify.app.ui.components.WarningBox
import com.stockify.app.ui.rupiah
import com.stockify.app.ui.settlementAmountError
import androidx.compose.ui.platform.LocalContext
import com.stockify.app.ui.components.ProofPicker
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** D3 (aku membayar ke [userId]) dan D5 ([receiving]: aku mencatat uang dari [userId]). */
class SettlementFormViewModel(
    private val account: AccountRepository,
    private val repository: BalanceRepository,
    private val userId: String,
    val receiving: Boolean,
    private val oldHousehold: String?,
) : FormViewModel() {
    /** Satu form = satu ID, termasuk setelah rotasi dan "Coba lagi", jadi tidak tercatat dobel. */
    private val id = UUID.randomUUID().toString()

    var detail by mutableStateOf<BalanceDetail?>(null)
        private set
    var loadError by mutableStateOf<String?>(null)
        private set

    /** Hanya angka; terisi sisa utang saat pertama dimuat. */
    var amount by mutableStateOf("")
        private set

    /** Bukti transfer yang dipilih (D3). Di ViewModel, jadi bertahan saat layar diputar dan saat "Coba lagi". */
    var proof by mutableStateOf<ProofFile?>(null)
        private set
    var proofError by mutableStateOf<String?>(null)
        private set

    /** Dibaca penuh di sini (maks 4 MB + 1 byte), supaya ukurannya diperiksa sebelum dikirim. */
    fun pickProof(resolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            val read = withContext(Dispatchers.IO) {
                try {
                    val bytes = resolver.openInputStream(uri)?.use { it.readUpTo(MAX_PROOF_BYTES + 1) }
                    bytes?.let { it to (resolver.getType(uri) ?: "image/jpeg") }
                } catch (_: IOException) {
                    null
                } catch (_: SecurityException) {
                    null
                }
            }
            // Gambar rusak atau format yang tidak didukung HP ditolak di sini, supaya tidak terlampir tanpa terlihat.
            val error = proofSizeError(read?.first?.size ?: 0)
                ?: if (withContext(Dispatchers.IO) { decodeSampled(read!!.first, 200) } == null) "Gambar tidak bisa dibaca. Pilih gambar lain." else null
            proofError = error
            if (error == null && read != null) proof = ProofFile(read.first, read.second)
            clearError()
        }
    }

    fun removeProof() {
        proof = null
        proofError = null
        clearError()
    }

    /** Dialog "Tindakan ini tidak bisa dibatalkan" (D5). */
    var confirming by mutableStateOf(false)

    /** Hasil untuk snackbar; terisi berarti layar ditutup. */
    var done by mutableStateOf<String?>(null)
        private set

    /** Sisa utang ke arah form ini; 0 atau kurang = tidak ada yang bisa dilunasi. */
    val max get() = detail?.let { if (receiving) it.balance else -it.balance } ?: 0L

    /** Pengajuan menunggu yang menghalangi: milikku (D3) atau miliknya yang harus ditinjau dulu (D5). */
    val blocking get() = detail?.pending(fromMe = !receiving)

    fun load() {
        loadError = null
        viewModelScope.launch {
            try {
                fetch()
            } catch (e: ApiException) {
                loadError = e.message
            }
        }
    }

    private suspend fun fetch() {
        val first = detail == null
        detail = repository.get(account.householdId(oldHousehold), userId)
        if (first && max > 0) amount = max.toString()
    }

    fun typeAmount(value: String) {
        amount = value
        clearError()
    }

    fun save(confirmed: Boolean = false) {
        if (done != null) return
        submit("amount" to settlementAmountError(amount, max)) {
            if (receiving && !confirmed) {
                confirming = true
                return@submit
            }
            val household = account.householdId(oldHousehold)
            try {
                val saved = if (receiving) repository.recordCash(household, id, userId, amount.toLong())
                else repository.propose(household, id, userId, amount.toLong(), proof)
                // Kiriman ulang dijawab catatan pertama, yang nominalnya bisa berbeda dari isian sekarang.
                done = if (receiving) "Penerimaan ${rupiah(saved.amount)} dicatat"
                else "Pengajuan ${rupiah(saved.amount)} terkirim. Menunggu konfirmasi."
            } catch (e: ApiException) {
                // Saldo atau pengajuannya mungkin baru berubah.
                if (e.code != ApiException.NETWORK_ERROR && e.code != ApiException.UNKNOWN_ERROR) {
                    try {
                        fetch()
                    } catch (_: ApiException) {
                        // Pesan penolakannya lebih penting.
                    }
                }
                throw e
            }
        }
    }
}

/** D3 dan D5. [onReview]: buka D4 untuk pengajuan yang menghalangi D5. */
@Composable
fun SettlementFormScreen(
    userId: String,
    oldHousehold: String?,
    receiving: Boolean,
    onBack: () -> Unit,
    onDone: () -> Unit,
    onReview: (settlementId: String) -> Unit,
) {
    val viewModel = appViewModel {
        SettlementFormViewModel(it.accountRepository, it.balanceRepository, userId, receiving, oldHousehold)
    }
    // Juga setelah kembali dari D4: pengajuan yang menghalangi mungkin sudah ditanggapi.
    LifecycleResumeEffect(Unit) {
        viewModel.load()
        onPauseOrDispose {}
    }
    val showMessage = LocalShowMessage.current
    LaunchedEffect(viewModel.done) {
        viewModel.done?.let {
            showMessage(it)
            onDone()
        }
    }
    val detail = viewModel.detail
    val name = detail?.person?.name.orEmpty()
    val canSave = detail != null && viewModel.max > 0
    ScreenColumn(
        title = when {
            detail == null -> null
            receiving -> "Terima dari $name"
            else -> "Bayar ke $name"
        },
        onBack = onBack,
        bottom = {
            if (canSave) {
                viewModel.error?.let { InfoBox(it, isError = true) }
                PrimaryButton(
                    when {
                        viewModel.error != null -> "Coba lagi"
                        receiving -> "Catat Penerimaan"
                        else -> "Ajukan Pelunasan"
                    },
                    { viewModel.save() },
                    // DESIGN bagian 8: nonaktif, bukan hilang, selama ada pengajuan yang menghalangi.
                    enabled = !viewModel.busy && viewModel.blocking == null,
                )
            }
        },
    ) {
        val loadError = viewModel.loadError
        when {
            detail != null -> Form(viewModel, name, onReview)
            loadError != null -> ErrorState(loadError, onRetry = viewModel::load)
            else -> LoadingState()
        }
    }
    if (viewModel.confirming) {
        ConfirmDialog(
            title = "Catat penerimaan ${rupiah(viewModel.amount.toLongOrNull() ?: 0)}?",
            text = "Tindakan ini tidak bisa dibatalkan.",
            confirmText = "Catat",
            onConfirm = {
                viewModel.confirming = false
                viewModel.save(confirmed = true)
            },
            onDismiss = { viewModel.confirming = false },
        )
    }
}

@Composable
private fun Form(viewModel: SettlementFormViewModel, name: String, onReview: (String) -> Unit) {
    val receiving = viewModel.receiving
    val max = viewModel.max
    if (max <= 0) {
        EmptyState(
            R.drawable.ic_wallet,
            if (receiving) "$name tidak berutang ke kamu." else "Kamu tidak berutang ke $name.",
        )
        return
    }
    SummaryCard {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(viewModel.detail!!.person.avatarKey)
            Column {
                Text(
                    if (receiving) "$name berutang ke kamu" else "Sisa utangmu ke $name",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(rupiah(max), style = MaterialTheme.typography.displaySmall)
            }
        }
    }
    StockifyCard {
        MoneyField(
            if (receiving) "Nominal diterima" else "Nominal",
            viewModel.amount,
            viewModel::typeAmount,
            hint = if (receiving) "Boleh sebagian jika $name mencicil." else "Boleh dicicil, tidak harus sekaligus.",
            error = viewModel.fieldErrors["amount"],
            enabled = !viewModel.busy,
        )
    }
    if (!receiving) {
        val resolver = LocalContext.current.contentResolver
        // Photo Picker bawaan Android: tanpa izin penyimpanan.
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            uri?.let { viewModel.pickProof(resolver, it) }
        }
        ProofPicker(
            file = viewModel.proof,
            error = viewModel.proofError,
            enabled = !viewModel.busy,
            onPick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onRemove = viewModel::removeProof,
        )
    }
    val blocking = viewModel.blocking
    if (receiving) {
        InfoBox("Untuk pembayaran tunai. Penerimaan yang kamu catat langsung mengurangi saldo tanpa perlu konfirmasi.")
        if (blocking != null) {
            WarningBox(
                "$name punya 1 pengajuan yang menunggu (${rupiah(-blocking.amount)}). Tinjau dulu agar tidak tercatat dua kali.",
                icon = R.drawable.ic_clock,
            ) {
                val color = LocalContentColor.current
                TextButton({ onReview(blocking.id) }, contentPadding = PaddingValues(0.dp)) {
                    Text("Tinjau dulu", color = color, fontWeight = FontWeight.SemiBold, textDecoration = TextDecoration.Underline)
                }
            }
        }
    } else {
        InfoBox("Saldo baru berkurang setelah $name mengonfirmasi. Bayar tunai? Minta $name mencatat penerimaan.")
        if (blocking != null) {
            WarningBox(
                "Pengajuanmu ${rupiah(blocking.amount)} masih menunggu konfirmasi $name. Batalkan dulu di riwayat jika ingin mengubahnya.",
                icon = R.drawable.ic_clock,
            )
        }
    }
}

/** Membaca paling banyak [limit] byte, jadi file raksasa tidak pernah dimuat seluruhnya. */
internal fun InputStream.readUpTo(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(16 * 1024)
    while (out.size() < limit) {
        val n = read(buffer, 0, minOf(buffer.size, limit - out.size()))
        if (n < 0) break
        out.write(buffer, 0, n)
    }
    return out.toByteArray()
}
