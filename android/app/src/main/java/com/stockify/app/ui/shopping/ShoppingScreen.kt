package com.stockify.app.ui.shopping

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.stockify.app.R
import com.stockify.app.model.Claimer
import com.stockify.app.model.Item
import com.stockify.app.model.ShoppingEntry
import com.stockify.app.model.kindLabel
import com.stockify.app.ui.TabScreen
import com.stockify.app.ui.appViewModel
import com.stockify.app.ui.components.Avatar
import com.stockify.app.ui.components.EmptyState
import com.stockify.app.ui.components.ItemHeading
import com.stockify.app.ui.components.LocalShowMessage
import com.stockify.app.ui.components.SmallButton
import com.stockify.app.ui.components.StockifyTextField
import com.stockify.app.ui.components.TabTitle
import com.stockify.app.ui.components.colors
import com.stockify.app.ui.components.itemIcon

/**
 * C1. Tab Riwayat dan centang "Catat Pembelian" menyusul di tahap 3.
 * [focusAdd] menaruh kursor di field tambah (dari menu N1).
 */
@Composable
fun ShoppingScreen(focusAdd: Boolean, onFocused: () -> Unit, onRemoved: () -> Unit) {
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
    val focus = remember { FocusRequester() }
    LaunchedEffect(focusAdd) {
        if (focusAdd) {
            focus.requestFocus()
            onFocused()
        }
    }
    val entries = viewModel.entries
    TabScreen(
        viewModel,
        loaded = entries != null,
        onRemoved = onRemoved,
        header = {
            TabTitle("Shopping List", viewModel.me?.activeHousehold?.name.orEmpty())
            AddField(viewModel, focus)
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
    }
}

@Composable
private fun AddField(viewModel: ShoppingViewModel, focus: FocusRequester) {
    val enabled = !viewModel.busy && viewModel.entries != null
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
        StockifyTextField(
            "Tambah ke daftar",
            viewModel.name,
            { viewModel.name = it },
            Modifier.weight(1f).focusRequester(focus),
            placeholder = "Mis. lampu kamar mandi",
            error = viewModel.fieldErrors["name"],
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { if (enabled) viewModel.add() }),
        )
        FilledIconButton(viewModel::add, Modifier.size(56.dp), enabled = enabled) {
            Icon(painterResource(R.drawable.ic_plus), contentDescription = "Tambahkan ke daftar")
        }
    }
    if (viewModel.suggestions.isNotEmpty()) Suggestions(viewModel.suggestions, enabled, viewModel::addItem)
}

@Composable
private fun Suggestions(items: List<Item>, enabled: Boolean, onPick: (Item) -> Unit) {
    Surface(shape = MaterialTheme.shapes.large) {
        Column {
            for (item in items) {
                ItemHeading(
                    itemIcon(item.iconKey).icon,
                    item.name,
                    "${item.status.label} · ${kindLabel(item.isPersonal)}",
                    Modifier
                        .fillMaxWidth()
                        .clickable(enabled, role = Role.Button) { onPick(item) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun EntryCard(entry: ShoppingEntry, viewModel: ShoppingViewModel) {
    val item = entry.item
    Surface(shape = MaterialTheme.shapes.large) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ItemHeading(
                    if (item == null) R.drawable.ic_shopping_cart else itemIcon(item.iconKey).icon,
                    entry.name,
                    if (item == null) "Entri bebas" else "${item.status.label} · ${kindLabel(item.isPersonal)}",
                    Modifier.weight(1f),
                    descriptionColor = item?.status?.colors?.text ?: MaterialTheme.colorScheme.onSurfaceVariant,
                    neutral = item == null,
                )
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
private fun ClaimerName(claimer: Claimer, text: String, modifier: Modifier) {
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
