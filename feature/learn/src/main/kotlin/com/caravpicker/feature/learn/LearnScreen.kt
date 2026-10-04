package com.caravpicker.feature.learn

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.caravpicker.core.ui.BackButton
import com.caravpicker.core.ui.Display
import com.caravpicker.core.ui.Eyebrow
import com.caravpicker.core.ui.LearnTopic
import com.caravpicker.core.ui.Lead
import com.caravpicker.core.ui.theme.CarAVTheme
import com.caravpicker.core.ui.title

/** The Learn library: one card per topic, each with its drawing up top. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LearnScreen(onOpenTopic: (LearnTopic) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier,
        topBar = { TopAppBar(title = {}, navigationIcon = { BackButton(onClick = onBack) }) },
    ) { padding ->
        LazyColumn(
            contentPadding = padding,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                Column(Modifier.readable().padding(start = 20.dp, end = 20.dp, bottom = 16.dp)) {
                    Eyebrow(stringResource(R.string.learn_label))
                    Display(stringResource(R.string.learn_title), Modifier.padding(top = 8.dp))
                    Lead(stringResource(R.string.learn_lead), Modifier.padding(top = 12.dp))
                }
            }
            items(LearnTopic.entries) { topic ->
                TopicCard(topic, onClick = { onOpenTopic(topic) })
            }
        }
    }
}

@Composable
private fun TopicCard(topic: LearnTopic, onClick: () -> Unit) {
    val page = topic.page()
    val shape = MaterialTheme.shapes.large
    Column(
        Modifier
            .readable()
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .clickable(onClick = onClick),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(160.dp)
                .background(MaterialTheme.colorScheme.surfaceContainer),
        ) {
            TopicArt(topic, Modifier.matchParentSize().padding(12.dp))
        }
        Column(Modifier.padding(16.dp)) {
            Eyebrow(topicNumber(topic, page))
            Text(
                text = topic.title(),
                modifier = Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = stringResource(page.hook),
                modifier = Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** "01 · Speakers": where the topic sits in the course, and what it's about. */
@Composable
internal fun topicNumber(topic: LearnTopic, page: TopicPage): String =
    stringResource(R.string.topic_number, topic.ordinal + 1, stringResource(page.section))

/** Full width on a phone, a comfortable reading width on anything bigger. */
internal fun Modifier.readable(): Modifier = widthIn(max = 640.dp).fillMaxWidth()

@Preview(heightDp = 1200)
@Composable
private fun LearnScreenPreview() {
    CarAVTheme {
        LearnScreen(onOpenTopic = {}, onBack = {})
    }
}
