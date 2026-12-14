package com.stockify.app.ui.shopping

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.stockify.app.R
import com.stockify.app.model.Person
import com.stockify.app.model.ShoppingEntry
import com.stockify.app.model.kindLabel
import com.stockify.app.ui.TabScreen
import com.stockify.app.ui.appViewModel
import com.stockify.app.ui.purchase.HistoryList
import com.stockify.app.ui.purchase.HistoryViewModel
import com.stockify.app.ui.components.AddItemField
import com.stockify.app.ui.components.Avatar
import com.stockify.app.ui.components.EmptyState
import com.stockify.app.ui.components.ItemHeading
import com.stockify.app.ui.components.LocalShowMessage
import com.stockify.app.ui.components.Segmented
import com.stockify.app.ui.components.SmallButton
import com.stockify.app.ui.components.TabTitle
import com.stockify.app.ui.components.colors
import com.stockify.app.ui.components.itemIcon

/**
 * C1. [focusAdd] menaruh kursor di field tambah (dari menu N1). [purchaseSaved]: pembelian baru
 * saja dicatat, jadi centangnya dilepas.
 */
@Composable
fun ShoppingScreen(
    focusAdd: Boolean,
    onFocused: () -> Unit,
    purchaseSaved: Boolean,
    onPurchaseSeen: () -> Unit,
    onPurchase: (entryIds: List<String>) -> Unit,
    onOpenPurchase: (purchaseId: String) -> Unit,
    onRemoved: () -> Unit,
) {
    val viewModel = appViewModel {
        ShoppingViewModel(it.accountRepository, it.shoppingListRepository, it.itemRepository)
    }
    val showMessage = LocalShowMessage.current
    LaunchedEffect(viewModel.error) {
        viewModel.error?.let {
            viewModel.clearError()
            showMessage(it)
        }
    }
    var history by rememberSaveable { mutableStateOf(false) }
    val header = @Composable {
        TabTitle("Shopping List", viewModel.me?.activeHousehold?.name.orEmpty())
        Segmented(listOf(false to "Daftar", true to "Riwayat"), history, { history = it })
    }
    if (history) {
        val historyViewModel = appViewModel { HistoryViewModel(it.accountRepository, it.purchaseRepository) }
        HistoryList(historyViewModel, header, onOpenPurchase, { onPurchase(emptyList()) }, onRemoved)
        return
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(focusAdd) {
        if (focusAdd) {
            history = false
            focus.requestFocus()
            onFocused()
        }
    }
    LaunchedEffect(purchaseSaved) {
        if (purchaseSaved) {
            viewModel.clearSelection()
            onPurchaseSeen()
        }
    }
    val selected = viewModel.selected
    Box {
        ShoppingList(viewModel, focus, header, onRemoved)
        if (selected.isNotEmpty()) {
            SelectionBar(selected.size, { onPurchase(selected) }, Modifier.align(Alignment.BottomCenter))
        }
    }
}

/** Melayang di atas tombol + (DESIGN bagian 5). */
@Composable
private fun SelectionBar(count: Int, onPurchase: () -> Unit, modifier: Modifier) {
    Surface(modifier.fillMaxWidth().padding(horizontal = 16.dp), shape = CircleShape, shadowElevation = 8.dp) {
        Row(
            Modifier.padding(start = 20.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("$count dipilih", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Button(onPurchase, Modifier.heightIn(min = 48.dp), shape = CircleShape) { Text("Catat Pembelian") }
        }
    }
}

@Composable
private fun ShoppingList(
    viewModel: ShoppingViewModel,
    focus: FocusRequester,
    header: @Composable () -> Unit,
    onRemoved: () -> Unit,
) {
    val entries = viewModel.entries
    TabScreen(
        viewModel,
        loaded = entries != null,
        onRemoved = onRemoved,
        header = {
            header()
            AddItemField(
                "Tambah ke daftar",
                viewModel.name,
                { viewModel.name = it },
                viewModel.suggestions,
                viewModel::add,
                viewModel::addItem,
                Modifier.focusRequester(focus),
                error = viewModel.fieldErrors["name"],
                enabled = !viewModel.busy && entries != null,
            )
        },
    ) {
        if (entries.orEmpty().isEmpty()) {
            EmptyState(
                R.drawable.ic_shopping_cart,
                "Tidak ada yang perlu dibeli. Barang yang hampir habis muncul di sini secara otomatis.",
                actionText = "Tambah ke daftar",
                onAction = { focus.requestFocus() },
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            for (entry in entries.orEmpty()) EntryCard(entry, viewModel)
        }
        // Tempat untuk bar "n dipilih", supaya entri terakhir tidak tertutup.
        if (viewModel.selected.isNotEmpty()) Spacer(Modifier.height(64.dp))
    }
}

@Composable
private fun EntryCard(entry: ShoppingEntry, viewModel: ShoppingViewModel) {
    val item = entry.item
    val isChecked = entry.id in viewModel.selected
    Surface(
        shape = MaterialTheme.shapes.large,
        border = if (isChecked) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier
                        .weight(1f)
                        .clip(MaterialTheme.shapes.medium)
                        .toggleable(isChecked, role = Role.Checkbox) { viewModel.toggle(entry) },
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(isChecked, onCheckedChange = null)
                    ItemHeading(
                        if (item == null) R.drawable.ic_shopping_cart else itemIcon(item.iconKey).icon,
                        entry.name,
                        if (item == null) "Entri bebas" else "${item.status.label} · ${kindLabel(item.isPersonal)}",
                        descriptionColor = item?.status?.colors?.text ?: MaterialTheme.colorScheme.onSurfaceVariant,
                        neutral = item == null,
                    )
                }
                if (entry.canDelete) {
                    IconButton({ viewModel.delete(entry) }, enabled = !viewModel.busy) {
                        Icon(
                            painterResource(R.drawable.ic_x),
                            contentDescription = "Hapus ${entry.name} dari daftar",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            // Baris sendiri, supaya nama barang tidak terpotong di layar sempit atau huruf besar.
            ClaimRow(entry, viewModel)
        }
    }
}

@Composable
private fun ClaimRow(entry: ShoppingEntry, viewModel: ShoppingViewModel) {
    val claimer = entry.claimedBy
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            claimer == null ->
                SmallButton("Aku yang beli", { viewModel.claim(entry) }, enabled = !viewModel.busy)
            claimer.userId == viewModel.me?.user?.id -> {
                ClaimerName(claimer, "Kamu yang beli", Modifier.weight(1f))
                TextButton({ viewModel.unclaim(entry) }, enabled = !viewModel.busy) { Text("Batal") }
            }
            else -> ClaimerName(claimer, "${claimer.name} yang beli", Modifier.weight(1f))
        }
    }
}

@Composable
private fun ClaimerName(claimer: Person, text: String, modifier: Modifier) {
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(claimer.avatarKey, size = 32.dp)
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
