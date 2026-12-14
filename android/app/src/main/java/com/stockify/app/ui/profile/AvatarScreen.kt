package com.stockify.app.ui.profile

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.stockify.app.R
import com.stockify.app.ui.appViewModel
import com.stockify.app.ui.components.Avatar
import com.stockify.app.ui.components.ErrorState
import com.stockify.app.ui.components.InfoBox
import com.stockify.app.ui.components.LoadingState
import com.stockify.app.ui.components.PrimaryButton
import com.stockify.app.ui.components.ScreenColumn

/** Nama yang dibacakan pembaca layar. */
private val AVATAR_NAMES = mapOf(
    "cat" to "Kucing", "dog" to "Anjing", "bird" to "Burung", "rabbit" to "Kelinci",
    "squirrel" to "Tupai", "turtle" to "Kura-kura", "fish" to "Ikan", "panda" to "Panda",
)

/** E5. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AvatarScreen(onBack: () -> Unit) {
    val viewModel = appViewModel { AvatarViewModel(it.accountRepository) }
    LaunchedEffect(viewModel.done) { if (viewModel.done) onBack() }
    val avatars = viewModel.avatars
    ScreenColumn(
        title = "Pilih Avatar",
        onBack = onBack,
        bottom = {
            PrimaryButton("Simpan", viewModel::save, enabled = !viewModel.busy && avatars != null)
        },
    ) {
        val loadError = viewModel.loadError
        if (avatars == null) {
            if (loadError == null) LoadingState() else ErrorState(loadError, onRetry = viewModel::load)
            return@ScreenColumn
        }
        viewModel.error?.let { InfoBox(it, isError = true) }
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            for (key in avatars) {
                val selected = key == viewModel.selected
                Box(
                    Modifier
                        .clip(CircleShape)
                        .selectable(selected, role = Role.RadioButton) { viewModel.selected = key }
                        .semantics { contentDescription = AVATAR_NAMES[key] ?: key }
                        .border(
                            3.dp,
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.background,
                            CircleShape,
                        )
                        .padding(6.dp),
                ) {
                    Avatar(key, size = 80.dp)
                    // Tidak hanya warna: pilihan juga ditandai centang.
                    if (selected) {
                        Icon(
                            painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            modifier = Modifier.align(Alignment.BottomEnd).size(24.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}
