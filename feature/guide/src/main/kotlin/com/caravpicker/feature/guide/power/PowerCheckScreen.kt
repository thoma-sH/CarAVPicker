package com.caravpicker.feature.guide.power

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caravpicker.core.domain.PowerAdvice
import com.caravpicker.core.domain.PowerVerdict
import com.caravpicker.core.domain.Product
import com.caravpicker.core.ui.BackButton
import com.caravpicker.core.ui.LearnTopic
import com.caravpicker.core.ui.PartImage
import com.caravpicker.core.ui.PriceText
import com.caravpicker.core.ui.ReadMoreLink
import com.caravpicker.core.ui.SectionHeader
import com.caravpicker.core.ui.art.Big3Art
import com.caravpicker.core.ui.summary
import com.caravpicker.core.ui.title
import com.caravpicker.feature.guide.R
import com.caravpicker.feature.guide.color
import com.caravpicker.core.ui.R as UiR

private const val DOWN4SOUND_ALTERNATORS = "https://www.down4soundshop.com/alternators/"
private const val DOWN4SOUND_BATTERIES = "https://www.down4soundshop.com/products/batteries/"
private val alternatorChoices = listOf(100, 130, 160, 200, 250)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PowerCheckScreen(
    uiState: PowerCheckUiState,
    onAlternator: (Int?) -> Unit,
    onToggleKit: (String) -> Unit,
    onOpenPart: (String) -> Unit,
    onLearn: (LearnTopic) -> Unit,
    onDone: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.power_title).uppercase()) },
                navigationIcon = { BackButton(onClick = onBack) },
            )
        },
        bottomBar = {
            Box(
                Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(16.dp),
            ) {
                Button(
                    onClick = onDone,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text(stringResource(R.string.power_done).uppercase(), style = MaterialTheme.typography.titleMedium)
                }
            }
        },
    ) { padding ->
        if (uiState is PowerCheckUiState.Ready) {
            Column(
                Modifier
                    .padding(padding)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = stringResource(R.string.power_intro),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SectionHeader(stringResource(R.string.alternator_question))
                Text(
                    text = stringResource(R.string.alternator_hint),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                AlternatorChoices(uiState.alternatorKnown, uiState.alternatorAmps, onAlternator)
                if (uiState.drawAmps == 0) {
                    Text(
                        text = stringResource(R.string.no_amps_yet),
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    PowerGauge(uiState)
                    Verdict(uiState)
                    Text(
                        text = stringResource(R.string.estimate_note),
                        modifier = Modifier.padding(horizontal = 16.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                uiState.advice.forEach { advice ->
                    when (advice) {
                        PowerAdvice.Big3 -> Big3Card(uiState, onToggleKit, onOpenPart, onLearn)
                        PowerAdvice.Alternator -> AdviceCard(
                            title = stringResource(R.string.advice_alternator),
                            body = stringResource(R.string.advice_alternator_body),
                            linkText = stringResource(R.string.shop_alternators),
                            onLink = { uriHandler.openUri(DOWN4SOUND_ALTERNATORS) },
                        )
                        PowerAdvice.Battery -> AdviceCard(
                            title = stringResource(R.string.advice_battery),
                            body = stringResource(R.string.advice_battery_body),
                            linkText = stringResource(R.string.shop_batteries),
                            onLink = { uriHandler.openUri(DOWN4SOUND_BATTERIES) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun AlternatorChoices(known: Boolean, amps: Int, onSelect: (Int?) -> Unit) {
    Row(
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = !known,
            onClick = { onSelect(null) },
            label = { Text(stringResource(R.string.alternator_not_sure)) },
        )
        alternatorChoices.forEach { value ->
            val label = if (value == alternatorChoices.last()) R.string.alternator_amps_plus else R.string.alternator_amps
            FilterChip(
                selected = known && amps == value,
                onClick = { onSelect(value) },
                label = { Text(stringResource(label, value)) },
            )
        }
    }
}

@Composable
private fun PowerGauge(state: PowerCheckUiState.Ready) {
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    val fill = state.verdict.color()
    val mark = MaterialTheme.colorScheme.onSurface
    val scale = maxOf(state.drawAmps, state.alternatorAmps) * 1.15f
    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(28.dp),
        ) {
            val radius = CornerRadius(4.dp.toPx())
            drawRoundRect(track, cornerRadius = radius)
            drawRoundRect(fill, size = Size(size.width * state.drawAmps / scale, size.height), cornerRadius = radius)
            val half = size.width * state.alternatorAmps / 2f / scale
            val full = size.width * state.alternatorAmps / scale
            drawLine(mark.copy(alpha = 0.4f), Offset(half, 0f), Offset(half, size.height), strokeWidth = 2.dp.toPx())
            drawLine(mark, Offset(full, 0f), Offset(full, size.height), strokeWidth = 3.dp.toPx())
        }
        Row(Modifier.padding(top = 6.dp)) {
            Text(
                text = stringResource(R.string.gauge_draw, state.drawAmps),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                color = fill,
            )
            Text(
                text = stringResource(
                    if (state.alternatorKnown) R.string.gauge_alternator else R.string.gauge_alternator_guess,
                    state.alternatorAmps,
                ),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Verdict(state: PowerCheckUiState.Ready) {
    val (title, body) = when (state.verdict) {
        PowerVerdict.Fine -> R.string.verdict_fine to R.string.verdict_fine_body
        PowerVerdict.Tight -> R.string.verdict_tight to R.string.verdict_tight_body
        PowerVerdict.OverAlternator -> R.string.verdict_over to R.string.verdict_over_body
    }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            text = stringResource(title).uppercase(),
            style = MaterialTheme.typography.titleLarge,
            color = state.verdict.color(),
        )
        Text(
            text = stringResource(body, state.drawAmps, state.alternatorAmps),
            modifier = Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun Big3Card(
    state: PowerCheckUiState.Ready,
    onToggleKit: (String) -> Unit,
    onOpenPart: (String) -> Unit,
    onLearn: (LearnTopic) -> Unit,
) {
    AdviceCard(
        title = stringResource(R.string.advice_big3),
        body = stringResource(R.string.advice_big3_body),
        badge = stringResource(R.string.advice_big3_strong).takeIf { state.verdict != PowerVerdict.Fine },
    ) {
        Big3Art(
            Modifier
                .padding(top = 12.dp)
                .fillMaxWidth()
                .height(170.dp),
        )
        listOf(R.string.big3_cable_1, R.string.big3_cable_2, R.string.big3_cable_3).forEachIndexed { index, cable ->
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = (index + 1).toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(stringResource(cable), style = MaterialTheme.typography.bodyMedium)
            }
        }
        ReadMoreLink(
            text = LearnTopic.Big3.title(),
            onClick = { onLearn(LearnTopic.Big3) },
            modifier = Modifier.padding(top = 4.dp),
        )
        Text(
            text = stringResource(R.string.big3_kits).uppercase(),
            modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        state.big3Kits.forEach { kit ->
            KitRow(
                kit = kit,
                added = kit.id == state.big3KitId,
                onToggle = { onToggleKit(kit.id) },
                onInfo = { onOpenPart(kit.id) },
            )
        }
    }
}

@Composable
private fun KitRow(kit: Product, added: Boolean, onToggle: () -> Unit, onInfo: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onInfo)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PartImage(kit, Modifier.size(48.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(kit.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = kit.specs.summary(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            PriceText(kit.priceCents, style = MaterialTheme.typography.titleSmall)
        }
        Spacer(Modifier.width(8.dp))
        if (added) {
            Button(onClick = onToggle, shape = MaterialTheme.shapes.small) { Text(stringResource(R.string.added_kit)) }
        } else {
            OutlinedButton(onClick = onToggle, shape = MaterialTheme.shapes.small) { Text(stringResource(R.string.add_kit)) }
        }
    }
}

@Composable
private fun AdviceCard(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    badge: String? = null,
    linkText: String? = null,
    onLink: () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit = {},
) {
    Column(
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title.uppercase(),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 1.sp),
            )
            if (badge != null) {
                Text(badge.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        }
        Text(
            text = body,
            modifier = Modifier.padding(top = 6.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        content()
        if (linkText != null) {
            TextButton(onClick = onLink, modifier = Modifier.padding(top = 4.dp)) {
                Text(linkText)
                Spacer(Modifier.width(6.dp))
                Icon(painterResource(UiR.drawable.ic_open_in_new), contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
    }
}
