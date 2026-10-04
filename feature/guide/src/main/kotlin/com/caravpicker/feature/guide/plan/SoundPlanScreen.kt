package com.caravpicker.feature.guide.plan

import androidx.activity.compose.BackHandler
import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.caravpicker.core.domain.BuildStep
import com.caravpicker.core.domain.Loudness
import com.caravpicker.core.domain.PowerPick
import com.caravpicker.core.domain.PowerReason
import com.caravpicker.core.domain.PowerSource
import com.caravpicker.core.domain.SpeakerKind
import com.caravpicker.core.domain.SystemGoal
import com.caravpicker.core.ui.ArtPanel
import com.caravpicker.core.ui.BackButton
import com.caravpicker.core.ui.BodyText
import com.caravpicker.core.ui.ChoiceCard
import com.caravpicker.core.ui.Display
import com.caravpicker.core.ui.Eyebrow
import com.caravpicker.core.ui.LearnTopic
import com.caravpicker.core.ui.Lead
import com.caravpicker.core.ui.PagerDots
import com.caravpicker.core.ui.ReadMoreLink
import com.caravpicker.core.ui.TradeOffs
import com.caravpicker.core.ui.art.HeadroomArt
import com.caravpicker.core.ui.art.SoundstageArt
import com.caravpicker.core.ui.formatRoughPrice
import com.caravpicker.core.ui.theme.CarAVTheme
import com.caravpicker.core.ui.title
import com.caravpicker.feature.guide.R
import com.caravpicker.feature.guide.planTitle
import com.caravpicker.feature.guide.title
import kotlinx.coroutines.launch
import kotlin.math.abs

private const val PAGE_COUNT = 3
private const val LAST_PAGE = PAGE_COUNT - 1

