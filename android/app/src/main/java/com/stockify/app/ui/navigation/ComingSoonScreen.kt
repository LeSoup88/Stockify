package com.stockify.app.ui.navigation

import androidx.annotation.DrawableRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.stockify.app.ui.components.EmptyState
import com.stockify.app.ui.components.ScreenColumn

/** Tab yang fiturnya dibuat di tahap berikutnya. */
@Composable
fun ComingSoonScreen(title: String, household: String, @DrawableRes icon: Int) {
    ScreenColumn {
        Text(household, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(title, style = MaterialTheme.typography.headlineMedium)
        EmptyState(icon, "Fitur ini belum tersedia. Menyusul di versi berikutnya.")
    }
}
