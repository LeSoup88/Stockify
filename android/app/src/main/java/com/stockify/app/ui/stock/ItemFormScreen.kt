package com.stockify.app.ui.stock

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.stockify.app.R
import com.stockify.app.model.Catalog
import com.stockify.app.model.Suggestion
import com.stockify.app.model.kindLabel
import com.stockify.app.ui.appViewModel
import com.stockify.app.ui.components.ChoiceGrid
import com.stockify.app.ui.components.ConfirmDialog
import com.stockify.app.ui.components.DangerButton
import com.stockify.app.ui.components.ErrorState
import com.stockify.app.ui.components.IconTile
import com.stockify.app.ui.components.InfoBox
import com.stockify.app.ui.components.LoadingState
import com.stockify.app.ui.components.LocalShowMessage
import com.stockify.app.ui.components.PrimaryButton
import com.stockify.app.ui.components.QuantityField
import com.stockify.app.ui.components.ScreenColumn
import com.stockify.app.ui.components.Segmented
import com.stockify.app.ui.components.StockifyCard
import com.stockify.app.ui.components.StockifyTextField
import com.stockify.app.ui.components.itemIcon

/** B3. */
@Composable
fun ItemFormScreen(itemId: String?, onBack: () -> Unit) {
    val viewModel = appViewModel { ItemFormViewModel(it.accountRepository, it.itemRepository, it.openFoodFactsRepository, itemId) }
    val showMessage = LocalShowMessage.current
    LaunchedEffect(viewModel.done) {
        viewModel.done?.let {
            showMessage(it)
            onBack()
        }
    }
    LaunchedEffect(viewModel.notice) {
        viewModel.notice?.let {
            showMessage(it)
            viewModel.noticeShown()
        }
    }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val catalog = viewModel.catalog
    ScreenColumn(
        title = if (itemId == null) "Tambah Barang" else "Edit Barang",
        onBack = onBack,
        bottom = {
            if (catalog != null) {
                // Error di dekat tombolnya, karena form ini panjang.
                viewModel.error?.let { InfoBox(it, isError = true) }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (itemId != null) {
                        DangerButton("Hapus", { confirmDelete = true }, Modifier.weight(1f), enabled = !viewModel.busy)
                    }
                    PrimaryButton("Simpan", viewModel::save, Modifier.weight(1f), enabled = !viewModel.busy)
                }
            }
        },
    ) {
        val loadError = viewModel.loadError
        when {
            catalog != null -> Form(viewModel, catalog)
            loadError != null -> ErrorState(loadError, onRetry = viewModel::load)
            else -> LoadingState()
        }
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = "Hapus ${viewModel.item?.name}?",
            text = "Barang dan entri belanjanya hilang. Riwayat pembelian tetap ada.",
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
private fun ColumnScope.Form(viewModel: ItemFormViewModel, catalog: Catalog) {
    IconPicker(catalog.icons, viewModel.iconKey, onSelect = { viewModel.iconKey = it })
    StockifyTextField(
        "Nama barang",
        viewModel.name,
        viewModel::typeName,
        placeholder = "Mis. Beras",
        hint = if (viewModel.searching) "Mencari nama produk…" else "Data produk: Open Food Facts",
        trailingIcon = { ScanButton(viewModel) },
        error = viewModel.fieldErrors["name"],
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Words,
            imeAction = ImeAction.Done,
        ),
    )
    if (viewModel.suggestions.isNotEmpty()) Suggestions(viewModel.suggestions, viewModel::pick)
    Section("Kategori", error = viewModel.fieldErrors["categoryId"].takeIf { viewModel.categoryId == null }) {
        ChoiceGrid(
            catalog.categories.map { it.id to it.name },
            viewModel.categoryId,
            onSelect = { viewModel.categoryId = it },
        )
    }
    Section(
        "Jenis",
        hint = if (viewModel.canChangeKind) {
            "Barang bersama dipatungkan. Barang pribadi hanya terlihat olehmu dan tidak dipatungkan."
        } else {
            "Hanya yang menambahkan barang ini yang bisa menjadikannya pribadi."
        },
    ) {
        Segmented(
            listOf(false to kindLabel(false), true to kindLabel(true)),
            viewModel.isPersonal,
            { viewModel.isPersonal = it },
            enabled = viewModel.canChangeKind,
        )
    }
    Tracking(viewModel, catalog.units)
}

