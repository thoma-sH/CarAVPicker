package com.caravpicker.feature.guide

import androidx.annotation.DrawableRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.caravpicker.core.domain.BassLevel
import com.caravpicker.core.domain.BuildStep
import com.caravpicker.core.domain.Note
import com.caravpicker.core.domain.PowerVerdict
import com.caravpicker.core.domain.SystemGoal
import com.caravpicker.core.domain.WireMaterial
import com.caravpicker.core.ui.ohmsLabel
import com.caravpicker.core.ui.trimmed

@Composable
fun BuildStep.title(): String = stringResource(
    when (this) {
        BuildStep.HeadUnit -> R.string.step_head_unit
        BuildStep.Speakers -> R.string.step_speakers
        BuildStep.Subwoofer -> R.string.step_subwoofer
        BuildStep.Enclosure -> R.string.step_enclosure
        BuildStep.SubAmp -> R.string.step_sub_amp
        BuildStep.SpeakerAmp -> R.string.step_speaker_amp
        BuildStep.WiringKit -> R.string.step_wiring_kit
        BuildStep.PowerCheck -> R.string.step_power_check
    },
)

@Composable
fun BuildStep.why(): String = stringResource(
    when (this) {
        BuildStep.HeadUnit -> R.string.why_head_unit
        BuildStep.Speakers -> R.string.why_speakers
        BuildStep.Subwoofer -> R.string.why_subwoofer
        BuildStep.Enclosure -> R.string.why_enclosure
        BuildStep.SubAmp -> R.string.why_sub_amp
        BuildStep.SpeakerAmp -> R.string.why_speaker_amp
        BuildStep.WiringKit -> R.string.why_wiring_kit
        BuildStep.PowerCheck -> R.string.why_power_check
    },
)

@Composable
fun SystemGoal.title(): String = stringResource(
    when (this) {
        SystemGoal.BetterSound -> R.string.goal_better_sound
        SystemGoal.AddBass -> R.string.goal_add_bass
        SystemGoal.FullSystem -> R.string.goal_full_system
    },
)

@Composable
fun SystemGoal.description(): String = stringResource(
    when (this) {
        SystemGoal.BetterSound -> R.string.goal_better_sound_body
        SystemGoal.AddBass -> R.string.goal_add_bass_body
        SystemGoal.FullSystem -> R.string.goal_full_system_body
    },
)

@DrawableRes
fun SystemGoal.illustration(): Int = when (this) {
    SystemGoal.BetterSound -> R.drawable.ill_goal_better_sound
    SystemGoal.AddBass -> R.drawable.ill_goal_add_bass
    SystemGoal.FullSystem -> R.drawable.ill_goal_full_system
}

@Composable
fun BassLevel.title(): String = stringResource(
    when (this) {
        BassLevel.Daily -> R.string.level_daily
        BassLevel.Loud -> R.string.level_loud
        BassLevel.Competition -> R.string.level_competition
    },
)

@Composable
fun BassLevel.range(): String = stringResource(
    when (this) {
        BassLevel.Daily -> R.string.level_daily_range
        BassLevel.Loud -> R.string.level_loud_range
        BassLevel.Competition -> R.string.level_competition_range
    },
)

@Composable
fun Note.text(): String = when (this) {
    is Note.SubPower -> when {
        totalWatts in level -> stringResource(R.string.note_sub_in_range, totalWatts, level.title())
        totalWatts < level.minWatts -> stringResource(R.string.note_sub_below, totalWatts, level.title())
        else -> stringResource(R.string.note_sub_above, totalWatts, level.title())
    }
    is Note.AmpPower -> stringResource(R.string.note_amp_power, ampWatts, ohms.ohmsLabel(), subWatts)
    Note.NeedsMonoAmp -> stringResource(R.string.note_needs_mono)
    Note.NoStableLoad -> stringResource(R.string.note_no_stable_load)
    is Note.BoxSize -> stringResource(R.string.note_box_size, boxInches, subInches)
    is Note.BoxCount -> stringResource(R.string.note_box_count, boxSubs, subCount)
    is Note.BoxTypeNotRated -> stringResource(R.string.note_box_type, boxType.name.lowercase())
    is Note.BoxVolume -> stringResource(R.string.note_box_volume, perSubCuFt.trimmed(), recommendedCuFt.trimmed())
    Note.NoVolumeData -> stringResource(R.string.note_no_volume_data)
    is Note.SpeakerPower -> stringResource(R.string.note_speaker_power, ampWatts, ohms.ohmsLabel(), speakerWatts)
    is Note.TooFewChannels -> stringResource(R.string.note_too_few_channels, channels, needed)
    is Note.Preouts -> if (amps == 0) {
        stringResource(R.string.note_preouts_no_amps, pairs)
    } else {
        stringResource(R.string.note_preouts, pairs, amps)
    }
    is Note.KitCapacity -> when {
        fuseAmps < drawAmps -> stringResource(R.string.note_kit_small, fuseAmps, drawAmps)
        material == WireMaterial.Cca -> stringResource(R.string.note_kit_cca, fuseAmps, drawAmps)
        else -> stringResource(R.string.note_kit_ok, fuseAmps, drawAmps)
    }
}

@Composable
fun PowerVerdict.color(): Color = when (this) {
    PowerVerdict.Fine -> MaterialTheme.colorScheme.tertiary
    PowerVerdict.Tight -> MaterialTheme.colorScheme.primary
    PowerVerdict.OverAlternator -> MaterialTheme.colorScheme.error
}
