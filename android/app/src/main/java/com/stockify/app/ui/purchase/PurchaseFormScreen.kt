package com.stockify.app.ui.purchase

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.stockify.app.R
import com.stockify.app.model.FormLine
import com.stockify.app.model.Member
import com.stockify.app.model.kindLabel
import com.stockify.app.ui.appViewModel
import com.stockify.app.ui.components.AddItemField
import com.stockify.app.ui.components.ConfirmDialog
import com.stockify.app.ui.components.ErrorState
import com.stockify.app.ui.components.InfoBox
import com.stockify.app.ui.components.ItemHeading
import com.stockify.app.ui.components.LoadingState
import com.stockify.app.ui.components.LocalShowMessage
import com.stockify.app.ui.components.MoneyField
import com.stockify.app.ui.components.PersonPicker
import com.stockify.app.ui.components.PrimaryButton
import com.stockify.app.ui.components.QuantityField
import com.stockify.app.ui.components.ScreenColumn
import com.stockify.app.ui.components.SecondaryButton
import com.stockify.app.ui.components.SummaryCard
import com.stockify.app.ui.components.itemIcon
import com.stockify.app.ui.components.largeText
import com.stockify.app.ui.fullDate
import com.stockify.app.ui.rupiah
import java.time.LocalDate

/** C2. */
@Composable
fun PurchaseFormScreen(entryIds: List<String>, onBack: () -> Unit, onSaved: () -> Unit) {
    val viewModel = appViewModel {
        PurchaseFormViewModel(
            it.accountRepository,
            it.householdRepository,
            it.itemRepository,
            it.shoppingListRepository,
            it.purchaseRepository,
            entryIds,
        )
    }
    val showMessage = LocalShowMessage.current
    LaunchedEffect(viewModel.done) {
        viewModel.done?.let {
            showMessage(it)
            onSaved()
        }
    }
    val members = viewModel.members
    ScreenColumn(
        title = "Catat Pembelian",
        onBack = onBack,
        bottom = {
            if (members != null) {
                // Error di dekat tombolnya, karena form ini panjang.
                val error = viewModel.error
                    ?: "Periksa lagi isian yang ditandai merah.".takeIf { viewModel.fieldErrors.isNotEmpty() }
                error?.let { InfoBox(it, isError = true) }
                // Pesan yang muncul mendorong tombol keluar layar, jadi digulir lagi ke tombolnya.
                val buttons = remember { BringIntoViewRequester() }
                LaunchedEffect(error) { if (error != null) buttons.bringIntoView() }
                Row(Modifier.bringIntoViewRequester(buttons), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SecondaryButton("Batal", onBack, Modifier.weight(1f), enabled = !viewModel.busy)
                    PrimaryButton(
                        if (viewModel.error == null) "Simpan" else "Coba lagi",
                        { viewModel.save() },
                        Modifier.weight(1f),
                        enabled = !viewModel.busy,
                    )
                }
            }
        },
    ) {
        val loadError = viewModel.loadError
        when {
            members != null -> Form(viewModel, members)
            loadError != null -> ErrorState(loadError, onRetry = viewModel::load)
            else -> LoadingState()
        }
    }
    if (viewModel.confirmClaims) {
        val claims = viewModel.claimedByOthers.map { "${it.claimedBy?.name} sudah mengklaim ${it.name}." }
        ConfirmDialog(
            title = "Sudah diklaim",
            text = (claims + "Tetap catat?").joinToString("\n"),
            confirmText = "Tetap catat",
            onConfirm = {
                viewModel.confirmClaims = false
                viewModel.save(claimsConfirmed = true)
            },
            onDismiss = { viewModel.confirmClaims = false },
        )
    }
}

@Composable
private fun Form(viewModel: PurchaseFormViewModel, members: List<Member>) {
    val errors = viewModel.fieldErrors
    Title("Barang")
    if (viewModel.lines.isNotEmpty()) {
        Surface(shape = MaterialTheme.shapes.large) {
            Column {
                viewModel.lines.forEachIndexed { i, line ->
                    if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.background)
                    val prefix = "lines.$i."
                    LineRow(
                        line,
                        viewModel::change,
                        { viewModel.remove(line) },
                        errors.filterKeys { it.startsWith(prefix) }.mapKeys { it.key.removePrefix(prefix) },
                    )
                }
            }
        }
    }
    AddItemField(
        "Tambah barang",
        viewModel.name,
        viewModel::typeName,
        viewModel.suggestions,
        viewModel::add,
        viewModel::addItem,
        error = viewModel.nameError ?: errors["lines"],
    )
    SummaryCard {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Total belanja", style = MaterialTheme.typography.bodyMedium)
            Text(rupiah(viewModel.total), style = MaterialTheme.typography.displaySmall)
        }
    }
    if (!viewModel.solo) {
        Title("Siapa yang bayar?")
        PersonPicker(members, setOf(viewModel.payerId), viewModel.myId, multiple = false) { viewModel.payerId = it }
        if (viewModel.hasShared) {
            Title("Peserta patungan")
            PersonPicker(
                members,
                viewModel.participantIds,
                viewModel.myId,
                multiple = true,
                viewModel::toggleParticipant,
            )
            if (viewModel.participantIds.isEmpty()) ErrorText("Pilih minimal satu peserta patungan.")
            else Hint(
                "Barang bersama ${rupiah(viewModel.sharedTotal)} dibagi rata ke ${viewModel.participantIds.size} orang.",
            )
        }
    }
    Title("Tanggal")
    DateField(viewModel.date, { viewModel.date = it })
    errors["purchasedAt"]?.let { ErrorText(it) }
    if (!viewModel.solo && viewModel.lines.isNotEmpty()) {
        Title("Bagian tiap orang")
        SharesPreview(viewModel, members)
        Hint("Barang pribadi dibebankan penuh ke pemiliknya. Sisa pembulatan ditanggung pembayar.")
    }
}

