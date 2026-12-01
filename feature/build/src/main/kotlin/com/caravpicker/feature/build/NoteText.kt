package com.caravpicker.feature.build

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.caravpicker.core.domain.BoxMismatch
import com.caravpicker.core.domain.BoxSpace
import com.caravpicker.core.domain.BuildNote
import com.caravpicker.core.domain.NoteLevel
import com.caravpicker.core.domain.SpeakerSize
import com.caravpicker.core.domain.wireCapacityAmps
import com.caravpicker.core.ui.awgLabel
import com.caravpicker.core.ui.formatCount
import com.caravpicker.core.ui.ohmsLabel
import com.caravpicker.core.ui.trimmed

/** The sentence the build screen shows for each thing the check found. */
@Composable
fun noteText(note: BuildNote): String = when (note) {
    BuildNote.SubsNeedAmp -> stringResource(R.string.note_subs_need_amp)
    is BuildNote.NoSubLoad -> stringResource(R.string.note_no_sub_load, note.count, note.sub, note.minimumOhms.ohmsLabel())
    is BuildNote.SubPower -> stringResource(
        when {
            note.level == NoteLevel.Good -> R.string.note_sub_power_good
            note.ampWatts < note.subWatts -> R.string.note_sub_power_low
            else -> R.string.note_sub_power_high
        },
        note.ohms.ohmsLabel(),
        formatCount(note.ampWatts),
        formatCount(note.subWatts),
    )
    BuildNote.SubsNeedBox -> stringResource(R.string.note_subs_need_box)
    is BuildNote.BoxDoesNotFit -> stringResource(
        when (note.reason) {
            BoxMismatch.Size -> R.string.note_box_size
            BoxMismatch.Count -> R.string.note_box_count
            BoxMismatch.BuiltForOtherSub -> R.string.note_box_other_sub
            BoxMismatch.TooShallow -> R.string.note_box_shallow
            BoxMismatch.Volume -> R.string.note_box_volume
        },
    )
    is BuildNote.TooFewChannels -> stringResource(R.string.note_few_channels, note.needed, note.channels)
    is BuildNote.SpeakerLoadTooLow -> stringResource(R.string.note_speaker_load, note.ohms.ohmsLabel(), note.minimumOhms.ohmsLabel())
    is BuildNote.SpeakerPower -> stringResource(
        when {
            note.level == NoteLevel.Good -> R.string.note_speaker_power_good
            note.ampWatts < note.speakerWatts -> R.string.note_speaker_power_low
            else -> R.string.note_speaker_power_high
        },
        note.ampWatts,
        note.speakerWatts,
    )
    is BuildNote.SpeakersWantAmp -> stringResource(R.string.note_speakers_want_amp, note.speakerWatts)
    is BuildNote.FewPreouts -> if (note.pairs == 0) {
        stringResource(R.string.note_no_preouts)
    } else {
        stringResource(R.string.note_few_preouts, note.needed, note.pairs)
    }
    is BuildNote.PowerDraw -> when {
        note.level == NoteLevel.Good && note.stockAlternator -> stringResource(R.string.note_draw_stock_ok, note.drawAmps, note.alternatorAmps)
        note.level == NoteLevel.Good -> stringResource(R.string.note_draw_ok, note.drawAmps, note.alternatorAmps)
        note.stockAlternator -> stringResource(R.string.note_draw_over_stock, note.drawAmps, note.alternatorAmps)
        else -> stringResource(R.string.note_draw_over, note.drawAmps, note.alternatorAmps)
    }
    is BuildNote.DrawNeedsVehicle -> stringResource(R.string.note_draw_needs_vehicle, note.drawAmps)
    BuildNote.NeedsLineOutput -> stringResource(R.string.note_needs_line_output)
    is BuildNote.DspFewOutputs -> stringResource(R.string.note_dsp_few_outputs, note.outputs, note.needed)
    is BuildNote.BoxTooBig -> stringResource(R.string.note_box_too_big, note.space.place, note.vehicle.name, note.space.sizeLabel())
    is BuildNote.BoxFitsVehicle -> stringResource(R.string.note_box_fits_vehicle, note.space.place, note.vehicle.name, note.space.sizeLabel())
    is BuildNote.SpeakerSizeNotStock -> stringResource(R.string.note_speaker_size, note.size.label, factorySizes(note.front, note.rear))
    BuildNote.RadioTooTall -> stringResource(R.string.note_radio_too_tall)
    BuildNote.RadioNeedsKit -> stringResource(R.string.note_radio_needs_kit)
    BuildNote.NoPowerWire -> stringResource(R.string.note_no_power_wire)
    is BuildNote.WireTooThin -> stringResource(R.string.note_wire_thin, awgLabel(note.gauge), wireCapacityAmps(note.gauge), note.drawAmps)
    is BuildNote.FuseTooBig -> stringResource(R.string.note_fuse_big, note.fuseAmps, awgLabel(note.gauge), wireCapacityAmps(note.gauge))
    BuildNote.AddBig3 -> stringResource(R.string.note_big3)
    BuildNote.SetVehicle -> stringResource(R.string.note_set_vehicle)
    is BuildNote.AlternatorNotForVehicle -> stringResource(R.string.note_alternator_vehicle, note.vehicle.name)
    is BuildNote.BoxNotForVehicle -> stringResource(R.string.note_box_vehicle, note.madeFor, note.vehicle.name)
}

/** Width × height × depth in inches. */
fun BoxSpace.sizeLabel(): String = "${widthInches.trimmed()} × ${heightInches.trimmed()} × ${depthInches.trimmed()}\""

/** "6.5\"" when the front and rear match or the car has one pair, "6.5\" in front and 6x9\" in the rear" otherwise. */
@Composable
fun factorySizes(front: SpeakerSize?, rear: SpeakerSize?): String = when {
    front == null -> rear?.label.orEmpty()
    rear == null || rear == front -> front.label
    else -> stringResource(R.string.note_speaker_size_front_rear, front.label, rear.label)
}
