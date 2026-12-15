package com.stockify.app.ui.balance

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import com.stockify.app.R
import com.stockify.app.model.OutstandingHousehold
import com.stockify.app.ui.components.MenuRow

/** N2, di layar Mulai dan tab Saldo. Satu kartu per household lama yang saldonya belum selesai. */
@Composable
fun OutstandingCards(households: List<OutstandingHousehold>, onOpen: (householdId: String) -> Unit) {
    for (household in households) {
        Surface(shape = MaterialTheme.shapes.large) {
            MenuRow(
                R.drawable.ic_wallet,
                "Saldo belum selesai di ${household.name}",
                "Kamu sudah bukan anggota, tetapi masih bisa melunasinya",
            ) { onOpen(household.id) }
        }
    }
}
