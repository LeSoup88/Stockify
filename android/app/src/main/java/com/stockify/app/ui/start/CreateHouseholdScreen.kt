package com.stockify.app.ui.start

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.stockify.app.ui.appViewModel
import com.stockify.app.ui.components.InfoBox
import com.stockify.app.ui.components.PrimaryButton
import com.stockify.app.ui.components.ScreenColumn
import com.stockify.app.ui.components.StockifyCard
import com.stockify.app.ui.components.StockifyTextField
import com.stockify.app.ui.components.SummaryCard

private val STEPS = listOf(
    "Kamu otomatis menjadi owner.",
    "Kode undangan 6 karakter dibuat untuk dibagikan ke teman serumah.",
    "Daftar barang langsung terisi template umum: Galon, Gas LPG, Token Listrik, Sabun, Sampo, " +
        "Pasta Gigi, Tisu. Hapus yang tidak perlu.",
)

/** A4. */
@Composable
fun CreateHouseholdScreen(onBack: () -> Unit, onDone: () -> Unit) {
    val viewModel = appViewModel { CreateHouseholdViewModel(it.householdRepository) }
    LaunchedEffect(viewModel.done) { if (viewModel.done) onDone() }
    ScreenColumn(
        title = "Buat Household",
        onBack = onBack,
        bottom = { PrimaryButton("Buat Household", viewModel::create, enabled = !viewModel.busy) },
    ) {
        viewModel.error?.let { InfoBox(it, isError = true) }
        StockifyCard {
            StockifyTextField(
                "Nama household",
                viewModel.name,
                { viewModel.name = it },
                placeholder = "Kos Melati",
                hint = "Bisa diganti kapan saja oleh owner.",
                error = viewModel.fieldErrors["name"],
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { viewModel.create() }),
            )
        }
        SummaryCard {
            Text("Setelah dibuat", style = MaterialTheme.typography.titleMedium)
            STEPS.forEachIndexed { index, step ->
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier
                            .sizeIn(minWidth = 32.dp, minHeight = 32.dp)
                            .background(MaterialTheme.colorScheme.surface, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "${index + 1}",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                    Text(step, Modifier.weight(1f))
                }
            }
        }
    }
}
