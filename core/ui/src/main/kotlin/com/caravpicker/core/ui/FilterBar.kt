package com.caravpicker.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.caravpicker.core.ui.theme.CarAVTheme

/** A search field over size and brand chips. Chip rows with a single value are left out. */
@Composable
fun FilterBar(
    filter: PartFilter,
    options: FilterOptions,
    onFilterChange: (PartFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.padding(bottom = 4.dp)) {
        SearchField(filter.query, onQueryChange = { onFilterChange(filter.copy(query = it)) })
        if (options.sizes.size > 1) {
            ChipRow(options.sizes, filter.size, onSelect = { onFilterChange(filter.copy(size = it)) })
        }
        if (options.brands.size > 1) {
            ChipRow(options.brands, filter.brand, onSelect = { onFilterChange(filter.copy(brand = it)) })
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

/** Tapping the selected chip again clears it. */
@Composable
private fun ChipRow(values: List<String>, selected: String?, onSelect: (String?) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(values) { value ->
            FilterChip(
                selected = value == selected,
                onClick = { onSelect(value.takeUnless { it == selected }) },
                label = { Text(value) },
            )
        }
    }
}

@Preview
@Composable
private fun FilterBarPreview() {
    CarAVTheme {
        FilterBar(
            filter = PartFilter(size = "12\""),
            options = FilterOptions(sizes = listOf("8\"", "10\"", "12\"", "15\""), brands = listOf("DS18", "Skar Audio", "Sundown Audio")),
            onFilterChange = {},
        )
    }
}
