package com.stockify.app.ui.balance

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewModelScope
import com.stockify.app.R
import com.stockify.app.data.remote.ApiException
import com.stockify.app.data.repository.AccountRepository
import com.stockify.app.data.repository.BalanceRepository
import com.stockify.app.model.BalanceDetail
import com.stockify.app.model.BalanceEntry
import com.stockify.app.ui.FormViewModel
import com.stockify.app.ui.appViewModel
import com.stockify.app.ui.components.Avatar
import com.stockify.app.ui.components.EmptyState
import com.stockify.app.ui.components.ErrorState
import com.stockify.app.ui.components.IconTile
import com.stockify.app.ui.components.InfoBox
import com.stockify.app.ui.components.LoadingState
import com.stockify.app.ui.components.LocalShowMessage
import com.stockify.app.ui.components.PrimaryButton
import com.stockify.app.ui.components.ProofButton
import com.stockify.app.ui.components.ScreenColumn
import com.stockify.app.ui.components.SmallButton
import com.stockify.app.ui.components.SummaryCard
import com.stockify.app.ui.components.largeText
import com.stockify.app.ui.dayLabel
import com.stockify.app.ui.localDate
import com.stockify.app.ui.purchase.title
import com.stockify.app.ui.rupiah
import com.stockify.app.ui.theme.StatusColors
import com.stockify.app.ui.theme.StockifyColors
import java.time.LocalDate
import kotlinx.coroutines.launch

/** D2. */
class BalanceDetailViewModel(
    private val account: AccountRepository,
    private val repository: BalanceRepository,
    private val userId: String,
    private val oldHousehold: String?,
) : FormViewModel() {
    var detail by mutableStateOf<BalanceDetail?>(null)
        private set
    var loadError by mutableStateOf<String?>(null)
        private set

    /** Hasil aksi untuk snackbar. */
    var message by mutableStateOf<String?>(null)

    fun load() {
        loadError = null
        viewModelScope.launch {
            try {
                detail = repository.get(account.householdId(oldHousehold), userId)
            } catch (e: ApiException) {
                loadError = e.message
            }
        }
    }

    /** Batalkan pengajuanku yang belum ditanggapi. Gagal pun dimuat ulang, karena mungkin baru ditanggapi. */
    fun cancel(entry: BalanceEntry) = submit {
        try {
            repository.cancel(account.householdId(oldHousehold), entry.id)
            message = "Pengajuan ${rupiah(entry.amount)} dibatalkan"
        } finally {
            load()
        }
    }
}

/** "Kamu berutang ke Budi", "Budi berutang ke kamu", atau "Kamu dan Budi sudah lunas". */
fun pairText(name: String, balance: Long) = when {
    balance > 0 -> "$name berutang ke kamu"
    balance < 0 -> "Kamu berutang ke $name"
    else -> "Kamu dan $name sudah lunas"
}

/** D2. [oldHousehold]: ID household lama (N2), null = household aktif. */
@Composable
fun BalanceDetailScreen(
    userId: String,
    oldHousehold: String?,
    onBack: () -> Unit,
    onOpenPurchase: (purchaseId: String) -> Unit,
    onPay: (userId: String) -> Unit,
    onReceive: (userId: String) -> Unit,
    onReview: (settlementId: String) -> Unit,
) {
    val viewModel = appViewModel { BalanceDetailViewModel(it.accountRepository, it.balanceRepository, userId, oldHousehold) }
    // Dimuat ulang setelah kembali dari C4, D3, D4, atau D5.
    LifecycleResumeEffect(Unit) {
        viewModel.load()
        onPauseOrDispose {}
    }
    val showMessage = LocalShowMessage.current
    LaunchedEffect(viewModel.message) {
        viewModel.message?.let {
            viewModel.message = null
            showMessage(it)
        }
    }
    val detail = viewModel.detail
    ScreenColumn(
        title = detail?.let { "Kamu & ${it.person.name}" } ?: "Saldo",
        onBack = onBack,
        bottom = {
            if (detail != null && detail.balance < 0) PrimaryButton("Bayar ${rupiah(-detail.balance)}", { onPay(userId) })
            if (detail != null && detail.balance > 0) PrimaryButton("Catat Penerimaan", { onReceive(userId) })
        },
    ) {
        val loadError = viewModel.loadError
        when {
            detail != null -> Content(viewModel, detail, oldHousehold, onOpenPurchase, onReview)
            loadError != null -> ErrorState(loadError, onRetry = viewModel::load)
            else -> LoadingState()
        }
    }
}

