package com.caravpicker.feature.build

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caravpicker.core.domain.BuildLine
import com.caravpicker.core.domain.PartCategory
import com.caravpicker.core.domain.StoreOrder
import com.caravpicker.core.ui.BackButton
import com.caravpicker.core.ui.PartImage
import com.caravpicker.core.ui.PriceText
import com.caravpicker.core.ui.SectionHeader
import com.caravpicker.core.ui.openStoreLink
import com.caravpicker.core.ui.summary
import com.caravpicker.core.ui.theme.CarAVTheme
import com.caravpicker.core.ui.title
import com.caravpicker.core.ui.R as UiR

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuildScreen(
    uiState: BuildUiState,
    onQuantityChange: (productId: String, quantity: Int) -> Unit,
    onChooseParts: (PartCategory) -> Unit,
    onPartClick: (productId: String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.build_title).uppercase()) },
                navigationIcon = { BackButton(onClick = onBack) },
            )
        },
    ) { padding ->
        if (uiState !is BuildUiState.Loaded) return@Scaffold
        val context = LocalContext.current
        val byCategory = uiState.lines.groupBy { it.product.category }
        LazyColumn(contentPadding = padding) {
            item { BuildSummary(uiState) }
            for (category in PartCategory.entries) {
                item(key = category.name) { SectionHeader(category.title()) }
                items(byCategory[category].orEmpty(), key = { it.product.id }) { line ->
                    BuildPartRow(
                        line = line,
                        onClick = { onPartClick(line.product.id) },
                        onQuantityChange = { onQuantityChange(line.product.id, it) },
                    )
                    HorizontalDivider()
                }
                item(key = "choose-${category.name}") {
                    ChooseRow(onClick = { onChooseParts(category) })
                    HorizontalDivider()
                }
            }
            if (uiState.lines.isNotEmpty()) {
                item {
                    SectionHeader(stringResource(R.string.build_buy))
                    Text(
                        text = stringResource(R.string.build_buy_note),
                        modifier = Modifier.padding(horizontal = 16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(uiState.orders, key = { it.store.name }) { order ->
                    StoreOrderBlock(order, onOpen = { openStoreLink(context, it) })
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun BuildSummary(state: BuildUiState.Loaded) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        PriceText(state.totalCents, style = MaterialTheme.typography.headlineMedium)
        val parts = state.lines.size
        val stores = state.orders.size
        Text(
            text = if (parts == 0) {
                stringResource(R.string.build_empty)
            } else {
                pluralStringResource(R.plurals.build_parts, parts, parts) + " " +
                    pluralStringResource(R.plurals.build_from_stores, stores, stores)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun BuildPartRow(line: BuildLine, onClick: () -> Unit, onQuantityChange: (Int) -> Unit) {
    val product = line.product
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PartImage(product, Modifier.size(48.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = product.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = product.specs.summary(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            PriceText(line.totalCents)
        }
        QuantityStepper(line.quantity, onQuantityChange)
    }
}

/** At one, the minus turns into a cross, since the next tap takes the part out. */
@Composable
private fun QuantityStepper(quantity: Int, onQuantityChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onQuantityChange(quantity - 1) }) {
            Icon(
                painter = painterResource(if (quantity == 1) UiR.drawable.ic_close else UiR.drawable.ic_remove),
                contentDescription = stringResource(if (quantity == 1) R.string.build_remove else R.string.build_fewer),
            )
        }
        Text(
            text = quantity.toString(),
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
        )
        IconButton(onClick = { onQuantityChange(quantity + 1) }) {
            Icon(painter = painterResource(UiR.drawable.ic_add), contentDescription = stringResource(R.string.build_more))
        }
    }
}

@Composable
private fun ChooseRow(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(UiR.drawable.ic_add),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = stringResource(R.string.build_choose),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Icon(
            painter = painterResource(UiR.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * One store's parts. A Shopify store gets one button that opens its checkout with every part
 * already in the cart; the others get a link per part.
 */
@Composable
private fun StoreOrderBlock(order: StoreOrder, onOpen: (String) -> Unit) {
    val store = order.store
    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = store.displayName.uppercase(),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 1.sp),
            )
            PriceText(order.totalCents)
        }
        val checkoutUrl = order.checkoutUrl
        if (checkoutUrl != null) {
            Text(
                text = pluralStringResource(R.plurals.build_checkout_note, order.lines.size, order.lines.size, store.displayName),
                modifier = Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = { onOpen(checkoutUrl) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            ) {
                Text(stringResource(R.string.build_check_out_at, store.displayName))
            }
            return@Column
        }
        Text(
            text = stringResource(if (store.hasCartLinks) R.string.build_one_per_link else R.string.build_page_only, store.displayName),
            modifier = Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        order.lines.forEach { line ->
            val cartUrl = store.addToCartUrl(line.product, line.quantity)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = line.product.model,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                TextButton(onClick = { onOpen(cartUrl ?: line.product.sourceUrl) }) {
                    Text(stringResource(if (cartUrl != null) R.string.build_add_to_cart else R.string.build_open_page))
                }
            }
        }
    }
}

@Preview
@Composable
private fun EmptyBuildPreview() {
    CarAVTheme {
        BuildScreen(
            uiState = BuildUiState.Loaded(emptyList()),
            onQuantityChange = { _, _ -> },
            onChooseParts = {},
            onPartClick = {},
            onBack = {},
        )
    }
}
