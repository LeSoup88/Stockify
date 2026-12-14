package com.stockify.app.ui.stock

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.stockify.app.R
import com.stockify.app.model.Item
import com.stockify.app.model.ItemStatus
import com.stockify.app.ui.MAX_QUANTITY
import com.stockify.app.ui.components.IconTile
import com.stockify.app.ui.components.InfoBox
import com.stockify.app.ui.components.PrimaryButton
import com.stockify.app.ui.components.SecondaryButton
import com.stockify.app.ui.components.StatusBadge
import com.stockify.app.ui.components.StatusDot
import com.stockify.app.ui.components.StockifyCard
import com.stockify.app.ui.components.colors
import com.stockify.app.ui.components.digitsOnly
import com.stockify.app.ui.components.itemIcon

/** B2. Error tampil di dalamnya, karena snackbar tertutup bottom sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockSheet(item: Item, viewModel: StockViewModel, onEdit: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = viewModel::close,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                IconTile(itemIcon(item.iconKey).icon, size = 64.dp)
                Column {
                    Text(item.name, style = MaterialTheme.typography.titleLarge)
                    Text(
                        itemDescription(item),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            viewModel.error?.let { InfoBox(it, isError = true) }
            if (item.quantity == null) StatusOptions(item, viewModel) else QuantityEditor(item, item.quantity, viewModel)
            InfoBox("Barang yang Hampir Habis atau Habis otomatis masuk Shopping List.")
            SecondaryButton(
                if (item.inShoppingList) "Sudah ada di Shopping List" else "Tambah ke Shopping List",
                { viewModel.addToShoppingList(item) },
                enabled = !viewModel.busy && !item.inShoppingList,
            )
            if (item.canEdit) SecondaryButton("Edit barang", onEdit, enabled = !viewModel.busy)
        }
    }
}

@Composable
private fun StatusOptions(item: Item, viewModel: StockViewModel) {
    Text("Ubah status", style = MaterialTheme.typography.titleMedium)
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        for (status in ItemStatus.entries) {
            val selected = status == item.status
            Surface(
                selected = selected,
                onClick = { viewModel.setStatus(item, status) },
                modifier = Modifier.fillMaxWidth().semantics { role = Role.RadioButton },
                enabled = !viewModel.busy,
                shape = MaterialTheme.shapes.large,
                contentColor = status.colors.text,
                border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
            ) {
                Row(
                    Modifier.heightIn(min = 60.dp).padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusDot(status, size = 12.dp)
                    Text(status.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    RadioButton(selected, onClick = null)
                }
            }
        }
    }
}

@Composable
private fun QuantityEditor(item: Item, saved: Int, viewModel: StockViewModel) {
    val draft = viewModel.quantity.toIntOrNull()
    fun step(by: Int) {
        viewModel.quantity = ((draft ?: 0) + by).coerceIn(0, MAX_QUANTITY).toString()
    }
    StatusBadge(item.status)
    PrimaryButton("-1 Pakai", { viewModel.use(item) }, enabled = !viewModel.busy && saved > 0)
    StockifyCard {
        Text("Koreksi jumlah", style = MaterialTheme.typography.bodyLarge)
        Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            StepButton(R.drawable.ic_minus, "Kurangi", enabled = (draft ?: 0) > 0) { step(-1) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                // Bisa diketik juga, supaya dari 0 ke 30 tidak perlu 30 kali tekan.
                BasicTextField(
                    viewModel.quantity,
                    { viewModel.quantity = digitsOnly(it).take(4) },
                    Modifier.fillMaxWidth().semantics { contentDescription = "Jumlah dalam ${item.unit}" },
                    textStyle = MaterialTheme.typography.displaySmall.copy(textAlign = TextAlign.Center),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                )
                Text(item.unit.orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            StepButton(R.drawable.ic_plus, "Tambah", enabled = (draft ?: 0) < MAX_QUANTITY) { step(1) }
        }
        SecondaryButton(
            "Simpan jumlah",
            { viewModel.saveQuantity(item) },
            enabled = !viewModel.busy && draft != null && draft != saved,
        )
    }
}

@Composable
private fun StepButton(icon: Int, label: String, enabled: Boolean, onClick: () -> Unit) {
    FilledIconButton(
        onClick,
        Modifier.size(48.dp),
        enabled = enabled,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
    ) { Icon(painterResource(icon), contentDescription = label) }
}