@Composable
private fun Content(
    viewModel: BalanceDetailViewModel,
    detail: BalanceDetail,
    oldHousehold: String?,
    onOpenPurchase: (String) -> Unit,
    onReview: (String) -> Unit,
) {
    SummaryCard {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(detail.person.avatarKey)
            Column {
                Text(pairText(detail.person.name, detail.balance), style = MaterialTheme.typography.bodyMedium)
                Text(rupiah(kotlin.math.abs(detail.balance)), style = MaterialTheme.typography.displaySmall)
            }
        }
    }
    viewModel.error?.let { InfoBox(it, isError = true) }
    Text("Riwayat", style = MaterialTheme.typography.titleMedium)
    if (detail.history.isEmpty()) EmptyState(R.drawable.ic_receipt_text, "Belum ada tagihan di antara kalian.")
    val today = LocalDate.now()
    val name = detail.person.name
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        for (entry in detail.history) {
            if (entry.isSettlement) {
                SettlementRow(entry, name, today) {
                    if (entry.hasProof) ProofButton(entry.id, oldHousehold)
                    when {
                        !entry.isPending -> Unit
                        entry.fromMe -> SmallButton("Batalkan", { viewModel.cancel(entry) }, enabled = !viewModel.busy)
                        else -> SmallButton("Tinjau", { onReview(entry.id) })
                    }
                }
            } else {
                PurchaseRow(entry, name, today) { onOpenPurchase(entry.id) }
            }
        }
    }
}

/** Baris riwayat: ikon, judul, keterangan, lalu [trailing] di kanan (di bawah saat huruf besar). */
@Composable
private fun EntryRow(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)?,
    trailing: @Composable () -> Unit,
) {
    val large = largeText
    val row = @Composable {
        Row(
            Modifier.heightIn(min = 72.dp).padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon()
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    subtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = if (large) 3 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (large) trailing()
            }
            if (!large) trailing()
        }
    }
    if (onClick != null) Surface(onClick, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) { row() }
    else Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) { row() }
}

@Composable
private fun PurchaseRow(entry: BalanceEntry, name: String, today: LocalDate, onClick: () -> Unit) {
    // Positif: aku yang membayar, jadi piutangku bertambah.
    val mine = entry.amount > 0
    EntryRow(
        icon = { IconTile(R.drawable.ic_receipt_text, neutral = !mine) },
        title = if (mine) "Pembelian olehmu" else "Pembelian oleh $name",
        subtitle = dayLabel(localDate(entry.date), today) + " · " + entry.lines.joinToString(", ") { it.title() },
        onClick = onClick,
    ) {
        Column(horizontalAlignment = if (largeText) Alignment.Start else Alignment.End) {
            Text("+" + rupiah(kotlin.math.abs(entry.amount)), color = balanceColor(entry.amount), style = MaterialTheme.typography.bodyLarge)
            Text(
                if (mine) "piutangmu" else "utangmu",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

/** Pengajuan menunggu, pelunasan dikonfirmasi, atau pengajuan ditolak. [action]: Batalkan atau Tinjau. */
@Composable
private fun SettlementRow(entry: BalanceEntry, name: String, today: LocalDate, action: @Composable () -> Unit) {
    val (label, colors, @DrawableRes icon) = when (entry.status) {
        "confirmed" -> Triple("Dikonfirmasi", StockifyColors.Safe, R.drawable.ic_check)
        "rejected" -> Triple("Ditolak", StockifyColors.Empty, R.drawable.ic_x)
        else -> Triple("Menunggu", StockifyColors.Warning, R.drawable.ic_clock)
    }
    val title = when (entry.status) {
        "confirmed" -> "Pelunasan dikonfirmasi"
        "rejected" -> "Pengajuan ditolak"
        else -> if (entry.fromMe) "Pengajuanmu" else "Pengajuan $name"
    }
    val detail = entry.rejectReason?.let { "\"$it\"" } ?: if (entry.fromMe) "kamu ke $name" else "$name ke kamu"
    EntryRow(
        icon = { StatusIcon(icon, colors) },
        title = title,
        subtitle = dayLabel(localDate(entry.date), today) + " · " + detail,
        onClick = null,
    ) {
        Column(
            horizontalAlignment = if (largeText) Alignment.Start else Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                rupiah(kotlin.math.abs(entry.amount)),
                color = if (entry.status == "confirmed") colors.text else MaterialTheme.colorScheme.onSurfaceVariant,
                textDecoration = if (entry.status == "rejected") TextDecoration.LineThrough else null,
                style = MaterialTheme.typography.bodyLarge,
            )
            Surface(shape = CircleShape, color = colors.container, contentColor = colors.text) {
                Text(label, Modifier.padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
            }
            action()
        }
    }
}

@Composable
private fun StatusIcon(@DrawableRes icon: Int, colors: StatusColors) {
    Box(Modifier.size(48.dp).background(colors.container, CircleShape), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(24.dp), tint = colors.text)
    }
}
