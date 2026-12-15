package com.stockify.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

// Semua tinggi memakai heightIn agar teks tidak terpotong saat ukuran huruf diperbesar.

/** Aksi utama. Satu layar hanya punya satu. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp),
        enabled = enabled,
        shape = CircleShape,
    ) { Text(text, textAlign = TextAlign.Center) }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) = OutlineButton(
    text = text,
    onClick = onClick,
    modifier = modifier,
    enabled = enabled,
    textColor = MaterialTheme.colorScheme.primary,
    borderColor = MaterialTheme.colorScheme.primary,
)

/** Aksi berbahaya. Selalu membuka dialog konfirmasi, tidak langsung menjalankan aksinya. */
@Composable
fun DangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) = OutlineButton(
    text = text,
    onClick = onClick,
    modifier = modifier,
    enabled = enabled,
    textColor = MaterialTheme.colorScheme.onErrorContainer,
    borderColor = MaterialTheme.colorScheme.error,
)

/** Tombol di dalam kartu. Area sentuh 48 dp ditambahkan otomatis oleh Material. [danger]: lihat [DangerButton]. */
@Composable
fun SmallButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    danger: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 40.dp),
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = if (danger) colors.onErrorContainer else colors.primary),
        border = outline(enabled, if (danger) colors.error else colors.primary),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) { Text(text, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)) }
}

@Composable
private fun OutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    textColor: Color,
    borderColor: Color,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp),
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = textColor),
        border = outline(enabled, borderColor),
    ) { Text(text, textAlign = TextAlign.Center) }
}

@Composable
private fun outline(enabled: Boolean, color: Color) =
    BorderStroke(1.dp, if (enabled) color else MaterialTheme.colorScheme.outlineVariant)
