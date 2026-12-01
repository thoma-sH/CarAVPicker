package com.caravpicker.feature.build

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import com.caravpicker.core.domain.NoteLevel
import com.caravpicker.core.domain.PartCategory
import com.caravpicker.core.domain.StoreOrder
import com.caravpicker.core.domain.soldByTheFoot
import com.caravpicker.core.ui.BackButton
import com.caravpicker.core.ui.PartImage
import com.caravpicker.core.ui.PriceText
import com.caravpicker.core.ui.SectionHeader
import com.caravpicker.core.ui.formatPrice
import com.caravpicker.core.ui.iconRes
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
    onOrderedChange: (productIds: List<String>, isOrdered: Boolean) -> Unit,
    onChooseParts: (PartCategory) -> Unit,
    onPartClick: (productId: String) -> Unit,
    onOpenVehicle: () -> Unit,
    onOpenDiagram: () -> Unit,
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
        val emptyCategories = PartCategory.entries.filter { byCategory[it] == null }
        LazyColumn(contentPadding = padding) {
            item { BuildSummary(uiState) }
            item {
                HorizontalDivider()
                LinkRow(
                    label = stringResource(R.string.build_vehicle),
                    value = uiState.vehicle?.name ?: stringResource(R.string.build_vehicle_not_set),
                    onClick = onOpenVehicle,
                )
                HorizontalDivider()
                if (uiState.lines.isNotEmpty()) {
                    LinkRow(
                        label = stringResource(R.string.build_diagram),
                        value = stringResource(R.string.build_diagram_value),
                        onClick = onOpenDiagram,
                    )
                    HorizontalDivider()
                }
            }

            if (uiState.lines.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.build_check)) }
                if (uiState.notes.none { it.level == NoteLevel.Problem || it.level == NoteLevel.Warning }) {
                    item { NoteRow(NoteLevel.Good, stringResource(R.string.note_no_problems)) }
                }
                items(uiState.notes) { note ->
                    NoteRow(note.level, noteText(note))
                }
            }

            for (category in PartCategory.entries) {
                val lines = byCategory[category] ?: continue
                item(key = category.name) { SectionHeader(category.title()) }
                items(lines, key = { it.product.id }) { line ->
                    BuildPartRow(
                        line = line,
                        onClick = { onPartClick(line.product.id) },
                        onQuantityChange = { onQuantityChange(line.product.id, it) },
                    )
                    HorizontalDivider()
                }
                item(key = "more-${category.name}") {
                    AddAnotherRow(onClick = { onChooseParts(category) })
                    HorizontalDivider()
                }
            }

            item { SectionHeader(stringResource(if (uiState.lines.isEmpty()) R.string.build_start else R.string.build_add_parts)) }
            items(emptyCategories, key = { "add-${it.name}" }) { category ->
                ChooseRow(category, onClick = { onChooseParts(category) })
                HorizontalDivider()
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
                    StoreOrderBlock(order, onOpen = { openStoreLink(context, it) }, onOrderedChange = onOrderedChange)
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun BuildSummary(state: BuildUiState.Loaded) {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp)) {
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
        val ordered = state.orderedCount
        if (ordered > 0) {
            Text(
                text = if (ordered == parts) {
                    stringResource(R.string.build_all_ordered)
                } else {
                    stringResource(R.string.build_ordered_summary, ordered, parts) + " · " +
                        stringResource(R.string.build_left_to_buy, formatPrice(state.leftToBuyCents))
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }
    }
}

/** A label on the left, its value and a chevron on the right, like a settings row. */
@Composable
private fun LinkRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label.uppercase(),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 1.sp),
        )
        Text(
            text = value,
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

/** One finding of the build check, marked red for a problem, amber for a warning and green when it checks out. */
@Composable
private fun NoteRow(level: NoteLevel, text: String) {
    val (icon, tint) = when (level) {
        NoteLevel.Problem -> UiR.drawable.ic_warning to MaterialTheme.colorScheme.error
        NoteLevel.Warning -> UiR.drawable.ic_warning to MaterialTheme.colorScheme.primary
        NoteLevel.Tip -> UiR.drawable.ic_info to MaterialTheme.colorScheme.onSurfaceVariant
        NoteLevel.Good -> UiR.drawable.ic_check to MaterialTheme.colorScheme.tertiary
    }
    Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 6.dp)) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(18.dp),
            tint = tint,
        )
        Spacer(Modifier.width(12.dp))
        Text(text = text, style = MaterialTheme.typography.bodyMedium)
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
        PartImage(product, Modifier.size(48.dp), thumbnail = true)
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                PriceText(line.totalCents)
                if (line.ordered) {
                    Icon(
                        painter = painterResource(UiR.drawable.ic_check),
                        contentDescription = null,
                        modifier = Modifier
                            .padding(start = 10.dp, end = 4.dp)
                            .size(14.dp),
                        tint = MaterialTheme.colorScheme.tertiary,
                    )
                    Text(
                        text = stringResource(R.string.build_ordered),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
        }
        QuantityStepper(line.quantity, feet = line.product.specs.soldByTheFoot, onQuantityChange = onQuantityChange)
    }
}

