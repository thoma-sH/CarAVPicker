package com.caravpicker.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.caravpicker.core.ui.theme.CarAVTheme

/** A search field, then the sort order and a button that opens every other filter in a sheet. */
@Composable
fun FilterBar(
    filter: PartFilter,
    onFilterChange: (PartFilter) -> Unit,
    onOpenFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.padding(bottom = 4.dp)) {
        SearchField(filter.query, onQueryChange = { onFilterChange(filter.copy(query = it)) })
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SortButton(filter.sort, onSortChange = { onFilterChange(filter.copy(sort = it)) })
            Spacer(Modifier.weight(1f))
            // Clearing lives in the sheet, which keeps this row short enough for the sort label.
            FilledTonalButton(onClick = onOpenFilters) {
                Icon(painterResource(R.drawable.ic_filter), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (filter.facetCount == 0) stringResource(R.string.filters) else stringResource(R.string.filters_count, filter.facetCount),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun NoMatches(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.no_matches),
        modifier = modifier.padding(horizontal = 16.dp, vertical = 24.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    // The field keeps its own text so typing never waits on the list to refilter.
    var text by rememberSaveable { mutableStateOf(query) }
    val focusManager = LocalFocusManager.current
    OutlinedTextField(
        value = text,
        onValueChange = {
            text = it
            onQueryChange(it)
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        placeholder = { Text(stringResource(R.string.search_parts)) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
        trailingIcon = {
            if (text.isNotEmpty()) {
                IconButton(
                    onClick = {
                        text = ""
                        onQueryChange("")
                    },
                ) {
                    Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.clear_search))
                }
            }
        },
        singleLine = true,
        shape = MaterialTheme.shapes.small,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
    )
}

@Composable
private fun SortButton(sort: PartSort, onSortChange: (PartSort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.padding(start = 4.dp)) {
        TextButton(onClick = { open = true }) {
            Text(stringResource(R.string.sort_by, sort.label()))
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                modifier = Modifier.size(18.dp).rotate(90f),
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            PartSort.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label()) },
                    onClick = {
                        open = false
                        onSortChange(option)
                    },
                    trailingIcon = {
                        if (option == sort) Icon(painterResource(R.drawable.ic_check), contentDescription = null)
                    },
                )
            }
        }
    }
}

@Composable
fun PartSort.label(): String = stringResource(
    when (this) {
        PartSort.PriceLow -> R.string.sort_price_low
        PartSort.PriceHigh -> R.string.sort_price_high
        PartSort.TopRated -> R.string.sort_top_rated
        PartSort.MostReviewed -> R.string.sort_most_reviewed
        PartSort.Name -> R.string.sort_name
    },
)

@Preview
@Composable
private fun FilterBarPreview() {
    CarAVTheme {
        FilterBar(
            filter = PartFilter(choices = mapOf("size" to setOf("12\""))),
            onFilterChange = {},
            onOpenFilters = {},
        )
    }
}
