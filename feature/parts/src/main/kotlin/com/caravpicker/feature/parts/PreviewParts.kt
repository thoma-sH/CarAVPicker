package com.caravpicker.feature.parts

import com.caravpicker.core.domain.AmpClass
import com.caravpicker.core.domain.AmplifierSpecs
import com.caravpicker.core.domain.PowerRating
import com.caravpicker.core.domain.Product
import com.caravpicker.core.domain.StoreRating
import com.caravpicker.core.domain.SubwooferSpecs

internal object PreviewParts {
    val subwoofer = Product(
        id = "skar-evl-12-d2",
        brand = "Skar Audio",
        model = "EVL-12 D2",
        priceCents = 22099,
        sourceUrl = "https://www.skaraudio.com/products/evl-12-inch-car-subwoofer",
        rating = StoreRating(4.8, 262),
        specs = SubwooferSpecs(
            sizeInches = 12,
            rmsWatts = 1250,
            voiceCoils = 2,
            ohmsPerCoil = 2.0,
            mountingDepthInches = 7.61,
            sealedCuFt = 1.75,
            portedCuFt = 2.0,
        ),
    )

    val amplifier = Product(
        id = "skar-rp-1200-1d",
        brand = "Skar Audio",
        model = "RP-1200.1D",
        priceCents = 17254,
        sourceUrl = "https://www.skaraudio.com/products/rp-1200-1d-car-amplifier",
        specs = AmplifierSpecs(
            channels = 1,
            ampClass = AmpClass.D,
            ratings = listOf(PowerRating(4.0, 500), PowerRating(2.0, 800), PowerRating(1.0, 1200)),
            fuseAmps = 100,
        ),
    )
}
