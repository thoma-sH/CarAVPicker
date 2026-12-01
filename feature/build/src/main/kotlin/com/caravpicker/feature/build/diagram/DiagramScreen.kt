package com.caravpicker.feature.build.diagram

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.caravpicker.core.domain.AlternatorSpecs
import com.caravpicker.core.domain.AmplifierSpecs
import com.caravpicker.core.domain.BuildLine
import com.caravpicker.core.domain.BuildParts
import com.caravpicker.core.domain.FuseSpecs
import com.caravpicker.core.domain.HeadUnitSpecs
import com.caravpicker.core.domain.SpeakerSpecs
import com.caravpicker.core.domain.WiringKitSpecs
import com.caravpicker.core.domain.buildDrawAmps
import com.caravpicker.core.domain.buildParts
import com.caravpicker.core.domain.powerGauge
import com.caravpicker.core.domain.speakerChannels
import com.caravpicker.core.domain.subWiring
import com.caravpicker.core.ui.BackButton
import com.caravpicker.core.ui.SectionHeader
import com.caravpicker.core.ui.awgLabel
import com.caravpicker.core.ui.channelLabel
import com.caravpicker.core.ui.formatCount
import com.caravpicker.core.ui.label
import com.caravpicker.core.ui.ohmsLabel
import com.caravpicker.core.ui.summary
import com.caravpicker.core.ui.theme.CarAVTheme
import com.caravpicker.feature.build.R

/**
 * How the build is wired, two ways. The first tab draws it inside the car. The second lists it as
 * two chains of boxes: the signal from the head unit through each amp to its speakers or subs,
 * and the power from the alternator to the amps. A part the build doesn't have yet shows as a
 * dashed box, so the list doubles as a checklist.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagramScreen(uiState: DiagramUiState, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.flow_title).uppercase()) },
                navigationIcon = { BackButton(onClick = onBack) },
            )
        },
    ) { padding ->
        if (uiState !is DiagramUiState.Loaded) return@Scaffold
        var tab by rememberSaveable { mutableIntStateOf(0) }
        Column(Modifier.padding(padding)) {
            if (uiState.isEmpty) {
                Text(
                    text = stringResource(R.string.flow_empty),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                return@Column
            }
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(stringResource(R.string.flow_tab_car)) })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(stringResource(R.string.flow_tab_list)) })
            }
            if (tab == 0) {
                val shape = remember(uiState.body) { carShape(uiState.body) }
                val layout = remember(uiState.parts, shape) { wiringLayout(uiState.parts, shape) }
                Text(
                    text = uiState.vehicle?.name ?: stringResource(R.string.wiring_no_vehicle),
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                WiringView(layout, shape, Modifier.fillMaxSize())
            } else {
                WiringList(uiState.parts, uiState.stockAlternatorAmps)
            }
        }
    }
}

@Composable
private fun WiringList(parts: BuildParts, stockAlternatorAmps: Int?) {
    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .padding(top = 12.dp, bottom = 24.dp),
    ) {
        Text(
            text = stringResource(R.string.flow_intro),
            modifier = Modifier.padding(horizontal = 16.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SectionHeader(stringResource(R.string.flow_signal))
        SignalFlow(parts, Modifier.padding(horizontal = 16.dp))
        SectionHeader(stringResource(R.string.flow_power))
        PowerFlow(parts, stockAlternatorAmps, Modifier.padding(horizontal = 16.dp))
    }
}

/** One line off the head unit: an amp and what it drives, or speakers running on the head unit's own power. */
private sealed interface SignalBranch {
    data class Amp(val line: BuildLine) : SignalBranch

    data object HeadUnitSpeakers : SignalBranch

    data object SubsWithoutAmp : SignalBranch
}

private fun signalBranches(parts: BuildParts): List<SignalBranch> {
    val branches = mutableListOf<SignalBranch>()
    for (amp in parts.amps) branches.add(SignalBranch.Amp(amp))
    if (parts.speakers.isNotEmpty() && parts.speakerAmp == null) branches.add(SignalBranch.HeadUnitSpeakers)
    if (parts.sub != null && parts.subAmp == null) branches.add(SignalBranch.SubsWithoutAmp)
    return branches
}

