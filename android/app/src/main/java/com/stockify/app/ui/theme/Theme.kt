package com.stockify.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

/** medium = alas ikon, large = kartu, extraLarge = bottom sheet. Pill memakai CircleShape. */
private val StockifyShapes = Shapes(
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun StockifyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StockifyColorScheme,
        shapes = StockifyShapes,
        typography = StockifyTypography,
        content = content,
    )
}
