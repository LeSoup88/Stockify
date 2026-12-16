package com.stockify.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.stockify.app.R
import com.stockify.app.ui.theme.StockifyColors

/**
 * Kerangka layar: bisa digulir, tidak tertutup keyboard atau bar sistem.
 * [title] dan [onBack] membentuk bar atas; [bottom] menempel di bawah jika isinya pendek.
 */
@Composable
fun ScreenColumn(
    modifier: Modifier = Modifier,
    title: String? = null,
    onBack: (() -> Unit)? = null,
    bottom: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize().safeDrawingPadding()) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (title != null || onBack != null) TopBar(title, onBack)
            content()
            if (bottom != null) {
                Spacer(Modifier.weight(1f))
                bottom()
            }
        }
    }
}

@Composable
private fun TopBar(title: String?, onBack: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            FilledIconButton(
                onClick = onBack,
                modifier = Modifier.size(48.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
            ) { Icon(painterResource(R.drawable.ic_chevron_left), contentDescription = "Kembali") }
        }
        Text(
            title.orEmpty(),
            Modifier.weight(1f).padding(horizontal = 8.dp).semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        // Penyeimbang tombol kembali, supaya judul tepat di tengah.
        if (onBack != null) Spacer(Modifier.size(48.dp))
    }
}

/** Pesan singkat di dalam layar, mis. error kiriman form. Dibacakan pembaca layar. */
@Composable
fun InfoBox(text: String, modifier: Modifier = Modifier, isError: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.medium,
        color = if (isError) colors.errorContainer else colors.secondaryContainer,
        contentColor = if (isError) colors.onErrorContainer else colors.onSecondaryContainer,
    ) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(
                painterResource(if (isError) R.drawable.ic_circle_alert else R.drawable.ic_info),
                contentDescription = null,
            )
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Peringatan kuning, mis. "Cek mutasi rekeningmu dulu". [action] mis. tautan "Tinjau dulu". */
@Composable
fun WarningBox(
    text: String,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int = R.drawable.ic_triangle_alert,
    action: (@Composable () -> Unit)? = null,
) {
    Surface(
        modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.medium,
        color = StockifyColors.Warning.container,
        contentColor = StockifyColors.Warning.text,
    ) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(painterResource(icon), contentDescription = null)
            Column {
                Text(text, style = MaterialTheme.typography.bodyMedium)
                action?.invoke()
            }
        }
    }
}

/** Gambar hiasan. Dibatasi 22% tinggi layar supaya form Login tetap utuh di HP kecil. */
@Composable
fun DecorativeImage(@DrawableRes image: Int, maxHeight: Dp, modifier: Modifier = Modifier) {
    val screenHeight = LocalWindowInfo.current.containerDpSize.height
    Image(
        painterResource(image),
        contentDescription = null,
        modifier.fillMaxWidth().height(minOf(maxHeight, screenHeight * 0.22f)),
    )
}

/** Kartu biru muda berisi ilustrasi 2:1, di layar sebelum punya household. */
@Composable
fun Illustration(@DrawableRes image: Int) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        DecorativeImage(image, maxHeight = 168.dp)
    }
}

/** Ikon putih di kotak biru, di samping nama aplikasi. */
@Composable
fun Logo() {
    Box(
        Modifier.size(48.dp).background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.medium),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.ic_logo),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
        )
    }
}
