package com.stockify.app.ui.balance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewModelScope
import com.stockify.app.R
import com.stockify.app.data.remote.ApiException
import com.stockify.app.data.repository.AccountRepository
import com.stockify.app.data.repository.BalanceRepository
import com.stockify.app.model.BalanceDetail
import com.stockify.app.model.BalanceEntry
import com.stockify.app.ui.appViewModel
import com.stockify.app.ui.components.Avatar
import com.stockify.app.ui.components.EmptyState
import com.stockify.app.ui.components.ErrorState
import com.stockify.app.ui.components.IconTile
import com.stockify.app.ui.components.LoadingState
import com.stockify.app.ui.components.PrimaryButton
import com.stockify.app.ui.components.ScreenColumn
import com.stockify.app.ui.components.SummaryCard
import com.stockify.app.ui.components.largeText
import com.stockify.app.ui.dayLabel
import com.stockify.app.ui.localDate
import com.stockify.app.ui.purchase.title
import com.stockify.app.ui.rupiah
import java.time.LocalDate
import kotlinx.coroutines.launch

/** D2. */
class BalanceDetailViewModel(
    private val account: AccountRepository,
    private val repository: BalanceRepository,
    private val userId: String,
) : ViewModel() {
    var detail by mutableStateOf<BalanceDetail?>(null)
        private set
    var loadError by mutableStateOf<String?>(null)
        private set

    fun load() {
        loadError = null
        viewModelScope.launch {
            try {
                detail = repository.get(account.householdId(), userId)
            } catch (e: ApiException) {
                loadError = e.message
            }
        }
    }
}

/** "Kamu berutang ke Budi", "Budi berutang ke kamu", atau "Kamu dan Budi sudah lunas". */
fun pairText(name: String, balance: Long) = when {
    balance > 0 -> "$name berutang ke kamu"
    balance < 0 -> "Kamu berutang ke $name"
    else -> "Kamu dan $name sudah lunas"
}

/** D2. Pelunasan dan tombol Bayar / Catat Penerimaan menyusul di tahap 4. */
@Composable
fun BalanceDetailScreen(
    userId: String,
    onBack: () -> Unit,
    onOpenPurchase: (purchaseId: String) -> Unit,
    onPay: (userId: String) -> Unit,
) {
    val viewModel = appViewModel { BalanceDetailViewModel(it.accountRepository, it.balanceRepository, userId) }
    // Dimuat ulang setelah kembali dari C4, karena pembeliannya mungkin dihapus.
    LifecycleResumeEffect(Unit) {
        viewModel.load()
        onPauseOrDispose {}
    }
    val detail = viewModel.detail
    ScreenColumn(
        title = detail?.let { "Kamu & ${it.person.name}" } ?: "Saldo",
        onBack = onBack,
        bottom = {
            if (detail != null && detail.balance < 0) {
                PrimaryButton("Bayar ${rupiah(-detail.balance)}", { onPay(userId) })
            }
        },
    ) {
        val loadError = viewModel.loadError
        when {
            detail != null -> Content(detail, onOpenPurchase)
            loadError != null -> ErrorState(loadError, onRetry = viewModel::load)
            else -> LoadingState()
        }
    }
}

@Composable
private fun Content(detail: BalanceDetail, onOpenPurchase: (String) -> Unit) {
    SummaryCard {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(detail.person.avatarKey)
            Column {
                Text(pairText(detail.person.name, detail.balance), style = MaterialTheme.typography.bodyMedium)
                Text(rupiah(kotlin.math.abs(detail.balance)), style = MaterialTheme.typography.displaySmall)
            }
        }
    }
    Text("Riwayat", style = MaterialTheme.typography.titleMedium)
    val purchases = detail.history.filter { it.type == "purchase" }
    if (purchases.isEmpty()) EmptyState(R.drawable.ic_receipt_text, "Belum ada tagihan di antara kalian.")
    val today = LocalDate.now()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        for (entry in purchases) EntryRow(entry, detail.person.name, today) { onOpenPurchase(entry.id) }
    }
}

@Composable
private fun EntryRow(entry: BalanceEntry, name: String, today: LocalDate, onClick: () -> Unit) {
    val large = largeText
    // Positif: aku yang membayar, jadi piutangku bertambah.
    val mine = entry.amount > 0
    val amount = @Composable {
        Column(horizontalAlignment = if (large) Alignment.Start else Alignment.End) {
            Text("+" + rupiah(kotlin.math.abs(entry.amount)), color = balanceColor(entry.amount), style = MaterialTheme.typography.bodyLarge)
            Text(
                if (mine) "piutangmu" else "utangmu",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
    Surface(onClick, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
        Row(
            Modifier.heightIn(min = 72.dp).padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(R.drawable.ic_receipt_text, neutral = !mine)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (mine) "Pembelian olehmu" else "Pembelian oleh $name",
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    dayLabel(localDate(entry.date), today) + " · " + entry.lines.joinToString(", ") { it.title() },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = if (large) 3 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (large) amount()
            }
            if (!large) amount()
        }
    }
}
