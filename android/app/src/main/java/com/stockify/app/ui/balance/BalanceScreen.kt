package com.stockify.app.ui.balance

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.stockify.app.R
import com.stockify.app.data.repository.AccountRepository
import com.stockify.app.data.repository.BalanceRepository
import com.stockify.app.model.Balances
import com.stockify.app.model.PersonBalance
import com.stockify.app.ui.TabScreen
import com.stockify.app.ui.TabViewModel
import com.stockify.app.ui.appViewModel
import com.stockify.app.ui.components.Avatar
import com.stockify.app.ui.components.EmptyState
import com.stockify.app.ui.components.InfoBox
import com.stockify.app.ui.components.SmallButton
import com.stockify.app.ui.components.SummaryCard
import com.stockify.app.ui.components.TabTitle
import com.stockify.app.ui.components.largeText
import com.stockify.app.ui.rupiah
import com.stockify.app.ui.theme.StockifyColors

/** D1. */
class BalanceViewModel(
    account: AccountRepository,
    private val repository: BalanceRepository,
    oldHousehold: String?,
) : TabViewModel(account, oldHousehold) {
    var balances by mutableStateOf<Balances?>(null)
        private set

    override suspend fun fetch(householdId: String) {
        balances = repository.list(householdId)
    }
}

/** Biru = piutang (aku akan terima), oranye = utang (aku harus bayar), abu-abu = lunas. */
@Composable
fun balanceColor(balance: Long): Color = when {
    balance > 0 -> StockifyColors.Receivable.text
    balance < 0 -> StockifyColors.Debt.text
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

/** D1. [oldHousehold]: ID household lama yang dibuka dari kartu N2, null = tab Saldo. */
@Composable
fun BalanceScreen(
    oldHousehold: String? = null,
    onBack: (() -> Unit)? = null,
    onOpenOld: (householdId: String) -> Unit,
    onOpen: (userId: String) -> Unit,
    onPay: (userId: String) -> Unit,
    onReview: (settlementId: String) -> Unit,
    onPurchase: () -> Unit,
) {
    val viewModel = appViewModel { BalanceViewModel(it.accountRepository, it.balanceRepository, oldHousehold) }
    val balances = viewModel.balances
    TabScreen(
        viewModel,
        loaded = balances != null,
        title = "Saldo lama".takeIf { oldHousehold != null },
        onBack = onBack,
        header = {
            val me = viewModel.me
            if (oldHousehold == null) TabTitle("Saldo", me?.activeHousehold?.name.orEmpty())
            else me?.outstandingHouseholds?.find { it.id == oldHousehold }?.let {
                InfoBox("Kamu sudah bukan anggota ${it.name}. Di sini kamu hanya bisa melihat dan melunasi saldo yang tersisa.")
            }
        },
    ) {
        if (balances == null) return@TabScreen
        if (oldHousehold == null) OutstandingCards(viewModel.me?.outstandingHouseholds.orEmpty(), onOpenOld)
        val totals = @Composable { modifier: Modifier ->
            Total("Piutangmu", balances.receivable, R.drawable.ic_arrow_down_left, StockifyColors.Receivable.container, modifier)
            Total("Utangmu", -balances.debt, R.drawable.ic_arrow_up_right, StockifyColors.Debt.container, modifier)
        }
        // Huruf besar: bertumpuk, karena nominal tidak boleh terpotong.
        if (largeText) totals(Modifier.fillMaxWidth())
        else Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { totals(Modifier.weight(1f)) }
        val myId = viewModel.me?.user?.id
        val name = { id: String -> balances.people.find { it.userId == id }?.name ?: "Mantan anggota" }
        for (pending in balances.pending.filter { it.toUserId == myId }) {
            PendingCard("${name(pending.fromUserId)} · ${rupiah(pending.amount)}") { onReview(pending.id) }
        }
        Text("Per anggota", style = MaterialTheme.typography.titleMedium)
        if (oldHousehold == null && balances.people.all { it.balance == 0L }) {
            EmptyState(
                R.drawable.empty_balance,
                "Semua sudah lunas. Saldo muncul setelah ada pembelian yang dipatungkan.",
                illustrated = true,
                actionText = "Catat pembelian",
                onAction = onPurchase,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            for (person in balances.people) {
                val waiting = when {
                    balances.pending.any { it.fromUserId == person.userId } -> "1 menunggu"
                    balances.pending.any { it.toUserId == person.userId } -> "menunggu konfirmasi"
                    else -> null
                }
                PersonRow(person, waiting, { onPay(person.userId) }) { onOpen(person.userId) }
            }
        }
    }
}

@Composable
private fun Total(label: String, balance: Long, @DrawableRes icon: Int, tint: Color, modifier: Modifier) {
    Surface(modifier, shape = MaterialTheme.shapes.large) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(32.dp).background(tint, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(painterResource(icon), contentDescription = null, Modifier.size(18.dp), tint = balanceColor(balance))
                }
                Text(label, style = MaterialTheme.typography.bodyMedium)
            }
            Text(rupiah(kotlin.math.abs(balance)), color = balanceColor(balance), style = MaterialTheme.typography.titleLarge)
        }
    }
}

/** D1: pengajuan dari orang lain yang perlu ditinjau (D4). */
@Composable
private fun PendingCard(text: String, onReview: () -> Unit) {
    SummaryCard {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).background(MaterialTheme.colorScheme.surface, CircleShape), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_clock), contentDescription = null)
            }
            // Huruf besar: tombol pindah ke bawah teks, supaya kata tidak terpotong.
            val large = largeText
            Column(Modifier.weight(1f)) {
                Text("Pengajuan menunggu", style = MaterialTheme.typography.bodyLarge)
                Text(text, style = MaterialTheme.typography.bodyMedium)
                if (large) SmallButton("Tinjau", onReview)
            }
            if (!large) SmallButton("Tinjau", onReview)
        }
    }
}

/** "Berutang ke kamu", "Kamu berutang Rp15.000", atau "Lunas". */
fun balanceText(balance: Long) = when {
    balance > 0 -> "Berutang ke kamu"
    balance < 0 -> "Kamu berutang ${rupiah(-balance)}"
    else -> "Lunas"
}

@Composable
private fun PersonRow(person: PersonBalance, waiting: String?, onPay: () -> Unit, onClick: () -> Unit) {
    val large = largeText
    // Utangku sudah tertulis di keterangan, jadi tempat nominalnya dipakai tombol Bayar.
    val amount = @Composable {
        if (person.balance < 0) SmallButton("Bayar", onPay)
        else Text(rupiah(person.balance), color = balanceColor(person.balance), style = MaterialTheme.typography.bodyLarge)
    }
    Surface(onClick, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
        Row(
            Modifier.heightIn(min = 72.dp).padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(person.avatarKey)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(person.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull("Mantan anggota".takeIf { !person.isActive }, balanceText(person.balance), waiting)
                        .joinToString(" · "),
                    color = if (person.balance < 0) StockifyColors.Debt.text else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
                if (large) amount()
            }
            if (!large) amount()
        }
    }
}
