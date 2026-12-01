package com.caravpicker.feature.parts.detail

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.caravpicker.core.domain.AlternatorSpecs
import com.caravpicker.core.domain.AmplifierSpecs
import com.caravpicker.core.domain.BatterySpecs
import com.caravpicker.core.domain.Big3KitSpecs
import com.caravpicker.core.domain.BoxShape
import com.caravpicker.core.domain.DistributionBlockSpecs
import com.caravpicker.core.domain.DspSpecs
import com.caravpicker.core.domain.EnclosureSpecs
import com.caravpicker.core.domain.FuseKind
import com.caravpicker.core.domain.FuseSpecs
import com.caravpicker.core.domain.HeadUnitSpecs
import com.caravpicker.core.domain.LineOutputConverterSpecs
import com.caravpicker.core.domain.PartSpecs
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.Retailer
import com.caravpicker.core.domain.SpeakerKind
import com.caravpicker.core.domain.SpeakerSpecs
import com.caravpicker.core.domain.SubwooferSpecs
import com.caravpicker.core.domain.TerminalSpecs
import com.caravpicker.core.domain.TweeterKind
import com.caravpicker.core.domain.TweeterSpecs
import com.caravpicker.core.domain.WireSpecs
import com.caravpicker.core.domain.WiringKitSpecs
import com.caravpicker.core.domain.pricedPerDriver
import com.caravpicker.core.domain.soldByTheFoot
import com.caravpicker.core.domain.startingQuantity
import com.caravpicker.core.ui.BackButton
import com.caravpicker.core.ui.PartImage
import com.caravpicker.core.ui.PriceText
import com.caravpicker.core.ui.RatingText
import com.caravpicker.core.ui.SectionHeader
import com.caravpicker.core.ui.StarLabel
import com.caravpicker.core.ui.awgLabel
import com.caravpicker.core.ui.channelLabel
import com.caravpicker.core.ui.coilLabel
import com.caravpicker.core.ui.copperLabel
import com.caravpicker.core.ui.formatCount
import com.caravpicker.core.ui.formatStars
import com.caravpicker.core.ui.label
import com.caravpicker.core.ui.openStoreLink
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
    onAddToBuild: () -> Unit,
    onOpenBuild: () -> Unit,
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
            is PartDetailUiState.Loaded -> PartDetail(
                product = uiState.product,
                inBuild = uiState.inBuild,
                onAddToBuild = onAddToBuild,
                onOpenBuild = onOpenBuild,
                modifier = Modifier.padding(padding),
            )
        }
    }
}

