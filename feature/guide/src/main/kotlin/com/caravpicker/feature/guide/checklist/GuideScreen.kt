package com.caravpicker.feature.guide.checklist

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caravpicker.core.domain.BuildStep
import com.caravpicker.core.domain.Fit
import com.caravpicker.core.domain.Match
import com.caravpicker.core.domain.PowerSource
import com.caravpicker.core.domain.PowerVerdict
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.SpeakerKind
import com.caravpicker.core.domain.SystemGoal
import com.caravpicker.core.ui.AssistantBubble
import com.caravpicker.core.ui.BackButton
import com.caravpicker.core.ui.Eyebrow
import com.caravpicker.core.ui.FitBadge
import com.caravpicker.core.ui.LearnTopic
import com.caravpicker.core.ui.PartImage
import com.caravpicker.core.ui.PriceText
import com.caravpicker.core.ui.ReadMoreLink
import com.caravpicker.core.ui.formatPrice
import com.caravpicker.core.ui.title
import com.caravpicker.feature.guide.R
import com.caravpicker.feature.guide.color
import com.caravpicker.feature.guide.learnTopic
import com.caravpicker.feature.guide.planTitle
import com.caravpicker.feature.guide.text
import com.caravpicker.feature.guide.title
import com.caravpicker.feature.guide.why
import com.caravpicker.core.ui.R as UiR

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuideScreen(
    uiState: GuideUiState,
    onStepClick: (BuildStep) -> Unit,
    onChangePlan: () -> Unit,
    onLearn: (LearnTopic) -> Unit,
    onStartOver: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.guide_title).uppercase()) },
                navigationIcon = { BackButton(onClick = onBack) },
                actions = {
                    if (uiState is GuideUiState.Ready) {
                        TextButton(onClick = onStartOver) { Text(stringResource(R.string.start_over)) }
                    }
                },
            )
        },
        bottomBar = {
            if (uiState is GuideUiState.Ready) TotalBar(uiState.totalCents)
        },
    ) { padding ->
        when (uiState) {
            GuideUiState.Loading -> Unit
            GuideUiState.NoBuild -> Column(Modifier.padding(padding).padding(16.dp)) {
                Text(stringResource(R.string.no_build), style = MaterialTheme.typography.bodyLarge)
                Button(onClick = onStartOver, modifier = Modifier.padding(top = 16.dp)) {
                    Text(stringResource(R.string.start_a_build))
                }
            }
            is GuideUiState.Ready -> LazyColumn(contentPadding = padding) {
                item {
                    val topic = uiState.nextStep?.learnTopic()
                    AssistantBubble(
                        title = assistantTitle(uiState),
                        message = assistantMessage(uiState),
                        footer = topic?.let { { ReadMoreLink(it.title(), onClick = { onLearn(it) }) } },
                    )
                }
                if (uiState.goal != SystemGoal.AddBass) {
                    item { PlanRow(uiState.speakerKind, uiState.powerSource, onChangePlan) }
                }
                itemsIndexed(uiState.steps, key = { _, row -> row.step }) { index, row ->
                    val isPowerCheck = row.step == BuildStep.PowerCheck
                    StepItem(
                        row = row,
                        isLast = index == uiState.steps.lastIndex,
                        power = uiState.power.takeIf { isPowerCheck },
                        big3Kit = uiState.big3Kit.takeIf { isPowerCheck },
                        onClick = { onStepClick(row.step) },
                    )
                }
                if (uiState.goal == SystemGoal.AddBass) {
                    item { InfoNote(stringResource(R.string.factory_radio_note)) }
                }
            }
        }
    }
}

@Composable
private fun assistantTitle(state: GuideUiState.Ready): String {
    val next = state.nextStep ?: return stringResource(R.string.assistant_done_title)
    val name = next.title().uppercase()
    return if (state.started) {
        stringResource(R.string.assistant_next, name)
    } else {
        stringResource(R.string.assistant_first, name)
    }
}

