package com.stockify.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.stockify.app.R
import com.stockify.app.ui.theme.StockifyColors
import kotlinx.coroutines.delay

/** Kerangka kartu. Setelah 5 detik diganti gambar dan "Menyiapkan server…" karena server gratis bisa tidur. */
@Composable
fun LoadingState(modifier: Modifier = Modifier) {
    var slow by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(5_000)
        slow = true
    }
    Column(
        modifier.fillMaxWidth().semantics { contentDescription = "Memuat" },
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (!slow) {
            repeat(3) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(80.dp)
                        .background(StockifyColors.Skeleton, MaterialTheme.shapes.large),
                )
            }
        } else {
            DecorativeImage(R.drawable.state_waiting, maxHeight = 160.dp, Modifier.padding(top = 24.dp))
            Text(
                "Menyiapkan server…",
                Modifier
                    .semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** [illustrated] jika [image] berupa ilustrasi berwarna, bukan ikon Lucide. */
@Composable
fun EmptyState(
    @DrawableRes image: Int,
    message: String,
    modifier: Modifier = Modifier,
    illustrated: Boolean = false,
    actionText: String? = null,
    onAction: () -> Unit = {},
) {
    Column(
        modifier.fillMaxWidth().padding(vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (illustrated) {
            DecorativeImage(image, maxHeight = 160.dp)
        } else {
            Box(
                Modifier
                    .size(96.dp)
                    .background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.large),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(image),
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Text(
            message,
            color = MaterialTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        if (actionText != null) PrimaryButton(actionText, onAction)
    }
}

@Composable
fun ErrorState(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) =
    EmptyState(R.drawable.state_error, message, modifier, illustrated = true, "Coba lagi", onRetry)