/**
 * Three pages before the checklist: coaxial or component, head unit or amp, then the plan
 * those answers add up to. Swiping opens up once a speaker type is picked.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoundPlanScreen(
    uiState: SoundPlanUiState,
    onKind: (SpeakerKind) -> Unit,
    onPower: (PowerSource) -> Unit,
    onLoudness: (Loudness) -> Unit,
    onSubLater: (Boolean) -> Unit,
    onDone: () -> Unit,
    onSkip: () -> Unit,
    onLearn: (LearnTopic) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState(pageCount = { PAGE_COUNT })
    val scope = rememberCoroutineScope()
    val page = pagerState.currentPage
    val goTo = { target: Int -> scope.launch { pagerState.animateScrollToPage(target) } }
    BackHandler(enabled = page > 0) { goTo(page - 1) }

    Scaffold(
        modifier = modifier,
        topBar = {
            CenterAlignedTopAppBar(
                title = { PagerDots(PAGE_COUNT, page) },
                navigationIcon = { BackButton(onClick = { if (page > 0) goTo(page - 1) else onBack() }) },
                actions = {
                    TextButton(onClick = onSkip) { Text(stringResource(R.string.plan_skip)) }
                },
            )
        },
        bottomBar = {
            if (uiState is SoundPlanUiState.Ready) {
                val label = when {
                    page < LAST_PAGE -> R.string.plan_next
                    uiState.isChange -> R.string.plan_save
                    else -> R.string.plan_start
                }
                BottomButton(
                    text = stringResource(label),
                    enabled = uiState.kind != null,
                    onClick = { if (page < LAST_PAGE) goTo(page + 1) else onDone() },
                )
            }
        },
    ) { padding ->
        if (uiState is SoundPlanUiState.Ready) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.padding(padding),
                userScrollEnabled = uiState.kind != null,
                verticalAlignment = Alignment.Top,
            ) { index ->
                // 0 while this page is settled, 1 once it's a full page away.
                val offset = { pagerState.currentPage - index + pagerState.currentPageOffsetFraction }
                when (index) {
                    0 -> SpeakersPage(uiState, offset, onKind, onLearn)
                    1 -> PowerPage(uiState, offset, onPower, onLoudness, onSubLater, onLearn)
                    else -> PlanPage(uiState)
                }
            }
        }
    }
}

@Composable
private fun SpeakersPage(
    state: SoundPlanUiState.Ready,
    offset: () -> Float,
    onKind: (SpeakerKind) -> Unit,
    onLearn: (LearnTopic) -> Unit,
) {
    val kind = state.kind
    PageColumn {
        PageHeader(R.string.plan_speakers_eyebrow, R.string.plan_speakers_title, R.string.plan_speakers_lead)
        PageArt(offset) { SoundstageArt(kind ?: SpeakerKind.Coaxial, it) }
        CardRow {
            listOf(SpeakerKind.Coaxial, SpeakerKind.Component).forEach { option ->
                ChoiceCard(
                    title = option.title(),
                    description = stringResource(
                        if (option == SpeakerKind.Coaxial) R.string.kind_coaxial_card else R.string.kind_component_card,
                    ),
                    selected = kind == option,
                    onClick = { onKind(option) },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
        }
        FadeBetween(kind) { shown ->
            when (shown) {
                SpeakerKind.Coaxial -> PlanTradeOffs(R.array.coaxial_good_for, R.array.coaxial_catch)
                SpeakerKind.Component -> PlanTradeOffs(R.array.component_good_for, R.array.component_catch)
                else -> Unit
            }
        }
        BodyText(stringResource(R.string.plan_speakers_why), Modifier.padding(top = 24.dp))
        val coaxial = state.coaxialPrices
        val component = state.componentPrices
        if (coaxial != null && component != null) {
            BodyText(
                text = stringResource(
                    R.string.plan_speaker_prices,
                    formatRoughPrice(coaxial.first),
                    formatRoughPrice(coaxial.last),
                    formatRoughPrice(component.first),
                    formatRoughPrice(component.last),
                ),
                modifier = Modifier.padding(top = 12.dp),
            )
        }
        if (kind == SpeakerKind.Component) {
            BodyText(stringResource(R.string.plan_factory_tweeters), Modifier.padding(top = 12.dp))
        }
        ReadMoreLink(
            text = LearnTopic.Soundstage.title(),
            onClick = { onLearn(LearnTopic.Soundstage) },
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun PowerPage(
    state: SoundPlanUiState.Ready,
    offset: () -> Float,
    onPower: (PowerSource) -> Unit,
    onLoudness: (Loudness) -> Unit,
    onSubLater: (Boolean) -> Unit,
    onLearn: (LearnTopic) -> Unit,
) {
    PageColumn {
        PageHeader(R.string.plan_power_eyebrow, R.string.plan_power_title, R.string.plan_power_lead)
        PageArt(offset) { HeadroomArt(state.power, state.loudness, it) }
        Question(R.string.loudness_question) {
            Loudness.entries.forEach { option ->
                FilterChip(
                    selected = state.loudness == option,
                    onClick = { onLoudness(option) },
                    label = { Text(option.title()) },
                )
            }
        }
        if (state.goal != SystemGoal.FullSystem) {
            Question(R.string.sub_later_question) {
                listOf(true to R.string.yes, false to R.string.no).forEach { (answer, label) ->
                    FilterChip(
                        selected = state.subLater == answer,
                        onClick = { onSubLater(answer) },
                        label = { Text(stringResource(label)) },
                    )
                }
            }
        }
        CardRow {
            PowerSource.entries.forEach { option ->
                ChoiceCard(
                    title = option.title(),
                    description = stringResource(
                        if (option == PowerSource.HeadUnit) R.string.power_head_unit_card else R.string.power_amp_card,
                    ),
                    selected = state.power == option,
                    onClick = { onPower(option) },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    tag = stringResource(R.string.suits_you).takeIf { option == state.recommended.source },
                )
            }
        }
        FadeBetween(state.recommended.reason) { Reason(it.text()) }
        FadeBetween(state.power) { shown ->
            if (shown == PowerSource.HeadUnit) {
                PlanTradeOffs(R.array.head_unit_good_for, R.array.head_unit_catch)
            } else {
                PlanTradeOffs(R.array.amp_good_for, R.array.amp_catch)
            }
        }
        BodyText(stringResource(R.string.plan_power_numbers), Modifier.padding(top = 24.dp))
        ReadMoreLink(
            text = LearnTopic.Power.title(),
            onClick = { onLearn(LearnTopic.Power) },
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun PlanPage(state: SoundPlanUiState.Ready) {
    val kind = state.kind ?: SpeakerKind.Coaxial
    PageColumn {
        Eyebrow(stringResource(R.string.plan_summary_eyebrow))
        FadeBetween(kind to state.power) { (shownKind, shownPower) ->
            Column {
                Display(planTitle(shownKind, shownPower), Modifier.padding(top = 8.dp))
                Lead(planLead(shownKind, shownPower), Modifier.padding(top = 12.dp))
            }
        }
        Column(
            Modifier
                .padding(top = 28.dp)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.large)
                .padding(20.dp),
        ) {
            Eyebrow(stringResource(R.string.plan_checklist), color = MaterialTheme.colorScheme.onSurfaceVariant)
            state.steps.forEachIndexed { index, step -> ChecklistLine(index + 1, step) }
            HorizontalDivider(Modifier.padding(vertical = 20.dp))
            Eyebrow(stringResource(R.string.plan_budget), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = stringResource(
                    R.string.price_range,
                    formatRoughPrice(state.budget.first),
                    formatRoughPrice(state.budget.last),
                ),
                modifier = Modifier.padding(top = 6.dp),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(R.string.plan_budget_note),
                modifier = Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        BodyText(stringResource(R.string.plan_ranks_parts), Modifier.padding(top = 20.dp))
    }
}

@Composable
private fun ChecklistLine(number: Int, step: BuildStep) {
    Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = number.toString().padStart(2, '0'),
            modifier = Modifier.width(36.dp),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(step.title().uppercase(), style = MaterialTheme.typography.titleMedium)
    }
}

/** A scrolling page, kept to a readable width on big screens. */
@Composable
private fun PageColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
            content = content,
        )
    }
}