@Composable
private fun SignalFlow(parts: BuildParts, modifier: Modifier = Modifier) {
    Column(modifier) {
        val headUnit = parts.headUnit
        if (headUnit == null) {
            FlowNode(stringResource(R.string.flow_head_unit), stringResource(R.string.flow_factory_radio), missing = true)
        } else {
            val pairs = (headUnit.product.specs as HeadUnitSpecs).preoutPairs
            FlowNode(
                label = stringResource(R.string.flow_head_unit),
                title = headUnit.product.name,
                detail = pluralStringResource(R.plurals.flow_preouts, pairs, pairs),
            )
        }
        val branches = signalBranches(parts)
        if (branches.isEmpty()) return@Column
        val hasPreouts = headUnit != null && (headUnit.product.specs as HeadUnitSpecs).preoutPairs > 0
        // A converter or a DSP sits between the radio and the amps and hands them an RCA signal.
        val converter = parts.converter
        val dsp = parts.dsp
        var viaProcessor = false
        if (parts.amps.isNotEmpty() && converter != null) {
            FlowLink(stringResource(R.string.flow_speaker_wires))
            FlowNode(stringResource(R.string.flow_converter), converter.product.name, converter.product.specs.summary())
            viaProcessor = true
        }
        if (parts.amps.isNotEmpty() && dsp != null) {
            FlowLink(stringResource(if (viaProcessor || hasPreouts) R.string.flow_rca_cables else R.string.flow_speaker_wires))
            FlowNode(stringResource(R.string.flow_dsp), dsp.product.name, dsp.product.specs.summary())
            viaProcessor = true
        }
        val link = when {
            parts.amps.isEmpty() -> R.string.flow_speaker_wire
            viaProcessor -> R.string.flow_rca_cables
            !hasPreouts -> R.string.flow_line_output
            else -> R.string.flow_rca
        }
        FlowLink(stringResource(link))
        branches.forEachIndexed { index, branch ->
            BranchRow(last = index == branches.lastIndex) {
                when (branch) {
                    is SignalBranch.Amp -> AmpBranch(branch.line, parts)
                    SignalBranch.HeadUnitSpeakers -> SpeakersNode(parts.speakers)
                    SignalBranch.SubsWithoutAmp -> {
                        FlowNode(stringResource(R.string.flow_amp), stringResource(R.string.flow_needs_mono_amp), missing = true)
                        FlowLink(null)
                        SubsNode(parts)
                    }
                }
            }
        }
    }
}

@Composable
private fun AmpBranch(line: BuildLine, parts: BuildParts) {
    val amp = line.product.specs as AmplifierSpecs
    val classText = amp.ampClass?.let { stringResource(R.string.flow_class, it.label()) }
    FlowNode(
        label = stringResource(R.string.flow_amp),
        title = quantityName(line),
        detail = listOfNotNull(amp.channelLabel(), classText).joinToString(" · "),
    )
    // A five-channel amp drives both, so its speakers are listed first and its subs after.
    if (amp.channels > 1) {
        val speaker = parts.speakers.firstOrNull()?.product?.specs as? SpeakerSpecs
        val perChannel = speaker?.let { amp.rmsAt(it.ohms) }
        FlowLink(
            if (speaker != null && perChannel != null) {
                stringResource(R.string.flow_per_channel, perChannel, amp.speakerChannels, speaker.ohms.ohmsLabel())
            } else {
                null
            },
        )
        SpeakersNode(parts.speakers)
    }
    if (amp.runsSubs) {
        val sub = parts.sub
        val wiring = sub?.let { subWiring(amp, it.specs, it.count) }
        FlowLink(
            when {
                sub == null -> null
                wiring == null -> stringResource(R.string.flow_no_load)
                else -> stringResource(R.string.flow_sub_load, wiring.ohms.ohmsLabel(), formatCount(wiring.ampWatts))
            },
        )
        SubsNode(parts)
    }
}

@Composable
private fun SubsNode(parts: BuildParts) {
    val sub = parts.sub
    if (sub == null) {
        FlowNode(stringResource(R.string.flow_subs), stringResource(R.string.flow_no_subs), missing = true)
        return
    }
    val box = parts.box
    FlowNode(
        label = stringResource(R.string.flow_subs),
        title = if (sub.count == 1) sub.product.name else "${sub.count} × ${sub.product.name}",
        detail = if (box == null) stringResource(R.string.flow_no_box) else stringResource(R.string.flow_in_box, box.product.name),
    )
}

@Composable
private fun SpeakersNode(speakers: List<BuildLine>) {
    if (speakers.isEmpty()) {
        FlowNode(stringResource(R.string.flow_speakers), stringResource(R.string.flow_no_speakers), missing = true)
        return
    }
    val channels = speakerChannels(speakers)
    FlowNode(
        label = stringResource(R.string.flow_speakers),
        title = speakers.joinToString("\n") { quantityName(it) },
        detail = pluralStringResource(R.plurals.flow_channels, channels, channels),
    )
}

