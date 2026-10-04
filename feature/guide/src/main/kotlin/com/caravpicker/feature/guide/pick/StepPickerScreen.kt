package com.caravpicker.feature.guide.pick

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.caravpicker.core.domain.BuildStep
import com.caravpicker.core.domain.PowerSource
import com.caravpicker.core.domain.Product
import com.caravpicker.core.ui.AssistantBubble
import com.caravpicker.core.ui.BackButton
import com.caravpicker.core.ui.FilterBar
import com.caravpicker.core.ui.FitBadge
import com.caravpicker.core.ui.LearnTopic
import com.caravpicker.core.ui.NoMatches
import com.caravpicker.core.ui.PartFilter
import com.caravpicker.core.ui.PartImage
import com.caravpicker.core.ui.PriceText
import com.caravpicker.core.ui.ReadMoreLink
import com.caravpicker.core.ui.summary
import com.caravpicker.core.ui.title
import com.caravpicker.feature.guide.R
import com.caravpicker.feature.guide.learnTopic
import com.caravpicker.feature.guide.plural
import com.caravpicker.feature.guide.text
import com.caravpicker.feature.guide.title
import com.caravpicker.feature.guide.why
import com.caravpicker.core.ui.R as UiR

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StepPickerScreen(
    uiState: StepPickerUiState,
    onPick: (Product) -> Unit,
    onSkip: () -> Unit,
    onSubCount: (Int) -> Unit,
    onSpeakerPairs: (Int) -> Unit,
    onFilterChange: (PartFilter) -> Unit,
    onOpenPart: (String) -> Unit,
    onLearn: (LearnTopic) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text((uiState as? StepPickerUiState.Ready)?.step?.title()?.uppercase().orEmpty()) },
                navigationIcon = { BackButton(onClick = onBack) },
            )
        },
    ) { padding ->
        if (uiState is StepPickerUiState.Ready) {
            LazyColumn(contentPadding = padding) {
                item {
                    val topic = uiState.step.learnTopic()
                    AssistantBubble(
                        title = uiState.step.why(uiState.powerSource),
                        message = rankedForText(uiState),
                        footer = { ReadMoreLink(topic.title(), onClick = { onLearn(topic) }) },
                    )
                }
                when (uiState.step) {
                    BuildStep.Subwoofer -> item {
                        Choice(listOf(1 to R.string.one_sub, 2 to R.string.two_subs), uiState.subCount, onSubCount)
                    }
                    BuildStep.Speakers -> item {
                        Choice(listOf(1 to R.string.front_only, 2 to R.string.front_and_rear), uiState.speakerPairs, onSpeakerPairs)
                    }
                    else -> Unit
                }
                if (uiState.canSkip) {
                    item {
                        TextButton(onClick = onSkip, modifier = Modifier.padding(horizontal = 8.dp)) {
                            Text(stringResource(R.string.skip_step))
                        }
                    }
                }
                item(key = "filters") {
                    FilterBar(uiState.filter, uiState.filterOptions, onFilterChange)
                    HorizontalDivider()
                }
                if (uiState.options.isEmpty()) item { NoMatches() }
                items(uiState.options, key = { it.product.id }) { option ->
                    PickRow(
                        option = option,
                        picked = option.product.id == uiState.pickedId,
                        onPick = { onPick(option.product) },
                        onInfo = { onOpenPart(option.product.id) },
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun rankedForText(state: StepPickerUiState.Ready): String = when {
    state.step == BuildStep.Speakers && state.speakerKind != null && state.powerSource != null -> stringResource(
        if (state.powerSource == PowerSource.HeadUnit) R.string.ranked_for_head_unit_power else R.string.ranked_for_amp_power,
        state.speakerKind.plural(),
    )
    state.step == BuildStep.HeadUnit && state.powerSource == PowerSource.HeadUnit ->
        stringResource(R.string.ranked_by_built_in_power)
    state.rankedFor != null -> stringResource(R.string.ranked_for_part, state.rankedFor.name)
    state.drawAmps != null -> stringResource(R.string.ranked_for_draw, state.drawAmps)
    state.options.any { it.match != null } -> stringResource(R.string.ranked_best_first)
    else -> stringResource(R.string.sorted_by_price)
}

@Composable
private fun Choice(options: List<Pair<Int, Int>>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (value, label) ->
            FilterChip(
                selected = value == selected,
                onClick = { onSelect(value) },
                label = { Text(stringResource(label)) },
            )
        }
    }
}

@Composable
private fun PickRow(option: PickOption, picked: Boolean, onPick: () -> Unit, onInfo: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (picked) MaterialTheme.colorScheme.surfaceContainer else Color.Transparent)
            .clickable(onClick = onPick)
            .padding(start = 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PartImage(option.product, Modifier.size(64.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = option.product.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = option.product.specs.summary(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            option.match?.let { match ->
                FitBadge(match.fit, Modifier.padding(top = 6.dp))
                Text(
                    text = match.note.text(),
                    modifier = Modifier.padding(top = 2.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (picked) {
                Text(
                    text = stringResource(R.string.in_your_build).uppercase(),
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            PriceText(option.product.priceCents, Modifier.padding(end = 16.dp))
            IconButton(onClick = onInfo) {
                Icon(
                    painter = painterResource(UiR.drawable.ic_info),
                    contentDescription = stringResource(R.string.part_details),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
