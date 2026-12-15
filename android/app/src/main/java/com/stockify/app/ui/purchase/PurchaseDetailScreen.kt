package com.stockify.app.ui.purchase

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import com.stockify.app.R
import com.stockify.app.data.remote.ApiException
import com.stockify.app.data.repository.AccountRepository
import com.stockify.app.data.repository.PurchaseRepository
import com.stockify.app.model.Purchase
import com.stockify.app.model.PurchaseLine
import com.stockify.app.ui.FormViewModel
import com.stockify.app.ui.appViewModel
import com.stockify.app.ui.components.ConfirmDialog
import com.stockify.app.ui.components.DangerButton
import com.stockify.app.ui.components.ErrorState
import com.stockify.app.ui.components.InfoBox
import com.stockify.app.ui.components.ItemHeading
import com.stockify.app.ui.components.LoadingState
import com.stockify.app.ui.components.LocalShowMessage
import com.stockify.app.ui.components.ScreenColumn
import com.stockify.app.ui.components.SummaryCard
import com.stockify.app.ui.components.itemIcon
import com.stockify.app.ui.components.largeText
import com.stockify.app.ui.fullDate
import com.stockify.app.ui.localDate
import com.stockify.app.ui.rupiah
import kotlinx.coroutines.launch

/** C4. */
class PurchaseDetailViewModel(
    private val account: AccountRepository,
    private val repository: PurchaseRepository,
    private val purchaseId: String,
    private val oldHousehold: String?,
) : FormViewModel() {
    var purchase by mutableStateOf<Purchase?>(null)
        private set
    var loadError by mutableStateOf<String?>(null)
        private set

    /** Hasil untuk snackbar; terisi berarti layar ditutup. */
    var done by mutableStateOf<String?>(null)
        private set

    val myId get() = account.me.value?.user?.id

    init {
        load()
    }

    fun load() {
        loadError = null
        viewModelScope.launch {
            try {
                purchase = repository.get(account.householdId(oldHousehold), purchaseId)
            } catch (e: ApiException) {
                loadError = e.message
            }
        }
    }

    fun delete() = submit {
        repository.delete(account.householdId(oldHousehold), purchaseId)
        done = "Pembelian dihapus"
    }
}

@Composable
fun PurchaseDetailScreen(purchaseId: String, oldHousehold: String?, onBack: () -> Unit) {
    val viewModel = appViewModel { PurchaseDetailViewModel(it.accountRepository, it.purchaseRepository, purchaseId, oldHousehold) }
    val showMessage = LocalShowMessage.current
    LaunchedEffect(viewModel.done) {
        viewModel.done?.let {
            showMessage(it)
            onBack()
        }
    }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val purchase = viewModel.purchase
    ScreenColumn(
        title = "Detail Pembelian",
        onBack = onBack,
        bottom = {
            if (purchase == null) return@ScreenColumn
            viewModel.error?.let { InfoBox(it, isError = true) }
            purchase.deleteBlockedReason?.let { InfoBox(it) }
            if (purchase.canDelete) {
                Text(
                    "Pencatat, pembayar, dan owner bisa menghapus pembelian ini.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
                DangerButton("Hapus", { confirmDelete = true }, enabled = !viewModel.busy)
            }
        },
    ) {
        val loadError = viewModel.loadError
        when {
            purchase != null -> Content(purchase, viewModel.myId)
            loadError != null -> ErrorState(loadError, onRetry = viewModel::load)
            else -> LoadingState()
        }
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = "Hapus pembelian?",
            text = "Saldo semua peserta dan stok akan berubah. Jika sudah dilunasi, utang bisa berbalik arah.",
            confirmText = "Hapus",
            onConfirm = {
                confirmDelete = false
                viewModel.delete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun Content(purchase: Purchase, myId: String?) {
    SummaryCard {
        Text("Total", style = MaterialTheme.typography.bodyMedium)
        Text(rupiah(purchase.total), Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.displaySmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Dibayar ${purchase.payer.label(myId)}")
            Chip(fullDate(localDate(purchase.purchasedAt)))
            Chip("Dicatat ${purchase.createdBy.label(myId)}")
        }
    }
    Text("Barang", style = MaterialTheme.typography.titleMedium)
    Surface(shape = MaterialTheme.shapes.large) {
        Column {
            purchase.lines.forEachIndexed { i, line ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.background)
                LineRow(line, myId)
            }
        }
    }
    Text("Bagian tiap orang", style = MaterialTheme.typography.titleMedium)
    Surface(shape = MaterialTheme.shapes.large) {
        Column {
            purchase.shares.sortedByDescending { it.userId == myId }.forEachIndexed { i, share ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.background)
                ShareRow(if (share.userId == myId) "Kamu" else share.name, share.amount)
            }
        }
    }
}

@Composable
private fun Chip(text: String) {
    Surface(shape = CircleShape) {
        Text(text, Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun LineRow(line: PurchaseLine, myId: String?) {
    val large = largeText
    val price = @Composable { Text(rupiah(line.price), style = MaterialTheme.typography.bodyLarge) }
    Row(
        Modifier.fillMaxWidth().padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ItemHeading(
            when {
                line.isMasked -> R.drawable.ic_lock
                line.iconKey == null -> R.drawable.ic_shopping_cart
                else -> itemIcon(line.iconKey).icon
            },
            line.title(),
            line.description(myId),
            Modifier.weight(1f),
            neutral = line.isMasked || line.iconKey == null,
        ) { if (large) price() }
        if (!large) price()
    }
}
