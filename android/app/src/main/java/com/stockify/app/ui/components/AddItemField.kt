package com.stockify.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.stockify.app.R
import com.stockify.app.model.Item
import com.stockify.app.model.kindLabel

/** Barang yang namanya cocok dengan [query] dan belum dipakai ([used] = ID barang), maksimal 5. */
internal fun matchingItems(items: List<Item>, used: Set<String>, query: String): List<Item> {
    if (query.isBlank()) return emptyList()
    return items.filter { it.id !in used && it.name.contains(query.trim(), ignoreCase = true) }.take(5)
}

/** Field nama dengan tombol + dan saran barang dari stok. [modifier] untuk field-nya. */
@Composable
fun AddItemField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    suggestions: List<Item>,
    onAdd: () -> Unit,
    onPick: (Item) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    enabled: Boolean = true,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
        StockifyTextField(
            label,
            value,
            onValueChange,
            modifier.weight(1f),
            placeholder = "Mis. lampu kamar mandi",
            error = error,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { if (enabled) onAdd() }),
        )
        FilledIconButton(onAdd, Modifier.size(56.dp), enabled = enabled) {
            Icon(painterResource(R.drawable.ic_plus), contentDescription = "Tambahkan ke daftar")
        }
    }
    if (suggestions.isNotEmpty()) Suggestions(suggestions, enabled, onPick)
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
