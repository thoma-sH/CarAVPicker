package com.caravpicker.core.ui

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.caravpicker.core.domain.PartCategory

@Composable
fun PartCategory.title(): String = stringResource(
    when (this) {
        PartCategory.HeadUnit -> R.string.category_head_unit
        PartCategory.Speaker -> R.string.category_speaker
        PartCategory.Subwoofer -> R.string.category_subwoofer
        PartCategory.Amplifier -> R.string.category_amplifier
        PartCategory.Enclosure -> R.string.category_enclosure
        PartCategory.WiringKit -> R.string.category_wiring_kit
        PartCategory.Electrical -> R.string.category_electrical
    },
)

@DrawableRes
fun PartCategory.iconRes(): Int = when (this) {
    PartCategory.HeadUnit -> R.drawable.ic_part_head_unit
    PartCategory.Speaker -> R.drawable.ic_part_speaker
    PartCategory.Subwoofer -> R.drawable.ic_part_subwoofer
    PartCategory.Amplifier -> R.drawable.ic_part_amplifier
    PartCategory.Enclosure -> R.drawable.ic_part_enclosure
    PartCategory.WiringKit -> R.drawable.ic_part_wiring_kit
    PartCategory.Electrical -> R.drawable.ic_part_electrical
}