@Composable
private fun Title(text: String) = Text(text, style = MaterialTheme.typography.titleMedium)

@Composable
private fun Hint(text: String) =
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)

@Composable
private fun ErrorText(text: String) =
    Text(text, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)

@Composable
private fun LineRow(line: FormLine, onChange: (FormLine) -> Unit, onRemove: () -> Unit, errors: Map<String, String>) {
    val item = line.item
    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ItemHeading(
                if (item == null) R.drawable.ic_shopping_cart else itemIcon(item.iconKey).icon,
                line.name,
                if (line.isPersonal) "Pribadi · Kamu" else kindLabel(false),
                Modifier.weight(1f),
                neutral = item == null,
            )
            IconButton(onRemove) {
                Icon(
                    painterResource(R.drawable.ic_x),
                    contentDescription = "Hapus ${line.name} dari pembelian",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        val fields: @Composable (Modifier, Modifier) -> Unit = { quantity, price ->
            if (item != null && line.isTracked) {
                QuantityField(
                    "Jumlah (${item.unit})",
                    line.quantity,
                    { onChange(line.copy(quantity = it)) },
                    errors["quantity"],
                    quantity,
                )
            }
            MoneyField(
                "Harga total",
                line.price,
                { onChange(line.copy(price = it.take(9))) },
                price,
                error = errors["price"],
            )
        }
        // Huruf besar: satu field per baris, supaya nominalnya tidak terpotong.
        if (largeText) fields(Modifier, Modifier)
        else Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { fields(Modifier.weight(2f), Modifier.weight(3f)) }
        errors.entries.find { it.key != "price" && it.key != "quantity" }?.let { ErrorText(it.value) }
    }
}

@Composable
private fun SharesPreview(viewModel: PurchaseFormViewModel, members: List<Member>) {
    val shares = viewModel.shares
    val mine = viewModel.total - viewModel.sharedTotal
    Surface(shape = MaterialTheme.shapes.large) {
        Column {
            members.filter { it.userId in shares }.forEachIndexed { i, member ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.background)
                val isMe = member.userId == viewModel.myId
                val amount = shares.getValue(member.userId)
                ShareRow(
                    if (isMe) "Kamu" else member.name,
                    amount,
                    "${rupiah(amount - mine)} + barang pribadi ${rupiah(mine)}".takeIf { isMe && mine in 1..<amount },
                )
            }
        }
    }
}

/** Nama dan bagiannya. */
@Composable
fun ShareRow(name: String, amount: Long, description: String? = null) {
    Row(
        Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            if (description != null) Hint(description)
        }
        Text(rupiah(amount), style = MaterialTheme.typography.bodyLarge)
    }
}

private const val DAY_MILLIS = 86_400_000L

/** [date] null = hari ini. Yang bisa dipilih: setahun ke belakang sampai hari ini. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(date: LocalDate?, onPick: (LocalDate?) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val today = LocalDate.now()
    Surface(
        onClick = { open = true },
        modifier = Modifier.fillMaxWidth(),
        shape = CircleShape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            Modifier.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (date == null) "Hari ini, ${fullDate(today)}" else fullDate(date),
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
            )
            Icon(painterResource(R.drawable.ic_calendar), contentDescription = "Ganti tanggal")
        }
    }
    if (!open) return

    // DatePicker menghitung hari dalam UTC.
    val first = today.minusYears(1).plusDays(1)
    val state = rememberDatePickerState(
        initialSelectedDateMillis = (date ?: today).toEpochDay() * DAY_MILLIS,
        yearRange = first.year..today.year,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) =
                utcTimeMillis / DAY_MILLIS in first.toEpochDay()..today.toEpochDay()
        },
    )
    DatePickerDialog(
        onDismissRequest = { open = false },
        confirmButton = {
            TextButton({
                open = false
                onPick(state.selectedDateMillis?.let { LocalDate.ofEpochDay(it / DAY_MILLIS) }?.takeIf { it != today })
            }) { Text("Pilih") }
        },
        dismissButton = { TextButton({ open = false }) { Text("Batal") } },
    ) { DatePicker(state, title = null, headline = null, showModeToggle = false) }
}
