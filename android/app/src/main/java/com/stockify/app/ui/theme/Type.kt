package com.stockify.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.stockify.app.R

@OptIn(ExperimentalTextApi::class)
private fun jakartaSans(weight: FontWeight) = Font(
    resId = R.font.plus_jakarta_sans,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

private val JakartaSans = FontFamily(
    jakartaSans(FontWeight.Normal),
    jakartaSans(FontWeight.SemiBold),
    jakartaSans(FontWeight.Bold),
)

private fun style(size: Int, lineHeight: Int, weight: FontWeight) = TextStyle(
    fontFamily = JakartaSans,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    fontWeight = weight,
)

private val Default = Typography()

/** Ukuran mengikuti DESIGN bagian 3. Slot lain hanya diganti hurufnya. */
internal val StockifyTypography = Typography(
    displayLarge = Default.displayLarge.copy(fontFamily = JakartaSans),
    displayMedium = Default.displayMedium.copy(fontFamily = JakartaSans),
    displaySmall = style(28, 36, FontWeight.Bold),
    headlineLarge = Default.headlineLarge.copy(fontFamily = JakartaSans),
    headlineMedium = style(28, 36, FontWeight.Bold),
    headlineSmall = Default.headlineSmall.copy(fontFamily = JakartaSans),
    titleLarge = style(20, 28, FontWeight.Bold),
    titleMedium = style(18, 26, FontWeight.Bold),
    titleSmall = Default.titleSmall.copy(fontFamily = JakartaSans),
    bodyLarge = style(16, 24, FontWeight.SemiBold),
    bodyMedium = style(14, 20, FontWeight.Normal),
    bodySmall = style(13, 18, FontWeight.Normal),
    labelLarge = style(16, 24, FontWeight.SemiBold),
    labelMedium = style(12, 16, FontWeight.SemiBold),
    labelSmall = Default.labelSmall.copy(fontFamily = JakartaSans),
)
