package com.caravpicker.core.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Every filter for a category in one sheet: chips for choices, a two-ended slider for numbers.
 * Changes apply as they're made, and the button at the bottom says how many parts are left.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterSheet(
    states: List<FacetState>,
    filter: PartFilter,
    shownCount: Int,
    onFilterChange: (PartFilter) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.filters).uppercase(),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 1.sp),
            )
            if (filter.facetCount > 0) {
                TextButton(onClick = { onFilterChange(filter.cleared()) }) { Text(stringResource(R.string.clear_all)) }
            }
        }
        HorizontalDivider()
        LazyColumn(Modifier.weight(1f, fill = false)) {
            items(states, key = { it.facet.key }) { state ->
                when (state) {
                    is ChoiceState -> ChoiceSection(state, onToggle = { onFilterChange(filter.toggled(state.facet, it)) })
                    is RangeState -> RangeSection(state, onRange = { onFilterChange(filter.withRange(state.facet, it)) })
                }
                HorizontalDivider()
            }
        }
        Button(
            onClick = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Text(pluralStringResource(R.plurals.show_parts, shownCount, formatCount(shownCount)))
        }
    }
}

/** Long option lists, like the brands a box is built for, start with the first dozen showing. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChoiceSection(state: ChoiceState, onToggle: (String) -> Unit) {
    var expanded by rememberSaveable(state.facet.key) { mutableStateOf(false) }
    val long = state.options.size > COLLAPSED_OPTIONS
    val shown = if (expanded || !long) state.options else state.options.filterIndexed { i, option -> i < COLLAPSED_OPTIONS || option.selected }
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = if (long) 0.dp else 8.dp)) {
        FacetTitle(stringResource(state.facet.label))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            shown.forEach { option ->
                FilterChip(
                    selected = option.selected,
                    onClick = { onToggle(option.value) },
                    enabled = option.selected || option.count > 0,
                    label = {
                        Row {
                            Text(option.value)
                            Text(
                                text = " ${formatCount(option.count)}",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                )
            }
        }
        if (long) {
            TextButton(onClick = { expanded = !expanded }) {
                Text(if (expanded) stringResource(R.string.show_fewer) else stringResource(R.string.show_all_options, state.options.size))
            }
        }
    }
}

/**
 * A slider moves its handle wherever the track is touched, so a sheet full of them would change
 * filters while being scrolled. Each range shows as a row instead, and its slider opens on a tap.
 * The slider moves freely and only refilters when it's let go, so dragging stays smooth.
 */
@Composable
private fun RangeSection(state: RangeState, onRange: (ClosedFloatingPointRange<Double>?) -> Unit) {
    val facet = state.facet
    val bounds = state.bounds.start.toFloat()..state.bounds.endInclusive.toFloat()
    var open by rememberSaveable(facet.key) { mutableStateOf(false) }
    var current by remember(state.selected, state.bounds) {
        mutableStateOf(state.selected.start.toFloat()..state.selected.endInclusive.toFloat())
    }
    val narrowed = state.selected != state.bounds
    Column(Modifier.padding(bottom = if (open) 4.dp else 0.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { open = !open }
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FacetTitle(stringResource(facet.label), Modifier.weight(1f))
            Text(
                text = "${formatValue(current.start.toDouble(), facet)} – ${formatValue(current.endInclusive.toDouble(), facet)}",
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                color = if (narrowed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = stringResource(if (open) R.string.close_range else R.string.adjust_range),
                modifier = Modifier.rotate(if (open) 270f else 90f),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (open) {
            RangeSlider(
                value = current,
                onValueChange = { current = it },
                // The start handle sits where a swipe from the edge means Back, so the slider opts out of that gesture.
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .systemGestureExclusion(),
                valueRange = bounds,
                onValueChangeFinished = {
                    val low = maxOf(state.bounds.start, floor(current.start / facet.step) * facet.step)
                    val high = minOf(state.bounds.endInclusive, ceil(current.endInclusive / facet.step) * facet.step)
                    val wholeRange = low <= state.bounds.start && high >= state.bounds.endInclusive
                    onRange(if (wholeRange) null else low..high)
                },
            )
        }
    }
}

@Composable
private fun FacetTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        modifier = modifier.padding(bottom = 4.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private const val COLLAPSED_OPTIONS = 12

/** "$1,250", "4.5 ft³", "12.75\"", "4.8★", with as many decimals as the slider's step. */
internal fun formatValue(value: Double, facet: RangeFacet): String {
    val decimals = when {
        facet.step >= 1.0 -> 0
        facet.step >= 0.1 -> 1
        else -> 2
    }
    val number = NumberFormat.getNumberInstance(Locale.US).apply {
        minimumFractionDigits = 0
        maximumFractionDigits = decimals
    }.format(value)
    return when (facet.unit) {
        "$" -> "$$number"
        "", "\"", "★" -> "$number${facet.unit}"
        else -> "$number ${facet.unit}"
    }
}
