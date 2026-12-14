package com.stockify.app.ui.navigation

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.stockify.app.R
import com.stockify.app.ui.theme.StockifyColors

enum class Tab(val route: String, val label: String, @DrawableRes val icon: Int) {
    STOCK("stock", "Stok", R.drawable.ic_box),
    SHOPPING("shopping", "Belanja", R.drawable.ic_shopping_cart),
    BALANCE("balance", "Saldo", R.drawable.ic_wallet),
    HOUSEHOLD("household", "Household", R.drawable.ic_house),
}

/** Bar gelap melayang dengan tombol + di tengah (DESIGN bagian 5). [solo] menyembunyikan Saldo. */
@Composable
fun BottomBar(current: String, solo: Boolean, onSelect: (Tab) -> Unit, onAdd: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 16.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Surface(
            Modifier.fillMaxWidth().padding(top = 20.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.inverseSurface,
        ) {
            Row(Modifier.heightIn(min = 72.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                // Dua sisi sama lebar, supaya tombol + tetap di tengah juga saat solo.
                Row(Modifier.weight(1f)) {
                    TabItem(Tab.STOCK, current, onSelect)
                    TabItem(Tab.SHOPPING, current, onSelect)
                }
                // Tempat di bawah tombol +.
                Box(Modifier.size(64.dp))
                Row(Modifier.weight(1f)) {
                    if (!solo) TabItem(Tab.BALANCE, current, onSelect)
                    TabItem(Tab.HOUSEHOLD, current, onSelect)
                }
            }
        }
        FilledIconButton(
            onClick = onAdd,
            modifier = Modifier
                .size(64.dp)
                .border(4.dp, MaterialTheme.colorScheme.background, CircleShape)
                .background(MaterialTheme.colorScheme.primary, CircleShape),
        ) { Icon(painterResource(R.drawable.ic_plus), contentDescription = "Tambah") }
    }
}

@Composable
private fun RowScope.TabItem(tab: Tab, current: String, onSelect: (Tab) -> Unit) {
    val selected = tab.route == current
    val color = if (selected) StockifyColors.NavActive else StockifyColors.NavInactive
    Column(
        Modifier
            .weight(1f)
            .selectable(selected, role = Role.Tab) { onSelect(tab) }
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(painterResource(tab.icon), contentDescription = null, tint = color)
        // Lebar bar tetap, jadi label tidak ikut membesar (kalau ikut, terpotong).
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, minOf(density.fontScale, 1f))) {
            Text(tab.label, color = color, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}
