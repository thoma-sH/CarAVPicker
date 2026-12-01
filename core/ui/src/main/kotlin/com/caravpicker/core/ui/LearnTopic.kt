package com.caravpicker.core.ui

import androidx.annotation.Keep
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

/**
 * The Learn pages. They live here so any screen can link to one without depending on Learn.
 * Kept because it's part of a navigation route.
 */
@Keep
enum class LearnTopic { HowWePick, SqVsSpl, Soundstage, Power, Sensitivity, RmsVsPeak, Big3, Boxes }

@Composable
fun LearnTopic.title(): String = stringResource(
    when (this) {
        LearnTopic.HowWePick -> R.string.topic_how_we_pick
        LearnTopic.SqVsSpl -> R.string.topic_sq_vs_spl
        LearnTopic.Soundstage -> R.string.topic_soundstage
        LearnTopic.Power -> R.string.topic_power
        LearnTopic.Sensitivity -> R.string.topic_sensitivity
        LearnTopic.RmsVsPeak -> R.string.topic_rms_vs_peak
        LearnTopic.Big3 -> R.string.topic_big3
        LearnTopic.Boxes -> R.string.topic_boxes
    },
)