/** Google Code Scanner membuka layar kamera milik Google Play services, jadi tanpa izin kamera. */
@Composable
private fun ScanButton(viewModel: ItemFormViewModel) {
    val context = LocalContext.current
    IconButton(onClick = {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E)
            .build()
        GmsBarcodeScanning.getClient(context, options).startScan()
            .addOnSuccessListener { viewModel.scanned(it.rawValue) }
            .addOnFailureListener {
                // Dibatalkan pengguna: form tidak berubah dan tidak ada pesan.
                val cancelled = (it as? MlKitException)?.errorCode == MlKitException.CODE_SCANNER_CANCELLED
                if (!cancelled) viewModel.scannerUnavailable()
            }
    }) {
        Icon(painterResource(R.drawable.ic_scan_barcode), contentDescription = "Scan barcode")
    }
}

/** Label tebal di atas pilihan, dengan keterangan atau error di bawahnya. */
@Composable
private fun Section(title: String, hint: String? = null, error: String? = null, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        content()
        (error ?: hint)?.let {
            Text(
                it,
                color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun ColumnScope.IconPicker(icons: List<String>, selected: String, onSelect: (String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier
            .align(Alignment.CenterHorizontally)
            .clip(MaterialTheme.shapes.large)
            .clickable(role = Role.Button) { open = !open }
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconTile(itemIcon(selected).icon, size = 88.dp)
        Text(
            if (open) "Tutup pilihan ikon" else "Ganti ikon",
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    if (!open) return
    StockifyCard {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (key in icons) {
                val isSelected = key == selected
                val info = itemIcon(key)
                Box(
                    Modifier
                        .clip(MaterialTheme.shapes.medium)
                        .selectable(isSelected, role = Role.RadioButton) {
                            onSelect(key)
                            open = false
                        }
                        .semantics { contentDescription = info.label }
                        .border(
                            3.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            MaterialTheme.shapes.medium,
                        )
                        .padding(4.dp),
                ) { IconTile(info.icon) }
            }
        }
    }
}

@Composable
private fun Suggestions(suggestions: List<Suggestion>, onPick: (Suggestion) -> Unit) {
    Surface(shape = MaterialTheme.shapes.large) {
        Column {
            for (suggestion in suggestions) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) { onPick(suggestion) }
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painterResource(itemIcon(suggestion.iconKey).icon),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(suggestion.name, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

@Composable
private fun Tracking(viewModel: ItemFormViewModel, units: List<String>) {
    StockifyCard {
        Row(
            Modifier.toggleable(viewModel.tracked, role = Role.Switch) { viewModel.tracked = it },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Lacak jumlah", style = MaterialTheme.typography.bodyLarge)
                Text(
                    if (viewModel.tracked) "Status dihitung otomatis dari jumlahnya."
                    else "Status Aman, Hampir Habis, atau Habis kamu ubah sendiri.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Switch(viewModel.tracked, onCheckedChange = null)
        }
    }
    if (!viewModel.tracked) return
    QuantityField("Jumlah sekarang", viewModel.quantity, { viewModel.quantity = it }, viewModel.fieldErrors["quantity"])
    Section("Satuan") {
        ChoiceGrid(units.map { it to it }, viewModel.unit, onSelect = { viewModel.unit = it })
    }
    QuantityField(
        "Batas minimum",
        viewModel.lowThreshold,
        { viewModel.lowThreshold = it },
        viewModel.fieldErrors["lowThreshold"],
        hint = "Jika sisanya segini atau kurang, barang dianggap Hampir Habis.",
    )
}
