package com.caravpicker.feature.parts.categories

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import com.caravpicker.core.ui.CategorySection
import com.caravpicker.core.ui.LearnTopic
import com.caravpicker.core.ui.SectionHeader
import com.caravpicker.core.ui.formatCount
import com.caravpicker.core.ui.formatPrice
import com.caravpicker.core.ui.iconRes
import com.caravpicker.core.ui.section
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
    onBuildClick: () -> Unit,
    onLearnClick: () -> Unit,
    onHowWePickClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = { TopAppBar(title = { Text(stringResource(R.string.home_title)) }) },
    ) { padding ->
        if (uiState is CategoriesUiState.Loaded) {
            val updatedOn = remember(uiState.updatedOn) {
                uiState.updatedOn.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
            }
            LazyColumn(contentPadding = padding) {
                item {
                    SectionHeader(stringResource(R.string.home_build_section))
                    CategoryRow(
                        icon = null,
                        title = stringResource(R.string.home_build),
                        trailing = if (uiState.buildParts == 0) {
                            stringResource(R.string.home_build_empty)
                        } else {
                            pluralStringResource(
                                R.plurals.home_build_summary,
                                uiState.buildParts,
                                uiState.buildParts,
                                formatPrice(uiState.buildTotalCents),
                            )
                        },
                        onClick = onBuildClick,
                    )
                    HorizontalDivider()
                }
                for (section in CategorySection.entries) {
                    item { SectionHeader(section.title()) }
                    items(PartCategory.entries.filter { it.section() == section }) { category ->
                        val count = uiState.partCounts[category] ?: 0
                        CategoryRow(
                            icon = category.iconRes(),
                            title = category.title(),
                            trailing = pluralStringResource(R.plurals.part_count, count, formatCount(count)),
                            onClick = { onCategoryClick(category) },
                        )
                        HorizontalDivider()
                    }
                }
                item {
                    SectionHeader(stringResource(R.string.home_learn))
                    CategoryRow(
                        icon = null,
                        title = stringResource(R.string.home_short_course),
                        trailing = pluralStringResource(R.plurals.home_read_count, LearnTopic.entries.size, LearnTopic.entries.size),
                        onClick = onLearnClick,
                    )
                    HorizontalDivider()
                    CategoryRow(
                        icon = null,
                        title = LearnTopic.HowWePick.title(),
                        trailing = stringResource(R.string.home_quick_read),
                        onClick = onHowWePickClick,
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
private fun CategoryRow(@DrawableRes icon: Int?, title: String, trailing: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 60.dp)
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Image(painter = painterResource(icon), contentDescription = null, modifier = Modifier.size(36.dp))
            Spacer(Modifier.width(16.dp))
        }
        Text(
            text = title.uppercase(),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 1.sp),
        )
        Text(
            text = trailing,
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
            onBuildClick = {},
            onLearnClick = {},
            onHowWePickClick = {},
        )
    }
}
