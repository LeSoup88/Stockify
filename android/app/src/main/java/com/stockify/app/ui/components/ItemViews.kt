package com.stockify.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.stockify.app.R
import com.stockify.app.model.ItemStatus
import com.stockify.app.ui.theme.StockifyColors

/** [label] dibacakan pembaca layar di pemilih ikon. */
class ItemIconInfo(@DrawableRes val icon: Int, val label: String)

private val PACKAGE = ItemIconInfo(R.drawable.ic_package, "Kotak")

private val ITEM_ICONS = mapOf(
    "droplets" to ItemIconInfo(R.drawable.ic_droplets, "Air"),
    "flame" to ItemIconInfo(R.drawable.ic_flame, "Api"),
    "zap" to ItemIconInfo(R.drawable.ic_zap, "Listrik"),
    "lightbulb" to ItemIconInfo(R.drawable.ic_lightbulb, "Lampu"),
    "soap-dispenser-droplet" to ItemIconInfo(R.drawable.ic_soap_dispenser_droplet, "Sabun"),
    "shower-head" to ItemIconInfo(R.drawable.ic_shower_head, "Pancuran"),
    "smile" to ItemIconInfo(R.drawable.ic_smile, "Senyum"),
    "scroll" to ItemIconInfo(R.drawable.ic_scroll, "Gulungan"),
    "toilet" to ItemIconInfo(R.drawable.ic_toilet, "Toilet"),
    "egg" to ItemIconInfo(R.drawable.ic_egg, "Telur"),
    "wheat" to ItemIconInfo(R.drawable.ic_wheat, "Padi"),
    "milk" to ItemIconInfo(R.drawable.ic_milk, "Susu"),
    "coffee" to ItemIconInfo(R.drawable.ic_coffee, "Cangkir"),
    "cooking-pot" to ItemIconInfo(R.drawable.ic_cooking_pot, "Panci"),
    "utensils" to ItemIconInfo(R.drawable.ic_utensils, "Alat makan"),
    "spray-can" to ItemIconInfo(R.drawable.ic_spray_can, "Semprotan"),
    "washing-machine" to ItemIconInfo(R.drawable.ic_washing_machine, "Mesin cuci"),
    "brush-cleaning" to ItemIconInfo(R.drawable.ic_brush_cleaning, "Sikat"),
    "trash-2" to ItemIconInfo(R.drawable.ic_trash_2, "Tempat sampah"),
    "package" to PACKAGE,
    "pill" to ItemIconInfo(R.drawable.ic_pill, "Obat"),
)

/** `iconKey` dari server = nama ikon Lucide. Ikon baru dari server tampil sebagai kotak. */
fun itemIcon(key: String) = ITEM_ICONS[key] ?: PACKAGE

/** Ikon biru di atas alas biru muda, atau netral untuk entri bebas. */
@Composable
fun IconTile(@DrawableRes icon: Int, size: Dp = 48.dp, neutral: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.size(size).background(
            if (neutral) colors.surfaceVariant else colors.secondaryContainer,
            MaterialTheme.shapes.medium,
        ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(size / 2),
            tint = if (neutral) colors.onSurfaceVariant else colors.primary,
        )
    }
}

val ItemStatus.colors
    get() = when (this) {
        ItemStatus.AMAN -> StockifyColors.Safe
        ItemStatus.HAMPIR_HABIS -> StockifyColors.Low
        ItemStatus.HABIS -> StockifyColors.Empty
    }

@Composable
fun StatusDot(status: ItemStatus, size: Dp = 8.dp) =
    Box(Modifier.size(size).background(status.colors.dot, CircleShape))

@Composable
fun StatusBadge(status: ItemStatus, modifier: Modifier = Modifier) {
    Surface(modifier, shape = CircleShape, color = status.colors.container, contentColor = status.colors.text) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusDot(status)
            Text(status.label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

/** Huruf diperbesar pengguna: isi yang biasanya di samping dipindah ke bawah. */
val largeText
    @Composable get() = LocalDensity.current.fontScale > 1.3f

/** Judul tab dan label household. Label turun ke bawah jika tidak muat. */
@Composable
fun TabTitle(title: String, household: String) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        if (household.isNotEmpty()) {
            Surface(shape = CircleShape) {
                Text(
                    household,
                    Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Alas ikon, nama, dan keterangan. [below] untuk isi tambahan di bawah keterangan. */
@Composable
fun ItemHeading(
    @DrawableRes icon: Int,
    name: String,
    description: String,
    modifier: Modifier = Modifier,
    descriptionColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    neutral: Boolean = false,
    below: @Composable () -> Unit = {},
) {
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon, neutral = neutral)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                description,
                color = descriptionColor,
                style = MaterialTheme.typography.bodySmall,
                maxLines = if (largeText) 3 else 1,
                overflow = TextOverflow.Ellipsis,
            )
            below()
        }
    }
}
