package com.caravpicker.core.ui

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
    },
)
