package com.caravpicker.feature.learn

import androidx.annotation.StringRes
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.caravpicker.core.domain.SpeakerKind
import com.caravpicker.core.ui.ArtPanel
import com.caravpicker.core.ui.BackButton
import com.caravpicker.core.ui.BodyText
import com.caravpicker.core.ui.Display
import com.caravpicker.core.ui.Eyebrow
import com.caravpicker.core.ui.LearnTopic
import com.caravpicker.core.ui.Lead
import com.caravpicker.core.ui.Takeaway
import com.caravpicker.core.ui.art.Focus
import com.caravpicker.core.ui.art.PowerSource
import com.caravpicker.core.ui.theme.CarAVTheme
import com.caravpicker.core.ui.title
import com.caravpicker.core.ui.R as UiR

/** One topic, laid out like a short magazine piece: drawing, headline, a few passages, the short version. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LearnTopicScreen(
    topic: LearnTopic,
    onOpenTopic: (LearnTopic) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val page = topic.page()
    val scroll = rememberScrollState()
    // Coaxial and head unit first, so tapping the other one shows what changes.
    var kind by rememberSaveable { mutableStateOf(SpeakerKind.Coaxial) }
    var power by rememberSaveable { mutableStateOf(PowerSource.HeadUnit) }
    var focus by rememberSaveable { mutableStateOf(Focus.Sq) }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.learn_label).uppercase()) },
                navigationIcon = { BackButton(onClick = onBack) },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(scroll),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.readable().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp)) {
                Hero(scroll) { TopicArt(topic, it, kind, power, focus) }
                when (topic) {
                    LearnTopic.SqVsSpl -> TryIt(
                        options = listOf(Focus.Sq to R.string.sq, Focus.Balanced to R.string.both, Focus.Spl to R.string.spl),
                        selected = focus,
                        onSelect = { focus = it },
                    )
                    LearnTopic.Soundstage -> TryIt(
                        options = listOf(SpeakerKind.Coaxial to R.string.coaxial, SpeakerKind.Component to R.string.component),
                        selected = kind,
                        onSelect = { kind = it },
                    )
                    LearnTopic.Power -> TryIt(
                        options = listOf(PowerSource.HeadUnit to R.string.head_unit, PowerSource.Amplifier to R.string.amp),
                        selected = power,
                        onSelect = { power = it },
                    )
                    else -> Unit
                }
                Eyebrow(topicNumber(topic, page), Modifier.padding(top = 24.dp))
                Display(topic.title(), Modifier.padding(top = 8.dp))
                Lead(stringResource(page.lead), Modifier.padding(top = 12.dp))
                page.passages.forEach { PassageBlock(it) }
                Takeaway(stringArrayResource(page.takeaway).toList(), Modifier.padding(top = 36.dp))
                KeepReading(page.related, onOpenTopic)
            }
        }
    }
}

/** The drawing up top. It drifts a little behind the text as the page scrolls. */
@Composable
private fun Hero(scroll: ScrollState, art: @Composable (Modifier) -> Unit) {
    ArtPanel(
        Modifier
            .fillMaxWidth()
            .height(220.dp),
    ) {
        art(
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    translationY = scroll.value * 0.35f
                    alpha = 1f - (scroll.value / size.height).coerceIn(0f, 1f) * 0.8f
                }
                .padding(16.dp),
        )
    }
}

@Composable
private fun <T> TryIt(options: List<Pair<T, Int>>, selected: T, onSelect: (T) -> Unit) {
    Row(
        Modifier.padding(top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Eyebrow(stringResource(R.string.try_it), color = MaterialTheme.colorScheme.onSurfaceVariant)
        options.forEach { (value, label) ->
            FilterChip(
                selected = value == selected,
                onClick = { onSelect(value) },
                label = { Text(stringResource(label)) },
            )
        }
    }
}

@Composable
private fun PassageBlock(passage: Passage) {
    Text(
        text = stringResource(passage.title),
        modifier = Modifier.padding(top = 32.dp),
        style = MaterialTheme.typography.headlineSmall,
    )
    BodyText(stringResource(passage.body), Modifier.padding(top = 8.dp))
    passage.figure?.let { figure ->
        ArtPanel(
            Modifier
                .padding(top = 20.dp)
                .fillMaxWidth()
                .height(180.dp),
        ) {
            figure(Modifier.matchParentSize().padding(12.dp))
        }
    }
}

@Composable
private fun KeepReading(topics: List<LearnTopic>, onOpenTopic: (LearnTopic) -> Unit) {
    Eyebrow(
        text = stringResource(R.string.keep_reading),
        modifier = Modifier.padding(top = 40.dp, bottom = 8.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    topics.forEach { topic ->
        HorizontalDivider()
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { onOpenTopic(topic) }
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = (topic.ordinal + 1).toString().padStart(2, '0'),
                modifier = Modifier.width(44.dp),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Column(Modifier.weight(1f)) {
                Text(topic.title(), style = MaterialTheme.typography.titleMedium)
                Hook(topic.page().hook)
            }
            Icon(
                painter = painterResource(UiR.drawable.ic_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    HorizontalDivider()
}

@Composable
private fun Hook(@StringRes hook: Int) {
    Text(
        text = stringResource(hook),
        modifier = Modifier.padding(top = 2.dp, end = 8.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Preview(heightDp = 2400)
@Composable
private fun LearnTopicScreenPreview() {
    CarAVTheme {
        LearnTopicScreen(topic = LearnTopic.Soundstage, onOpenTopic = {}, onBack = {})
    }
}
