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

private val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
)

private fun TextStyle.condensed(weight: FontWeight = FontWeight.SemiBold) =
    copy(fontFamily = BarlowCondensed, fontWeight = weight)

// Barlow Condensed for anything you scan (headlines, labels, prices), Inter for anything you read.
internal val AmpRackTypography = Typography().run {
    copy(
        displayLarge = displayLarge.condensed(),
        displayMedium = displayMedium.condensed(),
        displaySmall = displaySmall.condensed().copy(fontSize = 38.sp, lineHeight = 42.sp),
        headlineLarge = headlineLarge.condensed(),
        headlineMedium = headlineMedium.condensed(),
        headlineSmall = headlineSmall.condensed(),
        titleLarge = titleLarge.condensed(),
        titleMedium = titleMedium.condensed().copy(fontSize = 18.sp),
        titleSmall = titleSmall.condensed(),
        bodyLarge = bodyLarge.copy(fontFamily = Inter, lineHeight = 25.sp),
        bodyMedium = bodyMedium.copy(fontFamily = Inter, lineHeight = 21.sp),
        bodySmall = bodySmall.copy(fontFamily = Inter),
        labelLarge = labelLarge.condensed(FontWeight.Medium).copy(letterSpacing = 1.2.sp),
        labelMedium = labelMedium.condensed(FontWeight.Medium).copy(letterSpacing = 1.sp),
        labelSmall = labelSmall.condensed(FontWeight.Medium),
    )
}
