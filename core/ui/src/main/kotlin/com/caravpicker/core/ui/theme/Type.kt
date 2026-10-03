package com.caravpicker.core.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.caravpicker.core.ui.R

private val BarlowCondensed = FontFamily(
    Font(R.font.barlow_condensed_medium, FontWeight.Medium),
    Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold),
)

private fun TextStyle.condensed(weight: FontWeight = FontWeight.SemiBold) =
    copy(fontFamily = BarlowCondensed, fontWeight = weight)

internal val AmpRackTypography = Typography().run {
    copy(
        headlineLarge = headlineLarge.condensed(),
        headlineMedium = headlineMedium.condensed(),
        headlineSmall = headlineSmall.condensed(),
        titleLarge = titleLarge.condensed(),
        titleMedium = titleMedium.condensed().copy(fontSize = 18.sp),
        titleSmall = titleSmall.condensed(),
        labelLarge = labelLarge.condensed(FontWeight.Medium).copy(letterSpacing = 1.2.sp),
        labelMedium = labelMedium.condensed(FontWeight.Medium).copy(letterSpacing = 1.sp),
        labelSmall = labelSmall.condensed(FontWeight.Medium),
    )
}