@Composable
private fun PartDetail(
    product: Product,
    inBuild: Int,
    onAddToBuild: () -> Unit,
    onOpenBuild: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Column(modifier.verticalScroll(rememberScrollState())) {
        PartImage(
            product = product,
            modifier = Modifier
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                .fillMaxWidth()
                .height(220.dp),
        )
        Column(Modifier.padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = product.brand.uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                product.tier?.let { tier ->
                    Text(
                        text = "  ·  " + tier.label().uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Text(text = product.model, style = MaterialTheme.typography.headlineMedium)
            PriceText(
                priceCents = product.priceCents,
                modifier = Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.titleLarge,
                perFoot = product.specs.soldByTheFoot,
            )
            product.rating?.let { rating ->
                StarLabel(
                    text = pluralStringResource(
                        R.plurals.rating_at_store,
                        rating.count,
                        formatStars(rating.stars),
                        formatCount(rating.count),
                        hostOf(product.sourceUrl),
                    ),
                    modifier = Modifier.padding(top = 6.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        BuyButtons(product, inBuild, onAddToBuild, onOpenBuild)

        if (product.offers.isNotEmpty()) {
            val listings = product.atEveryStore()
            SectionHeader(stringResource(R.string.section_prices, listings.size))
            listings.forEach { listing ->
                PriceRow(listing)
                HorizontalDivider()
            }
        }

        SectionHeader(stringResource(R.string.section_specs))
        specRows(product.specs).forEach { (label, value) ->
            SpecRow(label, value)
            HorizontalDivider()
        }

        val alternator = product.specs as? AlternatorSpecs
        if (alternator != null) {
            SectionHeader(stringResource(R.string.section_listed_for))
            alternator.fits.sortedBy { "${it.make} ${it.model}" }.forEach { fit ->
                SpecRow("${fit.make} ${fit.model}", fit.detail)
                HorizontalDivider()
            }
        }

        SectionHeader(stringResource(R.string.section_find_it_at))
        Retailer.entries.forEach { retailer ->
            LinkRow(
                text = retailer.displayName,
                onClick = { openStoreLink(context, retailer.searchUrl(product.name)) },
            )
            HorizontalDivider()
        }
        LinkRow(
            text = stringResource(R.string.specs_from, hostOf(product.sourceUrl)),
            onClick = { openStoreLink(context, product.sourceUrl) },
            modifier = Modifier.padding(top = 16.dp),
        )
    }
}

/**
 * Adding to the build keeps the part in the app's list; the second button goes straight to the
 * store with the part already in its cart, or to the part's page when the store can't do that.
 */
@Composable
private fun BuyButtons(product: Product, inBuild: Int, onAddToBuild: () -> Unit, onOpenBuild: () -> Unit) {
    val context = LocalContext.current
    val store = product.store
    val cartUrl = store?.addToCartUrl(product, product.startingQuantity)
    Column(
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (inBuild == 0) {
            Button(onClick = onAddToBuild, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.part_add_to_build))
            }
        } else {
            Button(onClick = onOpenBuild, modifier = Modifier.fillMaxWidth()) {
                Text(pluralStringResource(R.plurals.part_in_build, inBuild, inBuild))
            }
        }
        OutlinedButton(onClick = { openStoreLink(context, cartUrl ?: product.sourceUrl) }, modifier = Modifier.fillMaxWidth()) {
            Text(
                stringResource(
                    if (cartUrl != null) R.string.part_add_to_cart_at else R.string.part_buy_at,
                    store?.displayName ?: hostOf(product.sourceUrl),
                ),
            )
        }
    }
}

/** One store's price for the part, the way PCPartPicker lists them: the store, its reviews, the price and a buy link. */
@Composable
private fun PriceRow(listing: Product) {
    val context = LocalContext.current
    val store = listing.store
    val cartUrl = store?.addToCartUrl(listing, listing.startingQuantity)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(text = store?.displayName ?: hostOf(listing.sourceUrl), style = MaterialTheme.typography.titleMedium)
            listing.rating?.let { RatingText(it) }
        }
        PriceText(listing.priceCents, each = listing.specs.pricedPerDriver, perFoot = listing.specs.soldByTheFoot)
        TextButton(onClick = { openStoreLink(context, cartUrl ?: listing.sourceUrl) }) {
            Text(stringResource(if (cartUrl != null) R.string.price_add_to_cart else R.string.price_open_page))
        }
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

@StringRes
private fun SpeakerKind.label(): Int = when (this) {
    SpeakerKind.Coaxial -> R.string.spec_kind_coaxial
    SpeakerKind.Component -> R.string.spec_kind_component
    SpeakerKind.Midrange -> R.string.spec_kind_pro_mid
}

@StringRes
private fun TweeterKind.label(): Int = when (this) {
    TweeterKind.Dome -> R.string.spec_tweeter_dome
    TweeterKind.Bullet -> R.string.spec_tweeter_bullet
    TweeterKind.Horn -> R.string.spec_tweeter_horn
}

@Composable
private fun soldAsLabel(single: Boolean): String = stringResource(if (single) R.string.spec_sold_single else R.string.spec_sold_pair)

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
        stringResource(R.string.spec_type) to stringResource(specs.kind.label()),
        stringResource(R.string.spec_rms_power) to "${specs.rmsWatts} W",
        stringResource(R.string.spec_impedance) to specs.ohms.ohmsLabel(),
        specs.sensitivityDb?.let { stringResource(R.string.spec_sensitivity) to sensitivityLabel(it, specs.sensitivityVolts) },
        specs.mountingDepthInches?.let { stringResource(R.string.spec_mounting_depth) to "${it.trimmed()}\"" },
        stringResource(R.string.spec_sold_as) to soldAsLabel(specs.soldSingly),
    )

    is TweeterSpecs -> listOfNotNull(
        stringResource(R.string.spec_size) to "${specs.sizeInches.trimmed()}\"",
        stringResource(R.string.spec_type) to stringResource(specs.kind.label()),
        stringResource(R.string.spec_rms_power) to "${specs.rmsWatts} W",
        stringResource(R.string.spec_impedance) to specs.ohms.ohmsLabel(),
        specs.sensitivityDb?.let { stringResource(R.string.spec_sensitivity) to "${it.trimmed()} dB" },
        stringResource(R.string.spec_sold_as) to soldAsLabel(specs.soldSingly),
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
        specs.ampClass?.let { add(stringResource(R.string.spec_class) to it.label()) }
        specs.ratings.sortedByDescending { it.ohms }.forEach { rating ->
            add(
                stringResource(R.string.spec_rms_at, rating.ohms.ohmsLabel()) to
                    "${rating.rmsWatts} W${specs.perChannelSuffix()}",
            )
        }
        specs.subRatings.sortedByDescending { it.ohms }.forEach { rating ->
            add(stringResource(R.string.spec_sub_channel_at, rating.ohms.ohmsLabel()) to "${rating.rmsWatts} W")
        }
        specs.fuseAmps?.let { add(stringResource(R.string.spec_fuse) to "$it A") }
        if (specs.dsp) add(stringResource(R.string.spec_dsp) to stringResource(R.string.spec_built_in))
    }

    is DspSpecs -> listOf(
        stringResource(R.string.spec_inputs) to specs.inputs.toString(),
        stringResource(R.string.spec_outputs) to specs.outputs.toString(),
        stringResource(R.string.spec_speaker_level) to stringResource(if (specs.speakerLevelInputs) R.string.spec_yes else R.string.spec_no),
        stringResource(R.string.spec_bluetooth) to stringResource(if (specs.bluetooth) R.string.spec_yes else R.string.spec_no),
    )

    is LineOutputConverterSpecs -> listOfNotNull(
        stringResource(R.string.spec_channels) to specs.channels.toString(),
        specs.active?.let { stringResource(R.string.spec_type) to stringResource(if (it) R.string.spec_active else R.string.spec_passive) },
        specs.maxInputWatts?.let { stringResource(R.string.spec_max_input) to "$it W per channel" },
        stringResource(R.string.spec_remote_turn_on) to stringResource(if (specs.remoteTurnOn) R.string.spec_yes else R.string.spec_no),
    )

    is EnclosureSpecs -> listOfNotNull(
        stringResource(R.string.spec_fits) to "${specs.subCount} × ${specs.subSizeInches}\"",
        stringResource(R.string.spec_type) to specs.boxType.name,
        specs.shape.takeUnless { it == BoxShape.Standard }?.let { stringResource(R.string.spec_shape) to it.label() },
        stringResource(R.string.spec_net_volume) to "${specs.netCuFt.trimmed()} ft³",
        if (specs.subCount > 1) stringResource(R.string.spec_volume_per_sub) to "${roundedTo2(specs.cuFtPerSub)} ft³" else null,
        specs.tuningHz?.let { stringResource(R.string.spec_tuning) to "${it.trimmed()} Hz" },
        specs.portAreaSqIn?.let { stringResource(R.string.spec_port_area) to "${it.trimmed()} sq in" },
        outsideSize(specs)?.let { stringResource(R.string.spec_outside_size) to it },
        specs.mountingDepthInches?.let { stringResource(R.string.spec_max_sub_depth) to "${it.trimmed()}\"" },
        specs.material?.let { stringResource(R.string.spec_material) to it.label() },
        specs.builtFor?.let { stringResource(R.string.spec_built_for) to "${it.brand} ${it.model}" },
        specs.vehicle?.let { stringResource(R.string.spec_vehicle) to it },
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

    is WireSpecs -> listOf(
        stringResource(R.string.spec_gauge) to "${awgLabel(specs.gauge)} AWG",
        stringResource(R.string.spec_use) to specs.use.label(),
        stringResource(R.string.spec_copper) to specs.copperLabel(),
        stringResource(R.string.spec_sold_as) to stringResource(R.string.spec_sold_by_foot),
    )

    is BatterySpecs -> listOfNotNull(
        stringResource(R.string.spec_chemistry) to specs.chemistry.label(),
        stringResource(R.string.spec_capacity) to "${specs.ampHours} Ah",
        specs.groupSize?.let { stringResource(R.string.spec_group_size) to it },
    )

    is AlternatorSpecs -> listOf(
        stringResource(R.string.spec_output) to "${specs.amps} A",
    )

    is FuseSpecs -> listOfNotNull(
        stringResource(R.string.spec_type) to specs.kind.label(),
        stringResource(R.string.spec_fuse_style) to specs.style.label(),
        specs.amps?.let { stringResource(R.string.spec_rating) to "$it A" },
        when {
            specs.kind == FuseKind.Holder -> stringResource(R.string.spec_takes) to "${specs.count} × ${specs.style.label()}"
            specs.count > 1 -> stringResource(R.string.spec_in_pack) to specs.count.toString()
            else -> null
        },
    )

    is DistributionBlockSpecs -> listOf(
        stringResource(R.string.spec_input) to "${awgLabel(specs.inputGauge)} AWG",
        stringResource(R.string.spec_outputs) to "${specs.outputs} × ${awgLabel(specs.outputGauge)} AWG",
        stringResource(R.string.spec_fused) to stringResource(if (specs.fused) R.string.spec_yes else R.string.spec_no),
    )

    is TerminalSpecs -> listOfNotNull(
        stringResource(R.string.spec_type) to specs.kind.label(),
        specs.gauge?.let { stringResource(R.string.spec_wire_gauge) to "${awgLabel(it)} AWG" },
        stringResource(R.string.spec_in_pack) to specs.count.toString(),
    )
}

private fun hostOf(url: String): String = URI(url).host.removePrefix("www.")

/** Width × height × depth, when the store gives all three. */
private fun outsideSize(specs: EnclosureSpecs): String? {
    val width = specs.widthInches ?: return null
    val height = specs.heightInches ?: return null
    val depth = specs.depthInches ?: return null
    return "${width.trimmed()} × ${height.trimmed()} × ${depth.trimmed()}\""
}

private fun roundedTo2(value: Double): String = (Math.round(value * 100) / 100.0).trimmed()

@Preview
@Composable
private fun PartDetailScreenPreview() {
    CarAVTheme {
        PartDetailScreen(
            uiState = PartDetailUiState.Loaded(PreviewParts.amplifier),
            onAddToBuild = {},
            onOpenBuild = {},
            onBack = {},
        )
    }
}
