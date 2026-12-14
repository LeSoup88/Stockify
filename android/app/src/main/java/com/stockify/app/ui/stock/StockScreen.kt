package com.stockify.app.ui.stock

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stockify.app.R
import com.stockify.app.model.Item
import com.stockify.app.model.StockSummary
import com.stockify.app.model.User
import com.stockify.app.model.kindLabel
import com.stockify.app.model.summary
import com.stockify.app.ui.TabScreen
import com.stockify.app.ui.appViewModel
import com.stockify.app.ui.components.Avatar
import com.stockify.app.ui.components.EmptyState
import com.stockify.app.ui.components.ItemHeading
import com.stockify.app.ui.components.Segmented
import com.stockify.app.ui.components.StatusBadge
import com.stockify.app.ui.components.SummaryCard
import com.stockify.app.ui.components.TabTitle
import com.stockify.app.ui.components.itemIcon
import com.stockify.app.ui.components.largeText
import java.util.Calendar

/** B1. */
@Composable
fun StockScreen(onRemoved: () -> Unit, onProfile: () -> Unit, onAdd: () -> Unit, onEdit: (itemId: String) -> Unit) {
    val viewModel = appViewModel {
        StockViewModel(it.accountRepository, it.itemRepository, it.shoppingListRepository)
    }
    val items = viewModel.items
    TabScreen(
        viewModel,
        loaded = items != null,
        onRemoved = onRemoved,
        header = {
            viewModel.me?.let { Greeting(it.user, onProfile) }
            TabTitle("Stok Rumah", viewModel.me?.activeHousehold?.name.orEmpty())
        },
    ) {
        Summary(items.orEmpty().summary())
        Segmented(StockFilter.entries.map { it to it.label }, viewModel.filter, { viewModel.filter = it })
        val visible = viewModel.visibleItems
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Daftar Barang", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text(
                "${visible.size} barang",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (visible.isEmpty()) {
            EmptyState(
                R.drawable.ic_box,
                when (viewModel.filter) {
                    StockFilter.ALL -> "Belum ada barang. Tambahkan yang biasa dipakai di rumah."
                    StockFilter.SHARED -> "Belum ada barang bersama."
                    StockFilter.PERSONAL -> "Belum ada barang pribadi. Barang pribadi hanya terlihat olehmu."
                },
                actionText = "Tambah barang",
                onAction = onAdd,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            for (item in visible) ItemRow(item, onClick = { viewModel.open(item) })
        }
    }
    viewModel.selected?.let { item ->
        StockSheet(item, viewModel, onEdit = {
            viewModel.close()
            onEdit(item.id)
        })
    }
}

private fun greeting() = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 4..10 -> "Selamat pagi,"
    in 11..14 -> "Selamat siang,"
    in 15..17 -> "Selamat sore,"
    else -> "Selamat malam,"
}

@Composable
private fun Greeting(user: User, onProfile: () -> Unit) {
    Row(
        Modifier.clip(CircleShape).clickable(onClickLabel = "Buka profil", onClick = onProfile).padding(end = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(user.avatarKey)
        Column {
            Text(
                greeting(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(user.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun Summary(summary: StockSummary) {
    SummaryCard {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(shape = CircleShape) {
                    Text(
                        "Status stok hari ini",
                        Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Count(R.drawable.ic_shopping_cart, "${summary.toBuy} perlu dibeli")
                    Count(R.drawable.ic_box, "${summary.total} barang")
                }
            }
            SafeRing(summary.safePercent)
        }
    }
}

@Composable
private fun Count(icon: Int, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(20.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun SafeRing(percent: Int) {
    // Ikut membesar bersama hurufnya, supaya angkanya tetap muat.
    val size = with(LocalDensity.current) { 72.sp.toDp() }
    Box(
        Modifier.size(size).clearAndSetSemantics { contentDescription = "$percent persen barang aman" },
        contentAlignment = Alignment.Center,
    ) {
        Surface(Modifier.size(size), shape = CircleShape) {}
        CircularProgressIndicator(
            progress = { percent / 100f },
            modifier = Modifier.size(size),
            strokeWidth = 7.dp,
            trackColor = MaterialTheme.colorScheme.surface,
            gapSize = 0.dp,
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$percent%", style = MaterialTheme.typography.bodyLarge)
            Text(
                "aman",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

/** "5 butir · Dapur · Bersama"; jumlah hanya jika dilacak. */
fun itemDescription(item: Item) = listOfNotNull(
    item.quantity?.let { "$it ${item.unit}" },
    item.categoryName,
    kindLabel(item.isPersonal),
).joinToString(" · ")

@Composable
private fun ItemRow(item: Item, onClick: () -> Unit) {
    val large = largeText
    Surface(onClick, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
        Row(
            Modifier.heightIn(min = 72.dp).padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ItemHeading(itemIcon(item.iconKey).icon, item.name, itemDescription(item), Modifier.weight(1f)) {
                if (large) StatusBadge(item.status, Modifier.padding(top = 4.dp))
            }
            if (!large) StatusBadge(item.status)
        }
    }
}