/** At one, the minus turns into a cross, since the next tap takes the part out. Wire counts in [feet]. */
@Composable
private fun QuantityStepper(quantity: Int, feet: Boolean, onQuantityChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onQuantityChange(quantity - 1) }) {
            Icon(
                painter = painterResource(if (quantity == 1) UiR.drawable.ic_close else UiR.drawable.ic_remove),
                contentDescription = stringResource(if (quantity == 1) R.string.build_remove else R.string.build_fewer),
            )
        }
        Text(
            text = if (feet) stringResource(R.string.build_feet, quantity) else quantity.toString(),
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
        )
        IconButton(onClick = { onQuantityChange(quantity + 1) }) {
            Icon(painter = painterResource(UiR.drawable.ic_add), contentDescription = stringResource(R.string.build_more))
        }
    }
}

@Composable
private fun AddAnotherRow(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(UiR.drawable.ic_add),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.build_add_another),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/** A category the build has nothing from yet, with its icon, like the home screen's rows. */
@Composable
private fun ChooseRow(category: PartCategory, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painter = painterResource(category.iconRes()), contentDescription = null, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(16.dp))
        Text(
            text = category.title().uppercase(),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 1.sp),
        )
        Text(
            text = stringResource(R.string.build_choose),
            style = MaterialTheme.typography.bodyMedium,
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
 * already in the cart; the others get a link per part. Each part has a box to check off once
 * it's ordered, so the build keeps track of what's left to buy.
 */
@Composable
private fun StoreOrderBlock(
    order: StoreOrder,
    onOpen: (String) -> Unit,
    onOrderedChange: (productIds: List<String>, isOrdered: Boolean) -> Unit,
) {
    val store = order.store
    Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)) {
        Row(Modifier.padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = store.displayName.uppercase(),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 1.sp),
            )
            PriceText(order.totalCents)
        }
        val checkoutUrl = order.checkoutUrl
        val note = when {
            checkoutUrl != null -> pluralStringResource(R.plurals.build_checkout_note, order.lines.size, order.lines.size, store.displayName)
            // Some stores have cart links, but not for parts that need a choice like a color first.
            order.lines.any { store.addToCartUrl(it.product, it.quantity) != null } ->
                stringResource(R.string.build_one_per_link, store.displayName)
            else -> stringResource(R.string.build_page_only, store.displayName)
        }
        Text(
            text = note,
            modifier = Modifier.padding(top = 4.dp, end = 8.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (checkoutUrl != null) {
            Button(
                onClick = { onOpen(checkoutUrl) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, end = 8.dp),
            ) {
                Text(stringResource(R.string.build_check_out_at, store.displayName))
            }
        }
        order.lines.forEach { line ->
            val cartUrl = store.addToCartUrl(line.product, line.quantity)
            // The checkbox has its own padding, so the row shifts left to line the box up with the text above.
            Row(modifier = Modifier.offset(x = (-12).dp), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = line.ordered,
                    onCheckedChange = { onOrderedChange(listOf(line.product.id), it) },
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = line.product.model,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(if (line.ordered) R.string.build_ordered else R.string.build_not_ordered),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (line.ordered) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (checkoutUrl == null) {
                    TextButton(onClick = { onOpen(cartUrl ?: line.product.sourceUrl) }) {
                        Text(stringResource(if (cartUrl != null) R.string.build_add_to_cart else R.string.build_open_page))
                    }
                }
            }
        }
        if (order.lines.size > 1 && order.lines.any { !it.ordered }) {
            TextButton(
                onClick = { onOrderedChange(order.lines.map { it.product.id }, true) },
                modifier = Modifier.offset(x = (-12).dp),
            ) {
                Text(stringResource(R.string.build_mark_all_ordered))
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
            onOrderedChange = { _, _ -> },
            onChooseParts = {},
            onPartClick = {},
            onOpenVehicle = {},
            onOpenDiagram = {},
            onBack = {},
        )
    }
}
