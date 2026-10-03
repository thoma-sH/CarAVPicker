package com.caravpicker.feature.parts.categories

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caravpicker.core.domain.PartCategory
import com.caravpicker.core.ui.iconRes
import com.caravpicker.core.ui.theme.CarAVTheme
import com.caravpicker.core.ui.title
import com.caravpicker.feature.parts.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import com.caravpicker.core.ui.R as UiR

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(
    uiState: CategoriesUiState,
    onCategoryClick: (PartCategory) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = { TopAppBar(title = { Text(stringResource(R.string.parts_title)) }) },
    ) { padding ->
        if (uiState is CategoriesUiState.Loaded) {
            val updatedOn = remember(uiState.updatedOn) {
                uiState.updatedOn.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
            }
            LazyColumn(contentPadding = padding) {
                items(PartCategory.entries) { category ->
                    CategoryRow(
                        icon = category.iconRes(),
                        title = category.title(),
                        partCount = uiState.partCounts[category] ?: 0,
                        onClick = { onCategoryClick(category) },
                    )
                    HorizontalDivider()
                }
                item {
                    Text(
                        text = stringResource(R.string.prices_as_of, updatedOn),
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryRow(@DrawableRes icon: Int, title: String, partCount: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painter = painterResource(icon), contentDescription = null, modifier = Modifier.size(36.dp))
        Spacer(Modifier.width(16.dp))
        Text(
            text = title.uppercase(),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 1.sp),
        )
        Text(
            text = pluralStringResource(R.plurals.part_count, partCount, partCount),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Icon(
            painter = painterResource(UiR.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview
@Composable
private fun CategoriesScreenPreview() {
    CarAVTheme {
        CategoriesScreen(
            uiState = CategoriesUiState.Loaded(
                partCounts = PartCategory.entries.associateWith { 5 },
                updatedOn = LocalDate.of(2026, 10, 2),
            ),
            onCategoryClick = {},
        )
    }
}
