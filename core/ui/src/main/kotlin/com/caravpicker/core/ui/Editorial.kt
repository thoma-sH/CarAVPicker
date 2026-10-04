package com.caravpicker.core.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// The building blocks of the teaching pages: a magazine layout on the amp-rack theme.

/** Small spaced caps that sit above a headline, like "STEP 1 OF 2 · SPEAKERS". */
@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 2.sp),
        color = color,
    )
}

@Composable
fun Display(text: String, modifier: Modifier = Modifier) {
    Text(text = text, modifier = modifier, style = MaterialTheme.typography.displaySmall)
}

/** The opening paragraph, a size up from body text. */
@Composable
fun Lead(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp, lineHeight = 28.sp),
    )
}

@Composable
fun BodyText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** "Good for" next to "The catch", split by a thin rule. */
@Composable
fun TradeOffs(goodFor: List<String>, theCatch: List<String>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        TradeOffColumn(stringResource(R.string.good_for), goodFor, MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
        Box(
            Modifier
                .padding(horizontal = 16.dp)
                .width(1.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.outline),
        )
        TradeOffColumn(stringResource(R.string.the_catch), theCatch, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
    }
}

@Composable
private fun TradeOffColumn(title: String, items: List<String>, accent: Color, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Eyebrow(title, color = accent)
        items.forEach { item ->
            Row {
                Box(
                    Modifier
                        .padding(top = 9.dp, end = 10.dp)
                        .size(width = 8.dp, height = 2.dp)
                        .background(accent),
                )
                Text(item, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** "The short version": the points worth remembering, behind an amber rule. */
@Composable
fun Takeaway(points: List<String>, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .height(IntrinsicSize.Min),
    ) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Eyebrow(stringResource(R.string.the_short_version))
            points.forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
        }
    }
}

/** A flat frame for a drawing, so every illustration sits on the same ground. */
@Composable
fun ArtPanel(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.large),
        content = content,
    )
}

/**
 * A large selectable card. The border and fill ease in when it's picked, and [tag] marks the
 * option that suits the shopper.
 */
@Composable
fun ChoiceCard(
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tag: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val border by animateColorAsState(if (selected) colors.primary else colors.outline, label = "border")
    val fill by animateColorAsState(
        if (selected) colors.primary.copy(alpha = 0.08f).compositeOver(colors.surfaceContainer) else colors.surfaceContainer,
        label = "fill",
    )
    val borderWidth by animateDpAsState(if (selected) 2.dp else 1.dp, spring(stiffness = 600f), label = "borderWidth")
    Column(
        modifier
            .clip(MaterialTheme.shapes.large)
            .background(fill)
            .border(borderWidth, border, MaterialTheme.shapes.large)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = {
                    if (!selected) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title.uppercase(),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) colors.primary else colors.onSurface,
            )
            if (selected) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = colors.primary,
                )
            }
        }
        if (tag != null) {
            Text(
                text = tag.uppercase(),
                modifier = Modifier
                    .padding(top = 6.dp)
                    .background(colors.tertiaryContainer, MaterialTheme.shapes.small)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                style = MaterialTheme.typography.labelSmall,
                color = colors.tertiary,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(description, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
    }
}

/** A quiet link to a longer read, like "More on soundstage". */
@Composable
fun ReadMoreLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick, role = Role.Button)
            .heightIn(min = 48.dp)
            .padding(end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Eyebrow(text)
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

/** Page dots, with the current page stretched into a short bar. */
@Composable
fun PagerDots(count: Int, current: Int, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { index ->
            val active = index == current
            val width by animateDpAsState(if (active) 22.dp else 6.dp, spring(stiffness = 500f), label = "dotWidth")
            val color by animateColorAsState(
                if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                label = "dotColor",
            )
            Box(Modifier.size(width = width, height = 6.dp).clip(CircleShape).background(color))
        }
    }
}
