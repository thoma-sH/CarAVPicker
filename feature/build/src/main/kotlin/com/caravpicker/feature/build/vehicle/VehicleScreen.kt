package com.caravpicker.feature.build.vehicle

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.caravpicker.core.domain.BodyStyle
import com.caravpicker.core.domain.BoxSpace
import com.caravpicker.core.domain.RadioFit
import com.caravpicker.core.domain.SpeakerSize
import com.caravpicker.core.domain.Vehicle
import com.caravpicker.core.domain.VehicleInfo
import com.caravpicker.core.domain.vehicleMakes
import com.caravpicker.core.domain.vehicleYears
import com.caravpicker.core.ui.BackButton
import com.caravpicker.core.ui.SectionHeader
import com.caravpicker.core.ui.theme.CarAVTheme
import com.caravpicker.feature.build.R
import com.caravpicker.feature.build.factorySizes
import com.caravpicker.feature.build.sizeLabel
import com.caravpicker.core.ui.R as UiR

/** Make first, then model, then year. Back goes one step back each time. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VehicleScreen(
    uiState: VehicleUiState,
    onVehiclePicked: (Vehicle?) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var make by rememberSaveable { mutableStateOf<String?>(null) }
    var model by rememberSaveable { mutableStateOf<String?>(null) }
    fun stepBack() {
        when {
            model != null -> model = null
            make != null -> make = null
            else -> onBack()
        }
    }
    BackHandler(enabled = make != null) { stepBack() }
    val loaded = uiState as? VehicleUiState.Loaded
    val current = loaded?.current

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text((model ?: make ?: stringResource(R.string.vehicle_title)).uppercase()) },
                navigationIcon = { BackButton(onClick = { stepBack() }) },
                actions = {
                    if (current != null) {
                        TextButton(onClick = { onVehiclePicked(null) }) { Text(stringResource(R.string.vehicle_clear)) }
                    }
                },
            )
        },
    ) { padding ->
        if (loaded == null) return@Scaffold
        val makes = remember(loaded.vehicles) { vehicleMakes(loaded.vehicles) }
        val pickedMake = make
        val pickedModel = model
        val listState = rememberLazyListState()
        // Each step is a new list, so it starts at the top.
        LaunchedEffect(pickedMake, pickedModel) { listState.scrollToItem(0) }
        LazyColumn(state = listState, contentPadding = padding) {
            if (pickedMake == null) {
                item {
                    if (current == null) {
                        Text(
                            text = stringResource(R.string.vehicle_intro),
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        VehicleFacts(current, loaded.currentInfo)
                    }
                    HorizontalDivider()
                }
                items(makes.keys.toList(), key = { it }) { name ->
                    ChoiceRow(text = name, checked = current?.make == name, onClick = { make = name })
                    HorizontalDivider()
                }
            } else if (pickedModel == null) {
                items(makes[pickedMake].orEmpty(), key = { it }) { name ->
                    val checked = current?.make == pickedMake && current.model == name
                    ChoiceRow(text = name, checked = checked, onClick = { model = name })
                    HorizontalDivider()
                }
            } else {
                items(vehicleYears(pickedMake, pickedModel, loaded.vehicles), key = { it }) { year ->
                    val vehicle = Vehicle(pickedMake, pickedModel, year)
                    ChoiceRow(text = year.toString(), checked = current == vehicle, onClick = { onVehiclePicked(vehicle) })
                    HorizontalDivider()
                }
            }
        }
    }
}

/** What the app knows about the build's car, the way a stereo shop's fit guide lists it. */
@Composable
private fun VehicleFacts(vehicle: Vehicle, info: VehicleInfo?) {
    Column(Modifier.padding(bottom = 8.dp)) {
        Text(
            text = vehicle.name,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp),
            style = MaterialTheme.typography.headlineSmall,
        )
        if (info == null) {
            Text(
                text = stringResource(R.string.vehicle_not_listed),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }
        info.stockAlternatorAmps?.let { amps ->
            val most = info.stockAlternatorMaxAmps
            val value = if (most != null && most > amps) {
                stringResource(R.string.vehicle_amps_range, amps, most)
            } else {
                stringResource(R.string.vehicle_about_amps, amps)
            }
            FactRow(stringResource(R.string.vehicle_stock_alternator), value)
        }
        if (info.frontSpeaker != null || info.rearSpeaker != null) {
            FactRow(stringResource(R.string.vehicle_speakers), factorySizes(info.frontSpeaker, info.rearSpeaker))
        }
        info.radio?.let { radio ->
            val value = when (radio) {
                RadioFit.SingleDin -> R.string.vehicle_radio_single
                RadioFit.DoubleDin -> R.string.vehicle_radio_double
                RadioFit.Factory -> R.string.vehicle_radio_factory
            }
            FactRow(stringResource(R.string.vehicle_radio), stringResource(value))
        }
        info.boxSpace?.let { space ->
            FactRow(
                stringResource(R.string.vehicle_box_space),
                stringResource(R.string.vehicle_box_space_value, space.sizeLabel(), space.place),
            )
        }
        SectionHeader(stringResource(R.string.vehicle_change))
    }
}

@Composable
private fun FactRow(label: String, value: String) {
    Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            modifier = Modifier.weight(1.4f),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun ChoiceRow(text: String, checked: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        if (checked) {
            Icon(
                painter = painterResource(UiR.drawable.ic_check),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Preview
@Composable
private fun VehicleScreenPreview() {
    val truck = VehicleInfo(
        make = "Ford",
        model = "F-150",
        yearFrom = 2015,
        yearTo = 2020,
        body = BodyStyle.Truck,
        stockAlternatorAmps = 200,
        stockAlternatorMaxAmps = 240,
        boxSpace = BoxSpace("under the rear seat", 58.0, 7.0, 12.0),
        frontSpeaker = SpeakerSize.SixByNine,
        rearSpeaker = SpeakerSize.SixHalf,
        radio = RadioFit.Factory,
    )
    CarAVTheme {
        VehicleScreen(
            uiState = VehicleUiState.Loaded(listOf(truck), Vehicle("Ford", "F-150", 2018), truck),
            onVehiclePicked = {},
            onBack = {},
        )
    }
}
