package com.stockify.app.ui.start

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.stockify.app.R
import com.stockify.app.ui.INVITE_LENGTH
import com.stockify.app.ui.appViewModel
import com.stockify.app.ui.components.Illustration
import com.stockify.app.ui.components.InfoBox
import com.stockify.app.ui.components.PrimaryButton
import com.stockify.app.ui.components.ScreenColumn
import com.stockify.app.ui.components.StockifyCard

/** A5. */
@Composable
fun JoinHouseholdScreen(onBack: () -> Unit, onDone: () -> Unit) {
    val viewModel = appViewModel { JoinHouseholdViewModel(it.householdRepository) }
    LaunchedEffect(viewModel.done) { if (viewModel.done) onDone() }
    ScreenColumn(
        title = "Gabung Household",
        onBack = onBack,
        bottom = { PrimaryButton("Gabung", viewModel::join, enabled = !viewModel.busy) },
    ) {
        Illustration(R.drawable.ic_key_round, R.drawable.ic_house)
        viewModel.error?.let { InfoBox(it, isError = true) }
        StockifyCard {
            Text("Kode undangan", style = MaterialTheme.typography.bodyLarge)
            CodeField(viewModel.code, viewModel::type, viewModel::join, Modifier.padding(vertical = 12.dp))
            val error = viewModel.fieldErrors["inviteCode"]
            Text(
                error ?: "Minta kode dari anggota household. Kode bisa dibagikan lewat WhatsApp.",
                color = if (error != null) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

/** Satu field teks yang digambar sebagai enam kotak, jadi tempel dan hapus tetap biasa. */
@Composable
private fun CodeField(
    code: String,
    onChange: (String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    BasicTextField(
        value = code,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth().semantics { contentDescription = "Kode undangan" },
        singleLine = true,
        // Keyboard password: tanpa saran kata yang mengganti huruf kode.
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        decorationBox = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(INVITE_LENGTH) { index ->
                    val filled = index < code.length
                    Box(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .background(
                                if (filled) colors.secondaryContainer else colors.surface,
                                MaterialTheme.shapes.medium,
                            )
                            .border(
                                1.dp,
                                if (filled) colors.primary else colors.outline,
                                MaterialTheme.shapes.medium,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(code.getOrNull(index)?.toString().orEmpty(), style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
        },
    )
}
