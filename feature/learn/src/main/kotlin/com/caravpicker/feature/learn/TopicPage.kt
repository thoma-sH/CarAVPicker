package com.caravpicker.feature.learn

import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.caravpicker.core.domain.SpeakerKind
import com.caravpicker.core.ui.LearnTopic
import com.caravpicker.core.ui.art.Big3Art
import com.caravpicker.core.ui.art.BoxArt
import com.caravpicker.core.ui.art.ComponentKitArt
import com.caravpicker.core.ui.art.Focus
import com.caravpicker.core.ui.art.FocusArt
import com.caravpicker.core.ui.art.HeadroomArt
import com.caravpicker.core.ui.art.PowerBarsArt
import com.caravpicker.core.ui.art.PowerSource
import com.caravpicker.core.ui.art.SensitivityArt
import com.caravpicker.core.ui.art.SoundstageArt

/** One Learn page. The words live in strings.xml; this says how they go together. */
internal class TopicPage(
    @StringRes val section: Int,
    @StringRes val hook: Int,
    @StringRes val lead: Int,
    val passages: List<Passage>,
    @ArrayRes val takeaway: Int,
    val related: List<LearnTopic>,
)

/** A titled run of text, with an optional drawing after it. */
internal class Passage(
    @StringRes val title: Int,
    @StringRes val body: Int,
    val figure: (@Composable (Modifier) -> Unit)? = null,
)

internal fun LearnTopic.page(): TopicPage = when (this) {
    LearnTopic.HowWePick -> TopicPage(
        section = R.string.section_our_picks,
        hook = R.string.pick_hook,
        lead = R.string.pick_lead,
        passages = listOf(
            Passage(R.string.pick_1_title, R.string.pick_1_body),
            Passage(R.string.pick_2_title, R.string.pick_2_body),
            Passage(R.string.pick_3_title, R.string.pick_3_body),
            Passage(R.string.pick_4_title, R.string.pick_4_body),
            Passage(R.string.pick_5_title, R.string.pick_5_body),
        ),
        takeaway = R.array.pick_takeaway,
        related = listOf(LearnTopic.RmsVsPeak, LearnTopic.Big3),
    )
    LearnTopic.SqVsSpl -> TopicPage(
        section = R.string.section_your_build,
        hook = R.string.sq_hook,
        lead = R.string.sq_lead,
        passages = listOf(
            Passage(R.string.sq_1_title, R.string.sq_1_body),
            Passage(R.string.sq_2_title, R.string.sq_2_body),
            Passage(R.string.sq_3_title, R.string.sq_3_body),
        ),
        takeaway = R.array.sq_takeaway,
        related = listOf(LearnTopic.Soundstage, LearnTopic.Big3),
    )
    LearnTopic.Soundstage -> TopicPage(
        section = R.string.section_speakers,
        hook = R.string.soundstage_hook,
        lead = R.string.soundstage_lead,
        passages = listOf(
            Passage(R.string.soundstage_1_title, R.string.soundstage_1_body),
            Passage(R.string.soundstage_2_title, R.string.soundstage_2_body) { ComponentKitArt(it) },
            Passage(R.string.soundstage_3_title, R.string.soundstage_3_body),
            Passage(R.string.soundstage_4_title, R.string.soundstage_4_body),
        ),
        takeaway = R.array.soundstage_takeaway,
        related = listOf(LearnTopic.Power, LearnTopic.Sensitivity),
    )
    LearnTopic.Power -> TopicPage(
        section = R.string.section_power,
        hook = R.string.power_hook,
        lead = R.string.power_lead,
        passages = listOf(
            Passage(R.string.power_1_title, R.string.power_1_body),
            Passage(R.string.power_2_title, R.string.power_2_body),
            Passage(R.string.power_3_title, R.string.power_3_body),
            Passage(R.string.power_4_title, R.string.power_4_body),
        ),
        takeaway = R.array.power_takeaway,
        related = listOf(LearnTopic.Sensitivity, LearnTopic.RmsVsPeak),
    )
    LearnTopic.Sensitivity -> TopicPage(
        section = R.string.section_speakers,
        hook = R.string.sensitivity_hook,
        lead = R.string.sensitivity_lead,
        passages = listOf(
            Passage(R.string.sensitivity_1_title, R.string.sensitivity_1_body),
            Passage(R.string.sensitivity_2_title, R.string.sensitivity_2_body),
            Passage(R.string.sensitivity_3_title, R.string.sensitivity_3_body),
        ),
        takeaway = R.array.sensitivity_takeaway,
        related = listOf(LearnTopic.Power, LearnTopic.RmsVsPeak),
    )
    LearnTopic.RmsVsPeak -> TopicPage(
        section = R.string.section_power,
        hook = R.string.rms_hook,
        lead = R.string.rms_lead,
        passages = listOf(
            Passage(R.string.rms_1_title, R.string.rms_1_body),
            Passage(R.string.rms_2_title, R.string.rms_2_body),
            Passage(R.string.rms_3_title, R.string.rms_3_body),
        ),
        takeaway = R.array.rms_takeaway,
        related = listOf(LearnTopic.Power, LearnTopic.Big3),
    )
    LearnTopic.Big3 -> TopicPage(
        section = R.string.section_electrical,
        hook = R.string.big3_hook,
        lead = R.string.big3_lead,
        passages = listOf(
            Passage(R.string.big3_1_title, R.string.big3_1_body),
            Passage(R.string.big3_2_title, R.string.big3_2_body),
            Passage(R.string.big3_3_title, R.string.big3_3_body),
        ),
        takeaway = R.array.big3_takeaway,
        related = listOf(LearnTopic.RmsVsPeak, LearnTopic.Power),
    )
    LearnTopic.Boxes -> TopicPage(
        section = R.string.section_subwoofers,
        hook = R.string.boxes_hook,
        lead = R.string.boxes_lead,
        passages = listOf(
            Passage(R.string.boxes_1_title, R.string.boxes_1_body),
            Passage(R.string.boxes_2_title, R.string.boxes_2_body),
            Passage(R.string.boxes_3_title, R.string.boxes_3_body),
        ),
        takeaway = R.array.boxes_takeaway,
        related = listOf(LearnTopic.RmsVsPeak, LearnTopic.Big3),
    )
}

/**
 * The topic's drawing. [kind], [power] and [focus] are for the pages you can play with; the
 * defaults show each one in its most telling state.
 */
@Composable
internal fun TopicArt(
    topic: LearnTopic,
    modifier: Modifier = Modifier,
    kind: SpeakerKind = SpeakerKind.Component,
    power: PowerSource = PowerSource.HeadUnit,
    focus: Focus = Focus.Balanced,
) {
    when (topic) {
        // Honest ratings are the heart of it, so it shares the RMS page's drawing.
        LearnTopic.HowWePick -> PowerBarsArt(modifier)
        LearnTopic.SqVsSpl -> FocusArt(focus, modifier)
        LearnTopic.Soundstage -> SoundstageArt(kind, modifier)
        LearnTopic.Power -> HeadroomArt(power, modifier)
        LearnTopic.Sensitivity -> SensitivityArt(modifier)
        LearnTopic.RmsVsPeak -> PowerBarsArt(modifier)
        LearnTopic.Big3 -> Big3Art(modifier)
        LearnTopic.Boxes -> BoxArt(modifier)
    }
}
