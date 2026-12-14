package com.stockify.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.stockify.app.R
import com.stockify.app.ui.theme.StockifyTheme

/** Semua komponen dasar dalam satu halaman. Buka panel Preview di Android Studio. */
@Preview(heightDp = 1500)
@Preview(heightDp = 2200, fontScale = 2f, widthDp = 360)
@Composable
private fun ComponentsPreview() {
    StockifyTheme {
        Column(
            Modifier
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SummaryCard {
                Text("Sisa utangmu ke Budi", style = MaterialTheme.typography.bodyMedium)
                Text("Rp15.000", style = MaterialTheme.typography.displaySmall)
            }
            StockifyCard {
                Text("Galon", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Air & Gas · Bersama",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
                SmallButton("Aku yang beli", onClick = {})
            }
            StockifyTextField("Email", "", {}, placeholder = "nama@email.com")
            StockifyTextField("Nama barang", "Galon", {}, error = "Nama ini sudah dipakai.")
            StockifyTextField("Alasan", "Belum masuk di mutasi.\nCoba cek lagi.", {}, singleLine = false)
            MoneyField("Nominal", "15000", {}, hint = "Boleh dicicil, tidak harus sekaligus.")
            PrimaryButton("Simpan", onClick = {})
            PrimaryButton("Menyimpan", onClick = {}, enabled = false)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DangerButton("Hapus", onClick = {}, modifier = Modifier.weight(1f))
                SecondaryButton("Batal", onClick = {}, modifier = Modifier.weight(1f))
            }
            LoadingState()
            EmptyState(R.drawable.ic_box, "Belum ada barang.", actionText = "Tambah barang")
            ErrorState("Tidak bisa terhubung ke server.", onRetry = {})
        }
    }
}
