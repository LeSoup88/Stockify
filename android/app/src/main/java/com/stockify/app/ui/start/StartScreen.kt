package com.stockify.app.ui.start

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stockify.app.R
import com.stockify.app.StockifyApp
import com.stockify.app.ui.balance.OutstandingCards
import com.stockify.app.ui.components.Illustration
import com.stockify.app.ui.components.InfoBox
import com.stockify.app.ui.components.ScreenColumn

/** A3. */
@Composable
fun StartScreen(
    onCreate: () -> Unit,
    onJoin: () -> Unit,
    onProfile: () -> Unit,
    onOpenOld: (householdId: String) -> Unit,
) {
    val container = (LocalContext.current.applicationContext as StockifyApp).container
    val me by container.accountRepository.me.collectAsStateWithLifecycle()
    val removedFrom by container.accountRepository.removedFrom.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    ScreenColumn(
        bottom = {
            Text(
                "Tinggal sendiri? Buat household untuk dirimu saja.",
                Modifier.fillMaxWidth(),
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
        },
    ) {
        TextButton(onProfile, Modifier.align(Alignment.End)) { Text("Profil") }
        Column {
            me?.let { Text("Halo, ${it.user.name}!", color = colors.onSurfaceVariant) }
            Text("Mulai dengan household", style = MaterialTheme.typography.headlineMedium)
        }
        removedFrom?.let {
            InfoBox("Kamu sudah tidak menjadi anggota $it. Kamu dikeluarkan oleh owner, atau household-nya dihapus.")
        }
        OutstandingCards(me?.outstandingHouseholds.orEmpty(), onOpenOld)
        Illustration(R.drawable.ic_house, R.drawable.ic_house_plus)
        Text(
            "Household adalah tempat barang, daftar belanja, dan patungan disimpan. " +
                "Buat baru, atau gabung dengan kode dari teman serumah.",
        )
        Choice(
            icon = R.drawable.ic_house_plus,
            title = "Buat Household",
            description = "Kamu jadi owner dan bisa mengundang teman",
            color = colors.primary,
            contentColor = colors.onPrimary,
            descriptionColor = colors.onPrimary,
            onClick = onCreate,
        )
        Choice(
            icon = R.drawable.ic_key_round,
            title = "Gabung dengan Kode",
            description = "Masukkan kode 6 karakter dari teman serumah",
            color = colors.surface,
            contentColor = colors.onSurface,
            descriptionColor = colors.onSurfaceVariant,
            onClick = onJoin,
        )
    }
}

@Composable
private fun Choice(
    @DrawableRes icon: Int,
    title: String,
    description: String,
    color: Color,
    contentColor: Color,
    descriptionColor: Color,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = color,
        contentColor = contentColor,
    ) {
        Row(
            Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(48.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(description, color = descriptionColor, style = MaterialTheme.typography.bodySmall)
            }
            Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
        }
    }
}
