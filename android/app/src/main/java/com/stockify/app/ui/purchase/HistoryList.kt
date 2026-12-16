package com.stockify.app.ui.purchase

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.stockify.app.R
import com.stockify.app.model.MonthSummary
import com.stockify.app.model.Purchase
import com.stockify.app.ui.TabScreen
import com.stockify.app.ui.components.EmptyState
import com.stockify.app.ui.components.IconTile
import com.stockify.app.ui.components.SecondaryButton
import com.stockify.app.ui.components.SummaryCard
import com.stockify.app.ui.components.largeText
import com.stockify.app.ui.dayLabel
import com.stockify.app.ui.monthLabel
import com.stockify.app.ui.rupiah
import java.time.LocalDate

/** C3, tab Riwayat di C1. [header] = judul dan pilihan tab. */
@Composable
fun HistoryList(
    viewModel: HistoryViewModel,
    header: @Composable () -> Unit,
    onOpen: (purchaseId: String) -> Unit,
    onPurchase: () -> Unit,
) {
    val history = viewModel.history
    val myId = viewModel.me?.user?.id
    TabScreen(viewModel, loaded = history != null, header = { header() }) {
        if (history == null) return@TabScreen
        Summary(history.monthSummary)
        if (history.purchases.isEmpty()) {
            EmptyState(
                R.drawable.empty_history,
                "Belum ada pembelian.",
                illustrated = true,
                actionText = "Catat pembelian",
                onAction = onPurchase,
            )
        }
        val today = LocalDate.now()
        for ((day, purchases) in history.purchases.byDay()) {
            Text(
                dayLabel(day, today),
                Modifier.padding(top = 4.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            for (purchase in purchases) PurchaseRow(purchase, myId) { onOpen(purchase.id) }
        }
        if (history.hasMore) SecondaryButton("Muat lagi", viewModel::loadMore, enabled = !viewModel.busy)
    }
}

@Composable
private fun Summary(summary: MonthSummary) {
    SummaryCard {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = CircleShape) {
                    Text(
                        monthLabel(LocalDate.now()),
                        Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                Text("Total belanja household", style = MaterialTheme.typography.bodyMedium)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(rupiah(summary.total), style = MaterialTheme.typography.displaySmall)
                Text("${summary.count} pembelian", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun PurchaseRow(purchase: Purchase, myId: String?, onClick: () -> Unit) {
    val large = largeText
    val amount = @Composable { Text(rupiah(purchase.total), style = MaterialTheme.typography.bodyLarge) }
    Surface(onClick, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
        Row(
            Modifier.heightIn(min = 72.dp).padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(R.drawable.ic_receipt_text)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    purchase.title(),
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "Dibayar ${purchase.payer.label(myId)} · ${purchase.lines.size} barang",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
                // Huruf besar: nominal turun ke bawah, karena nominal tidak pernah dipotong.
                if (large) amount()
            }
            if (!large) amount()
        }
    }
}
