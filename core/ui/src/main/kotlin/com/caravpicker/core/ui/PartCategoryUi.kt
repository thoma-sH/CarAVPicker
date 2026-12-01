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
        PartCategory.Tweeter -> R.string.category_tweeter
        PartCategory.Subwoofer -> R.string.category_subwoofer
        PartCategory.Amplifier -> R.string.category_amplifier
        PartCategory.Dsp -> R.string.category_dsp
        PartCategory.LineOutputConverter -> R.string.category_line_output_converter
        PartCategory.Enclosure -> R.string.category_enclosure
        PartCategory.Battery -> R.string.category_battery
        PartCategory.Alternator -> R.string.category_alternator
        PartCategory.WiringKit -> R.string.category_wiring_kit
        PartCategory.Wire -> R.string.category_wire
        PartCategory.Electrical -> R.string.category_electrical
        PartCategory.Fuse -> R.string.category_fuse
        PartCategory.DistributionBlock -> R.string.category_distribution_block
        PartCategory.Terminal -> R.string.category_terminal
    },
)

@DrawableRes
fun PartCategory.iconRes(): Int = when (this) {
    PartCategory.HeadUnit -> R.drawable.ic_part_head_unit
    PartCategory.Speaker -> R.drawable.ic_part_speaker
    PartCategory.Tweeter -> R.drawable.ic_part_tweeter
    PartCategory.Subwoofer -> R.drawable.ic_part_subwoofer
    PartCategory.Amplifier -> R.drawable.ic_part_amplifier
    PartCategory.Dsp -> R.drawable.ic_part_dsp
    PartCategory.LineOutputConverter -> R.drawable.ic_part_loc
    PartCategory.Enclosure -> R.drawable.ic_part_enclosure
    PartCategory.Battery -> R.drawable.ic_part_battery
    PartCategory.Alternator -> R.drawable.ic_part_alternator
    PartCategory.WiringKit -> R.drawable.ic_part_wiring_kit
    PartCategory.Wire -> R.drawable.ic_part_wire
    PartCategory.Electrical -> R.drawable.ic_part_electrical
    PartCategory.Fuse -> R.drawable.ic_part_fuse
    PartCategory.DistributionBlock -> R.drawable.ic_part_distribution
    PartCategory.Terminal -> R.drawable.ic_part_terminal
}

/** How the home screen groups the categories. */
enum class CategorySection { Audio, Power, Install }

fun PartCategory.section(): CategorySection = when (this) {
    PartCategory.HeadUnit, PartCategory.Speaker, PartCategory.Tweeter, PartCategory.Subwoofer,
    PartCategory.Amplifier, PartCategory.Dsp, PartCategory.LineOutputConverter,
    PartCategory.Enclosure -> CategorySection.Audio
    PartCategory.Battery, PartCategory.Alternator, PartCategory.Electrical -> CategorySection.Power
    PartCategory.WiringKit, PartCategory.Wire, PartCategory.Fuse, PartCategory.DistributionBlock,
    PartCategory.Terminal -> CategorySection.Install
}

@Composable
fun CategorySection.title(): String = stringResource(
    when (this) {
        CategorySection.Audio -> R.string.category_section_audio
        CategorySection.Power -> R.string.category_section_power
        CategorySection.Install -> R.string.category_section_install
    },
)
