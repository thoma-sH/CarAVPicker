package com.caravpicker.feature.guide.start

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caravpicker.core.domain.BassLevel
import com.caravpicker.core.domain.SystemGoal
import com.caravpicker.core.ui.AssistantBubble
import com.caravpicker.core.ui.SectionHeader
import com.caravpicker.core.ui.theme.CarAVTheme
import com.caravpicker.feature.guide.R
import com.caravpicker.feature.guide.description
import com.caravpicker.feature.guide.illustration
import com.caravpicker.feature.guide.range
import com.caravpicker.feature.guide.title

@Composable
fun GuideStartScreen(
    onStart: (SystemGoal, BassLevel?) -> Unit,
    onBrowse: () -> Unit,
    onLearn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var goal by rememberSaveable { mutableStateOf<SystemGoal?>(null) }
    var level by rememberSaveable { mutableStateOf<BassLevel?>(null) }
    val needsLevel = goal != null && goal != SystemGoal.BetterSound

    Scaffold(modifier = modifier) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
        ) {
            Text(
                text = stringResource(R.string.app_label).uppercase(),
                modifier = Modifier.padding(start = 16.dp, top = 24.dp),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            AssistantBubble(
                title = stringResource(R.string.start_title),
                message = stringResource(R.string.start_message),
            )
            SystemGoal.entries.forEach { option ->
                GoalOption(goal = option, selected = option == goal, onClick = { goal = option })
            }
            if (needsLevel) {
                SectionHeader(stringResource(R.string.level_title))
                Row(Modifier.padding(horizontal = 12.dp)) {
                    BassLevel.entries.forEach { option ->
                        LevelOption(level = option, selected = option == level, onClick = { level = option })
                    }
                }
            }
            Button(
                onClick = { goal?.let { onStart(it, level.takeIf { needsLevel }) } },
                enabled = goal != null && (!needsLevel || level != null),
                modifier = Modifier
                    .padding(start = 16.dp, end = 16.dp, top = 24.dp)
                    .fillMaxWidth()
                    .height(52.dp),
                shape = MaterialTheme.shapes.small,
            ) {
                Text(stringResource(R.string.start_button).uppercase(), style = MaterialTheme.typography.titleMedium)
            }
            TextButton(onClick = onBrowse, modifier = Modifier.padding(start = 8.dp, top = 8.dp)) {
                Text(stringResource(R.string.just_browsing))
            }
            TextButton(onClick = onLearn, modifier = Modifier.padding(horizontal = 8.dp)) {
                Text(stringResource(R.string.read_the_basics))
            }
        }
    }
}

@Composable
private fun GoalOption(goal: SystemGoal, selected: Boolean, onClick: () -> Unit) {
    val shape = MaterialTheme.shapes.medium
    Row(
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .selectionBorder(selected, shape, MaterialTheme.colorScheme)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(goal.illustration()),
            contentDescription = null,
            modifier = Modifier.size(width = 96.dp, height = 64.dp),
        )
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = goal.title().uppercase(),
                style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 1.sp),
            )
            Text(
                text = goal.description(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RowScope.LevelOption(level: BassLevel, selected: Boolean, onClick: () -> Unit) {
    val shape = MaterialTheme.shapes.medium
    Column(
        modifier = Modifier
            .weight(1f)
            .padding(4.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .selectionBorder(selected, shape, MaterialTheme.colorScheme)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = 14.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LevelBars(filled = level.ordinal + 1)
        Spacer(Modifier.height(8.dp))
        Text(text = level.title().uppercase(), style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 1.sp))
        Text(
            text = level.range(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun LevelBars(filled: Int) {
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(3) { index ->
            Box(
                Modifier
                    .size(width = 7.dp, height = (10 + index * 7).dp)
                    .background(
                        if (index < filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        RoundedCornerShape(1.dp),
                    ),
            )
        }
    }
}

private fun Modifier.selectionBorder(selected: Boolean, shape: Shape, colors: ColorScheme): Modifier = border(
    width = if (selected) 2.dp else 1.dp,
    color = if (selected) colors.primary else colors.outline,
    shape = shape,
)

@Preview
@Composable
private fun GuideStartScreenPreview() {
    CarAVTheme {
        GuideStartScreen(onStart = { _, _ -> }, onBrowse = {}, onLearn = {})
    }
}