@Composable
private fun assistantMessage(state: GuideUiState.Ready): String {
    state.nextStep?.let { return it.why(state.powerSource) }
    val total = formatPrice(state.totalCents)
    return when {
        state.hasProblems -> stringResource(R.string.assistant_done_warn, total)
        state.power?.verdict == PowerVerdict.OverAlternator -> stringResource(R.string.assistant_done_power_over, total)
        state.power?.verdict == PowerVerdict.Tight -> stringResource(R.string.assistant_done_power_tight, total)
        else -> stringResource(R.string.assistant_done_ok, total)
    }
}

@Composable
private fun StepItem(row: StepRow, isLast: Boolean, power: PowerSummary?, big3Kit: Product?, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
    ) {
        Column(
            modifier = Modifier
                .width(32.dp)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(10.dp))
            StepNumber(row.number, row.status)
            if (!isLast) {
                Box(
                    Modifier
                        .padding(top = 4.dp)
                        .width(2.dp)
                        .weight(1f)
                        .background(MaterialTheme.colorScheme.outline),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(top = 12.dp, bottom = 20.dp)
                .alpha(if (row.status == StepStatus.Upcoming) 0.45f else 1f),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = row.step.title().uppercase(),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 1.sp),
                )
                StatusLabel(row)
            }
            row.product?.let { PickedPart(it, row.quantity, row.match) }
            power?.let {
                Text(
                    text = stringResource(R.string.power_step_summary, it.drawAmps, it.alternatorAmps),
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = it.verdict.color(),
                )
            }
            big3Kit?.let {
                Text(
                    text = stringResource(R.string.big3_kit_in_build, it.name),
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** The walkthrough's answers in a line, with a way back in to change them. */
@Composable
private fun PlanRow(kind: SpeakerKind?, power: PowerSource?, onChange: () -> Unit) {
    Row(
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
            .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Eyebrow(stringResource(R.string.your_plan), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = if (kind != null && power != null) planTitle(kind, power) else stringResource(R.string.no_plan),
                modifier = Modifier.padding(top = 2.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        TextButton(onClick = onChange) {
            Text(stringResource(if (kind != null) R.string.change_plan else R.string.make_a_plan))
        }
    }
}

@Composable
private fun StatusLabel(row: StepRow) {
    val label = when {
        row.status == StepStatus.Next && row.step == BuildStep.PowerCheck -> R.string.check_this_next
        row.status == StepStatus.Next -> R.string.pick_this_next
        row.status == StepStatus.Skipped -> R.string.skipped
        row.optional && row.product == null -> R.string.optional
        else -> return
    }
    Text(
        text = stringResource(label).uppercase(),
        style = MaterialTheme.typography.labelLarge,
        color = if (row.status == StepStatus.Next) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
    )
}

@Composable
private fun StepNumber(number: Int, status: StepStatus) {
    val colors = MaterialTheme.colorScheme
    val ring = when (status) {
        StepStatus.Done -> Modifier.background(colors.primary, CircleShape)
        StepStatus.Next -> Modifier.border(2.dp, colors.primary, CircleShape)
        else -> Modifier.border(1.dp, colors.outline, CircleShape)
    }
    Box(modifier = Modifier.size(28.dp).then(ring), contentAlignment = Alignment.Center) {
        if (status == StepStatus.Done) {
            Icon(
                painter = painterResource(UiR.drawable.ic_check),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = colors.onPrimary,
            )
        } else {
            Text(
                text = number.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = if (status == StepStatus.Next) colors.primary else colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PickedPart(product: Product, quantity: Int, match: Match?) {
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        PartImage(product, Modifier.size(48.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = if (quantity > 1) stringResource(R.string.quantity_name, quantity, product.name) else product.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                match?.let {
                    FitBadge(it.fit)
                    Spacer(Modifier.width(8.dp))
                }
                PriceText(product.priceCents * quantity, style = MaterialTheme.typography.titleSmall)
            }
            if (match != null && (match.fit == Fit.Poor || match.fit == Fit.NoFit)) {
                Text(
                    text = match.note.text(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun InfoNote(text: String) {
    Row(
        modifier = Modifier
            .padding(16.dp)
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small)
            .padding(12.dp),
    ) {
        Icon(
            painter = painterResource(UiR.drawable.ic_info),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun TotalBar(totalCents: Int) {
    Column(
        Modifier
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        HorizontalDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.total_so_far).uppercase(),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PriceText(totalCents, style = MaterialTheme.typography.titleLarge)
        }
    }
}