@Composable
private fun PageHeader(@StringRes eyebrow: Int, @StringRes title: Int, @StringRes lead: Int) {
    Eyebrow(stringResource(eyebrow))
    Display(stringResource(title), Modifier.padding(top = 8.dp))
    Lead(stringResource(lead), Modifier.padding(top = 12.dp))
}

/** The page's drawing. It trails the swipe at half speed, so the pages feel layered. */
@Composable
private fun PageArt(offset: () -> Float, art: @Composable (Modifier) -> Unit) {
    ArtPanel(
        Modifier
            .padding(top = 24.dp)
            .fillMaxWidth()
            .height(200.dp),
    ) {
        art(
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    val distance = offset()
                    translationX = distance * size.width * 0.5f
                    alpha = 1f - abs(distance).coerceAtMost(1f) * 0.6f
                }
                .padding(12.dp),
        )
    }
}

@Composable
private fun CardRow(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier
            .padding(top = 16.dp)
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Composable
private fun Question(@StringRes question: Int, chips: @Composable RowScope.() -> Unit) {
    Text(
        text = stringResource(question),
        modifier = Modifier.padding(top = 20.dp),
        style = MaterialTheme.typography.titleMedium,
    )
    Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), content = chips)
}

/** Why one card got the "Suits you" tag, behind a green rule. */
@Composable
private fun Reason(text: String) {
    Row(
        Modifier
            .padding(top = 16.dp)
            .height(IntrinsicSize.Min),
    ) {
        Box(
            Modifier
                .width(2.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.tertiary),
        )
        Text(
            text = text,
            modifier = Modifier.padding(start = 12.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PlanTradeOffs(@ArrayRes goodFor: Int, @ArrayRes theCatch: Int) {
    TradeOffs(
        goodFor = stringArrayResource(goodFor).toList(),
        theCatch = stringArrayResource(theCatch).toList(),
        modifier = Modifier.padding(top = 28.dp),
    )
}

/** Cross-fades when [target] changes, so swapped copy doesn't jump. */
@Composable
private fun <T> FadeBetween(target: T, content: @Composable (T) -> Unit) {
    AnimatedContent(
        targetState = target,
        transitionSpec = { fadeIn(tween(260, delayMillis = 60)) togetherWith fadeOut(tween(120)) },
        label = "fade",
    ) { content(it) }
}

@Composable
private fun BottomButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(16.dp),
    ) {
        Button(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = MaterialTheme.shapes.small,
        ) {
            Text(text.uppercase(), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun Loudness.title(): String = stringResource(
    when (this) {
        Loudness.Background -> R.string.loudness_background
        Loudness.TurnedUp -> R.string.loudness_turned_up
        Loudness.Loud -> R.string.loudness_loud
    },
)

@Composable
private fun PowerReason.text(): String = stringResource(
    when (this) {
        PowerReason.ComponentsNeedPower -> R.string.reason_components
        PowerReason.LoudListening -> R.string.reason_loud
        PowerReason.SubLater -> R.string.reason_sub_later
        PowerReason.HeadUnitIsEnough -> R.string.reason_head_unit_enough
    },
)

@Composable
private fun planLead(kind: SpeakerKind, power: PowerSource): String = stringResource(
    when {
        kind == SpeakerKind.Component && power == PowerSource.Amplifier -> R.string.plan_lead_component_amp
        kind == SpeakerKind.Component -> R.string.plan_lead_component_head_unit
        power == PowerSource.Amplifier -> R.string.plan_lead_coaxial_amp
        else -> R.string.plan_lead_coaxial_head_unit
    },
)

@Preview(heightDp = 1400)
@Composable
private fun SoundPlanScreenPreview() {
    CarAVTheme {
        SoundPlanScreen(
            uiState = SoundPlanUiState.Ready(
                goal = SystemGoal.BetterSound,
                kind = SpeakerKind.Component,
                power = PowerSource.Amplifier,
                recommended = PowerPick(PowerSource.Amplifier, PowerReason.ComponentsNeedPower),
                loudness = Loudness.TurnedUp,
                subLater = false,
                coaxialPrices = 6999..24995,
                componentPrices = 18999..78999,
                steps = listOf(BuildStep.HeadUnit, BuildStep.Speakers, BuildStep.SpeakerAmp),
                budget = 58000..202000,
                isChange = false,
            ),
            onKind = {},
            onPower = {},
            onLoudness = {},
            onSubLater = {},
            onDone = {},
            onSkip = {},
            onLearn = {},
            onBack = {},
        )
    }
}
