package com.caravpicker.feature.parts.detail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.caravpicker.core.domain.AmplifierSpecs
import com.caravpicker.core.domain.Big3KitSpecs
import com.caravpicker.core.domain.EnclosureSpecs
import com.caravpicker.core.domain.HeadUnitSpecs
import com.caravpicker.core.domain.PartSpecs
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.Retailer
import com.caravpicker.core.domain.SpeakerSpecs
import com.caravpicker.core.domain.SubwooferSpecs
import com.caravpicker.core.domain.WiringKitSpecs
import com.caravpicker.core.ui.BackButton
import com.caravpicker.core.ui.PartImage
import com.caravpicker.core.ui.PriceText
import com.caravpicker.core.ui.SectionHeader
import com.caravpicker.core.ui.awgLabel
import com.caravpicker.core.ui.channelLabel
import com.caravpicker.core.ui.coilLabel
import com.caravpicker.core.ui.label
import com.caravpicker.core.ui.ohmsLabel
import com.caravpicker.core.ui.perChannelSuffix
import com.caravpicker.core.ui.theme.CarAVTheme
import com.caravpicker.core.ui.trimmed
import com.caravpicker.feature.parts.PreviewParts
import com.caravpicker.feature.parts.R
import java.net.URI
import com.caravpicker.core.ui.R as UiR

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartDetailScreen(
    uiState: PartDetailUiState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = { TopAppBar(title = {}, navigationIcon = { BackButton(onClick = onBack) }) },
    ) { padding ->
        when (uiState) {
            PartDetailUiState.Loading -> Unit
            PartDetailUiState.NotFound -> Text(
                text = stringResource(R.string.part_not_found),
                modifier = Modifier
                    .padding(padding)
                    .padding(16.dp),
            )
            is PartDetailUiState.Loaded -> PartDetail(uiState.product, Modifier.padding(padding))
        }
    }
}

@Composable
private fun PartDetail(product: Product, modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    Column(modifier.verticalScroll(rememberScrollState())) {
        PartImage(
            product = product,
            modifier = Modifier
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                .fillMaxWidth()
                .height(220.dp),
        )
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text(
                text = product.brand.uppercase(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(text = product.model, style = MaterialTheme.typography.headlineMedium)
            PriceText(
                priceCents = product.priceCents,
                modifier = Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.titleLarge,
            )
        }

        SectionHeader(stringResource(R.string.section_specs))
        specRows(product.specs).forEach { (label, value) ->
            SpecRow(label, value)
            HorizontalDivider()
        }

        SectionHeader(stringResource(R.string.section_find_it_at))
        Retailer.entries.forEach { retailer ->
            LinkRow(
                text = retailer.displayName,
                onClick = { uriHandler.openUri(retailer.searchUrl(product.name)) },
            )
            HorizontalDivider()
        }
        LinkRow(
            text = stringResource(R.string.specs_from, hostOf(product.sourceUrl)),
            onClick = { uriHandler.openUri(product.sourceUrl) },
            modifier = Modifier.padding(top = 16.dp),
        )
    }
}

@Composable
private fun SpecRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun LinkRow(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = text, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.width(8.dp))
        Icon(
            painter = painterResource(UiR.drawable.ic_open_in_new),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** As the spec sheet states it, with the voltage when it wasn't measured at 1 W. */
@Composable
private fun sensitivityLabel(db: Double, volts: Double?): String =
    if (volts == null) "${db.trimmed()} dB" else stringResource(R.string.spec_sensitivity_at_volts, db.trimmed(), volts.trimmed())

@Composable
private fun specRows(specs: PartSpecs): List<Pair<String, String>> = when (specs) {
    is HeadUnitSpecs -> listOfNotNull(
        stringResource(R.string.spec_chassis) to specs.dinSize.label(),
        stringResource(R.string.spec_preouts) to listOfNotNull(
            specs.preoutPairs.toString(),
            specs.preoutVolts?.let { "${it.trimmed()} V" },
        ).joinToString(" · "),
        specs.rmsWattsPerChannel?.let { stringResource(R.string.spec_built_in_power) to "$it W × 4" },
        stringResource(R.string.spec_features) to specs.features.sorted().joinToString { it.label() },
    )

    is SpeakerSpecs -> listOfNotNull(
        stringResource(R.string.spec_size) to specs.size.label,
        stringResource(R.string.spec_type) to specs.kind.name,
        stringResource(R.string.spec_rms_power) to "${specs.rmsWatts} W",
        stringResource(R.string.spec_impedance) to specs.ohms.ohmsLabel(),
        specs.sensitivityDb?.let { stringResource(R.string.spec_sensitivity) to sensitivityLabel(it, specs.sensitivityVolts) },
        specs.mountingDepthInches?.let { stringResource(R.string.spec_mounting_depth) to "${it.trimmed()}\"" },
    )

    is SubwooferSpecs -> listOfNotNull(
        stringResource(R.string.spec_size) to "${specs.sizeInches}\"",
        stringResource(R.string.spec_rms_power) to "${specs.rmsWatts} W",
        stringResource(R.string.spec_voice_coil) to specs.coilLabel(),
        specs.mountingDepthInches?.let { stringResource(R.string.spec_mounting_depth) to "${it.trimmed()}\"" },
        specs.sealedCuFt?.let { stringResource(R.string.spec_sealed_box) to "${it.trimmed()} ft³" },
        specs.portedCuFt?.let { stringResource(R.string.spec_ported_box) to "${it.trimmed()} ft³" },
    )

    is AmplifierSpecs -> buildList {
        add(stringResource(R.string.spec_channels) to specs.channelLabel())
        add(stringResource(R.string.spec_class) to specs.ampClass.label())
        specs.ratings.sortedByDescending { it.ohms }.forEach { rating ->
            add(
                stringResource(R.string.spec_rms_at, rating.ohms.ohmsLabel()) to
                    "${rating.rmsWatts} W${specs.perChannelSuffix()}",
            )
        }
        specs.fuseAmps?.let { add(stringResource(R.string.spec_fuse) to "$it A") }
    }

    is EnclosureSpecs -> listOfNotNull(
        stringResource(R.string.spec_fits) to "${specs.subCount} × ${specs.subSizeInches}\"",
        stringResource(R.string.spec_type) to specs.boxType.name,
        stringResource(R.string.spec_net_volume) to "${specs.netCuFt.trimmed()} ft³",
        specs.tuningHz?.let { stringResource(R.string.spec_tuning) to "${it.trimmed()} Hz" },
    )

    is WiringKitSpecs -> listOfNotNull(
        stringResource(R.string.spec_power_wire) to "${awgLabel(specs.powerGauge)} AWG",
        stringResource(R.string.spec_material) to specs.material.label(),
        stringResource(R.string.spec_fuse) to "${specs.fuseAmps} A",
        specs.powerLengthFeet?.let { stringResource(R.string.spec_power_wire_length) to "$it ft" },
    )

    is Big3KitSpecs -> listOf(
        stringResource(R.string.spec_wire) to "${awgLabel(specs.gauge)} AWG",
        stringResource(R.string.spec_material) to specs.material.label(),
        stringResource(R.string.spec_power_cable) to "${specs.powerCableFeet} ft",
        stringResource(R.string.spec_ground_cable) to "${specs.groundCableFeet} ft",
    )
}

private fun hostOf(url: String): String = URI(url).host.removePrefix("www.")

@Preview
@Composable
private fun PartDetailScreenPreview() {
    CarAVTheme {
        PartDetailScreen(uiState = PartDetailUiState.Loaded(PreviewParts.amplifier), onBack = {})
    }
}