@Composable
private fun PowerFlow(parts: BuildParts, stockAlternatorAmps: Int?, modifier: Modifier = Modifier) {
    Column(modifier) {
        val alternator = parts.alternator
        if (alternator == null) {
            FlowNode(
                label = stringResource(R.string.flow_alternator),
                title = stringResource(R.string.flow_stock_alternator),
                detail = stockAlternatorAmps?.let { stringResource(R.string.flow_about_amps, it) },
                missing = true,
            )
        } else {
            FlowNode(stringResource(R.string.flow_alternator), alternator.product.name, "${(alternator.product.specs as AlternatorSpecs).amps} A")
        }
        val big3 = parts.big3Kit
        FlowLink(if (big3 == null) stringResource(R.string.flow_factory_wire) else stringResource(R.string.flow_big3, big3.product.name))

        val battery = parts.battery
        if (battery == null) {
            FlowNode(stringResource(R.string.flow_battery), stringResource(R.string.flow_factory_battery), missing = true)
        } else {
            FlowNode(stringResource(R.string.flow_battery), battery.product.name, battery.product.specs.summary())
        }
        val gauge = powerGauge(parts)
        FlowLink(if (gauge == null) stringResource(R.string.flow_no_power_wire) else stringResource(R.string.flow_power_wire, awgLabel(gauge)))

        FuseNode(parts)
        FlowLink(null)

        val block = parts.block
        if (block != null) {
            FlowNode(stringResource(R.string.flow_block), block.product.name, block.product.specs.summary())
            FlowLink(null)
        }

        if (parts.amps.isEmpty()) {
            FlowNode(stringResource(R.string.flow_amps), stringResource(R.string.flow_no_amps), missing = true)
        } else {
            FlowNode(
                label = stringResource(R.string.flow_amps),
                title = parts.amps.joinToString("\n") { quantityName(it) },
                detail = stringResource(R.string.flow_draw, buildDrawAmps(parts)),
            )
        }
    }
}

/** The fuse at the battery: one picked on its own, or the one that comes in the amp kit. */
@Composable
private fun FuseNode(parts: BuildParts) {
    val label = stringResource(R.string.flow_fuse)
    val fuse = parts.fuse
    val kit = parts.wiringKit
    when {
        fuse != null -> {
            val specs = fuse.product.specs as FuseSpecs
            FlowNode(label, fuse.product.name, "${specs.amps} A ${specs.style.label()}")
        }
        kit != null -> {
            val specs = kit.product.specs as WiringKitSpecs
            FlowNode(label, stringResource(R.string.flow_kit_fuse, specs.fuseAmps), stringResource(R.string.flow_from_kit, kit.product.name))
        }
        else -> FlowNode(label, stringResource(R.string.flow_no_fuse), missing = true)
    }
}

/** "2 × Skar EVL-12 D2", or just the name when there's one. */
private fun quantityName(line: BuildLine): String =
    if (line.quantity == 1) line.product.name else "${line.quantity} × ${line.product.name}"

// Where the connecting lines run, measured from the left edge of each column.
private val LINE_X = 20.dp
private val BRANCH_WIDTH = 40.dp
private val TICK_Y = 30.dp

/** A part in the diagram. Parts in the build get an amber edge; missing ones are dashed. */
@Composable
private fun FlowNode(label: String, title: String, detail: String? = null, missing: Boolean = false) {
    val amber = MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.outline
    val shape = MaterialTheme.shapes.small
    val nodeModifier = if (missing) {
        Modifier.drawBehind {
            drawRoundRect(
                color = outline,
                cornerRadius = CornerRadius(4.dp.toPx()),
                style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))),
            )
        }
    } else {
        Modifier
            .border(1.dp, outline, shape)
            .drawBehind { drawRect(amber, size = Size(3.dp.toPx(), size.height)) }
    }
    Column(
        nodeModifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 12.dp, top = 8.dp, bottom = 10.dp),
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = if (missing) MaterialTheme.colorScheme.onSurfaceVariant else amber,
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = if (missing) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
        if (detail != null) {
            Text(text = detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The wire between two parts, with what runs through it. */
@Composable
private fun FlowLink(text: String?) {
    val lineColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 28.dp)
            .drawBehind {
                val x = LINE_X.toPx()
                drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2.dp.toPx())
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (text != null) {
            Text(
                text = text,
                modifier = Modifier.padding(start = 34.dp, top = 6.dp, bottom = 6.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** One branch off the line from the head unit. The line runs on past every branch but the last. */
@Composable
private fun BranchRow(last: Boolean, content: @Composable ColumnScope.() -> Unit) {
    val lineColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Box(
            Modifier
                .width(BRANCH_WIDTH)
                .fillMaxHeight()
                .drawBehind {
                    val x = LINE_X.toPx()
                    val tickY = TICK_Y.toPx()
                    val stroke = 2.dp.toPx()
                    drawLine(lineColor, Offset(x, 0f), Offset(x, if (last) tickY else size.height), strokeWidth = stroke)
                    drawLine(lineColor, Offset(x, tickY), Offset(size.width, tickY), strokeWidth = stroke)
                },
        )
        Column(Modifier.weight(1f).padding(bottom = if (last) 0.dp else 16.dp)) { content() }
    }
}

@Preview
@Composable
private fun EmptyDiagramPreview() {
    CarAVTheme {
        DiagramScreen(uiState = DiagramUiState.Loaded(buildParts(emptyList()), isEmpty = false), onBack = {})
    }
}
