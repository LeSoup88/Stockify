package com.stockify.app.ui.theme

import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

private val Blue = Color(0xFF2563EB)
private val DarkBlue = Color(0xFF1D4ED8)
private val HighlightBlue = Color(0xFFD3E0FB)
private val LightBlue = Color(0xFFE9EFFD)
private val Background = Color(0xFFF2F1F1)
private val WarmNeutral = Color(0xFFF1ECE6)
private val TextPrimary = Color(0xFF1C1C1E)
private val TextSecondary = Color(0xFF6B645D)

/** Peran warna mengikuti DESIGN bagian 2. Tidak ada tema gelap. */
internal val StockifyColorScheme = lightColorScheme(
    primary = Blue,
    onPrimary = Color.White,
    primaryContainer = HighlightBlue,
    onPrimaryContainer = TextPrimary,
    secondary = Blue,
    onSecondary = Color.White,
    secondaryContainer = LightBlue,
    onSecondaryContainer = DarkBlue,
    background = Background,
    onBackground = TextPrimary,
    surface = Color.White,
    onSurface = TextPrimary,
    surfaceVariant = WarmNeutral,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color.White,
    inverseSurface = TextPrimary,
    outline = Color(0xFF8E8780),
    outlineVariant = Color(0xFFBDB4AA),
    error = Color(0xFFB91C1C),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF991B1B),
)

/** Warna satu status barang (DESIGN bagian 2). */
class StatusColors(val container: Color, val text: Color, val dot: Color)

/** Warna yang tidak punya padanan di Material 3. */
object StockifyColors {
    val Placeholder = Color(0xFF757575)
    val Skeleton = Color(0xFFE3E1DF)
    val NavActive = Color(0xFF5182EF)
    val NavInactive = Color(0xFFC9C9CE)

    val Safe = StatusColors(container = Color(0xFFDCFCE7), text = Color(0xFF166534), dot = Color(0xFF16A34A))
    val Low = StatusColors(container = Color(0xFFFEF3C7), text = Color(0xFF92400E), dot = Color(0xFFD97706))
    /** Utang (aku harus bayar) dan piutang (aku akan terima). Titiknya tidak dipakai. */
    val Debt = StatusColors(container = Color(0xFFFFEDD5), text = Color(0xFF9A3412), dot = Color(0xFF9A3412))
    val Receivable = StatusColors(container = LightBlue, text = DarkBlue, dot = DarkBlue)

    /** Kotak peringatan, mis. "Cek mutasi rekeningmu dulu". */
    val Warning = StatusColors(container = Color(0xFFFEF3C7), text = Color(0xFF78350F), dot = Color(0xFF78350F))

    val Empty = StatusColors(container = Color(0xFFFEE2E2), text = Color(0xFF991B1B), dot = Color(0xFFDC2626))
}
