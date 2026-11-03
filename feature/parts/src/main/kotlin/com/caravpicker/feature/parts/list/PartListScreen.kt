package com.caravpicker.feature.parts.list

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.caravpicker.core.domain.BuildSub
import com.caravpicker.core.domain.PartCategory
import com.caravpicker.core.domain.Product
import com.caravpicker.core.ui.BackButton
import com.caravpicker.core.ui.FilterBar
import com.caravpicker.core.ui.NoMatches
import com.caravpicker.core.ui.PartFilter
import com.caravpicker.core.ui.PartRow
import com.caravpicker.core.ui.FilterSheet
import com.caravpicker.core.ui.facetStates
import com.caravpicker.core.ui.facets
import com.caravpicker.core.ui.formatCount
import com.caravpicker.core.ui.theme.CarAVTheme
import com.caravpicker.core.ui.title
import com.caravpicker.feature.parts.PreviewParts
import com.caravpicker.feature.parts.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartListScreen(
    category: PartCategory,
    uiState: PartListUiState,
    onFilterChange: (PartFilter) -> Unit,
    onOnlyBoxesThatFitChange: (Boolean) -> Unit,
    onPartClick: (Product) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(category.title().uppercase()) },
                navigationIcon = { BackButton(onClick = onBack) },
                actions = {
                    if (uiState is PartListUiState.Loaded) {
                        Text(
                            text = formatCount(uiState.products.size),
                            modifier = Modifier.padding(end = 16.dp),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
            )
        },
    ) { padding ->
        if (uiState is PartListUiState.Loaded) {
            var filtersOpen by rememberSaveable { mutableStateOf(false) }
            val listState = rememberLazyListState()
            // A new filter means a new list, so show it from the top.
            LaunchedEffect(uiState.filter) { listState.scrollToItem(0) }
            val layoutDirection = LocalLayoutDirection.current
            // The filters stay put while the list scrolls under them.
            Column(
                Modifier.padding(
                    start = padding.calculateStartPadding(layoutDirection),
                    top = padding.calculateTopPadding(),
                    end = padding.calculateEndPadding(layoutDirection),
                ),
            ) {
                val buildSub = uiState.buildSub
                if (buildSub != null) {
                    FitsBuildRow(buildSub, uiState.onlyBoxesThatFit, onOnlyBoxesThatFitChange)
                    HorizontalDivider()
                }
                FilterBar(uiState.filter, onFilterChange, onOpenFilters = { filtersOpen = true })
                HorizontalDivider()
                LazyColumn(state = listState, contentPadding = PaddingValues(bottom = padding.calculateBottomPadding())) {
                    if (uiState.products.isEmpty()) item { NoMatches() }
                    items(uiState.products, key = { it.id }) { product ->
                        PartRow(product = product, onClick = { onPartClick(product) })
                        HorizontalDivider()
                    }
                }
            }
            if (filtersOpen) {
                FilterSheet(
                    states = uiState.facets,
                    filter = uiState.filter,
                    shownCount = uiState.products.size,
                    onFilterChange = onFilterChange,
                    onDismiss = { filtersOpen = false },
                )
            }
        }
    }
}

/** Like PCPartPicker's compatibility filter: on by default, so the box list starts with boxes for the build's sub. */
@Composable
private fun FitsBuildRow(sub: BuildSub, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(text = stringResource(R.string.fits_build_title), style = MaterialTheme.typography.titleMedium)
            Text(
                text = stringResource(R.string.fits_build_sub, sub.count, sub.product.name),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Preview
@Composable
private fun PartListScreenPreview() {
    val products = listOf(PreviewParts.subwoofer, PreviewParts.subwoofer.copy(id = "copy"))
    CarAVTheme {
        PartListScreen(
            category = PartCategory.Subwoofer,
            uiState = PartListUiState.Loaded(products, PartFilter(), facetStates(products, PartCategory.Subwoofer.facets(), PartFilter())),
            onFilterChange = {},
            onOnlyBoxesThatFitChange = {},
            onPartClick = {},
            onBack = {},
        )
    }
}
