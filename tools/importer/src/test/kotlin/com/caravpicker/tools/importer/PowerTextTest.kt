package com.caravpicker.tools.importer

import com.caravpicker.core.domain.BatteryChemistry
import com.caravpicker.core.domain.BatterySpecs
import com.caravpicker.core.domain.DistributionBlockSpecs
import com.caravpicker.core.domain.FuseKind
import com.caravpicker.core.domain.FuseSpecs
import com.caravpicker.core.domain.FuseStyle
import com.caravpicker.core.domain.TerminalKind
import com.caravpicker.core.domain.TerminalSpecs
import com.caravpicker.core.domain.VehicleFit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// Every string here was copied from a Sky High, Down4Sound or DC Power listing.
class PowerTextTest {
    @Test
    fun ampHoursInTitlesAndSpecSheets() {
        assertEquals(13, ampHours("DOWN4SOUND | DNA-13 - 13AH SODIUM-ION HIGH PERFORMANCE CAR AUDIO BATTERY"))
        assertEquals(12, ampHours("Limitless Lithium NoLi Sodium 12Ah Battery"))
        assertEquals(8, ampHours("Cycling Capacity 20 hour rate 8 Amp Hours Reserve Capacity @ 25 Amps 8 minutes"))
        assertEquals(6, ampHours("Battery Technology - LTO 6 Ah70 Wh"))
        assertNull(ampHours("Capacity @ 20hr Rate 85 Reserve Capacity @ 25 Amps 175"))
    }

    @Test
    fun groupSizes() {
        assertEquals("34", groupSize("Full Throttle FT825-78 (Group 34)"))
        assertEquals("6T", groupSize("Mechanical Specifications Group Size 6T Terminal Type AP"))
        assertEquals("U1", groupSize("Group Size U1 Terminal Type M6"))
        assertNull(groupSize("Mechanical Specifications Group Size   Terminal Type M6"))
    }

    @Test
    fun batteryChemistry() {
        assertEquals(BatteryChemistry.SodiumIon, batteryChemistry("Limitless Lithium NoLi Sodium 50Ah Battery"))
        assertEquals(BatteryChemistry.Lithium, batteryChemistry("DOWN4SOUND | D4S LTO 6.0 - 12V LITHIUM BATTERY"))
        assertEquals(BatteryChemistry.Agm, batteryChemistry("Full Throttle FT100"))
        assertNull(batteryChemistry("12V Starting Battery"))
    }

    @Test
    fun fuseStyles() {
        assertEquals(FuseStyle.MiniAnl, fuseStyle("SoundQubed Mini ANL Fuse Holder"))
        assertEquals(FuseStyle.Manl, fuseStyle("Sky High Car Audio MANL Fuse 5 Pack"))
        assertEquals(FuseStyle.Agu, fuseStyle("Sky High Car Audio AGU Fuse 5 Pack"))
        assertEquals(FuseStyle.Anl, fuseStyle("SMD Heavy Duty Quad XL ANL Fuse Block"))
        assertNull(fuseStyle("SMD - FB-1 Single Fuse Block"))
    }

    @Test
    fun gaugesNamedInTitles() {
        assertEquals(setOf(0), gauges("Sky High Car Audio 1/0 Gauge Copper or Tinned Copper Ring Terminals"))
        assertEquals(setOf(-3, -1), gauges("4/0 XL or 2/0 XL Wire Ferrules"))
        assertEquals(setOf(4, 8), gauges("Sky High Car Audio 4/8 Gauge AWG Heat Shrink - 10 pack"))
        assertEquals(setOf(8, 4), gauges("DOWN4SOUND | HEAT SHRINK 8G - 4G HEAT SHRINK - 10 PACK"))
        assertEquals(4, singleGauge("DOWN4SOUND | TINNED 4 AWG WIRE RING TERMINAL- EACH"))
        assertNull(singleGauge("Sky High Car Audio 12v CONSTANT Heat Shrink - 10 pack"))
    }

    @Test
    fun blockWiringInEveryStoreFormat() {
        assertEquals(BlockWiring(1, 0, 2, 4), blockWiring("SHCA (1) 1/0 to (2) 4ga Distribution Block Large"))
        assertEquals(BlockWiring(1, 0, 3, 4), blockWiring("Nickel Plated 1x0GA IN 3x4GA OUT Dimensions: 2.2x2x1.2\""))
        assertEquals(BlockWiring(1, 0, 2, 4), blockWiring("ANL Fuse Holder with LED Display 1/0 or 4GA Input to 2x 4GA Output"))
        assertEquals(BlockWiring(2, 0, 8, 8), blockWiring("(2) 1/0 or 4ga to (8) 8ga out"))
        assertEquals(BlockWiring(1, 0, 2, 4), blockWiring("SHCA Distribution Block 1/0 or 4 ga Input (2) 4/8 ga Output w/ Cover"))
        // Neither side has a count, so there's no telling how many outputs it has.
        assertNull(blockWiring("ANL Fuse Holder with LED Display 1/0 or 4GA Input to 1/0 or 4GA Output"))
    }

    @Test
    fun holderSizesAndPackCounts() {
        assertEquals(4, holderSize("SMD Heavy Duty Quad ANL Fuse Block", ""))
        assertEquals(6, holderSize("SMD - 6-Spot XL2 ANL Fuse Block", ""))
        assertEquals(2, holderSize("DOWN4SOUND | ANL 2 WAY FUSE HOLDER", ""))
        assertEquals(2, holderSize("Sky High Car Audio 4/0 XL or 2/0 XL ANL Fuse Holder - Set Screw", "plexiglass fuse holder for SHCA 2/0. Holds 2 fuses."))
        assertEquals(10, packCount("Sky High Car Audio ANL Fuse 10 pack"))
        assertEquals(10, packCount("SoundQubed 1/0 Heat Shrink Pack of 10"))
        assertEquals(4, packCount("1/0 GA Copper Battery Clamps 2 Pair"))
        assertEquals(2, packCount("DOWN4SOUND | CERAMIC ANL FUSE ( 100A - 600A ) | PAIR"))
        assertEquals(1, packCount("DOWN4SOUND | TINNED 1/0 WIRE RING TERMINAL- EACH"))
        assertNull(packCount("SHCA Flat 4 Spot Aluminum Battery Terminals"))
    }

    @Test
    fun powerPartsSortThemselvesFromTheTitle() {
        assertEquals(BatterySpecs(BatteryChemistry.Agm, 65, "34"), powerSpecs("Full Throttle FT825-78 (Group 34)", "20 hour rate 65 Amp Hours"))
        assertEquals(FuseSpecs(FuseKind.Fuse, FuseStyle.Anl, amps = null, count = 2), powerSpecs("Sky High Car Audio ANL Fuse 2 pack", ""))
        assertEquals(FuseSpecs(FuseKind.Holder, FuseStyle.Anl, count = 1), powerSpecs("Sky High Car Audio 1/0 Gauge ANL Fuse Holder (Ring Terminals)", ""))
        assertEquals(
            DistributionBlockSpecs(inputGauge = 0, outputs = 2, outputGauge = 4, fused = true),
            powerSpecs("(1) 1/0 to (2) 4 ga Waterproof ANL Fused Distribution Block", ""),
        )
        // Three fuses in and three out is a holder with a fuse per wire, not a block.
        assertEquals(
            FuseSpecs(FuseKind.Holder, FuseStyle.MiniAnl, count = 3),
            powerSpecs("SHCA (3) 4ga to (3) Separate 8ga Mini ANL Fused Distribution Block", "(3) 4 Input and (3) 8 ga Outputs"),
        )
        assertEquals(
            TerminalSpecs(TerminalKind.BatteryTerminal, gauge = 0, count = 2),
            powerSpecs("DOWN4SOUND | 4 SPOT - D4S BATTERY DISTRO BLOCK - 1/0 AWG INPUT PAIR", ""),
        )
        assertEquals(TerminalSpecs(TerminalKind.Ferrule, gauge = 4, count = 10), powerSpecs("4 GA Wire Ferrules With Heat Shrink", "", "10 PK | 25 PK | 100 PK"))
    }

    @Test
    fun vehicleFitsSplitMakeModelAndDetail() {
        assertEquals(VehicleFit("Chevrolet", "Blazer", "1998-2005 4.3L V6"), vehicleFit("Chevrolet Blazer 1998-2005 4.3L V6"))
        assertEquals(VehicleFit("Ford", "F-150", "2012 6.2L V8"), vehicleFit("Ford F-150 2012 6.2L V8"))
        assertEquals(VehicleFit("Chevrolet", "G Series Van", "1990 5.0L V8"), vehicleFit("Chevrolet G Series Van 1990 5.0L V8"))
        assertEquals(VehicleFit("Lexus", "IS300", "3.0 2JZ"), vehicleFit("Lexus IS300 3.0 2JZ"))
        assertEquals(VehicleFit("Nissan", "350Z", ""), vehicleFit("Nissan 350Z"))
        assertEquals(VehicleFit("Ram", "1500", "2013 3.6L V6"), vehicleFit("Ram 1500 2013 3.6L V6"))
        assertEquals(VehicleFit("Hummer", "H2", "2003 6.0L V8"), vehicleFit("Hummer H2 2003 6.0L V8"))
    }

    @Test
    fun engineCodesAndNamesEndTheModel() {
        assertEquals("CL", vehicleFit("Acura CL F23A")?.model)
        assertEquals("Express Van", vehicleFit("Chevrolet Express Van Duramax Diesel")?.model)
        assertEquals("Impreza WRX", vehicleFit("Subaru Impreza WRX H4 Turbo")?.model)
        assertEquals("300ZX", vehicleFit("Nissan 300ZX Twin Turbo Z32")?.model)
        assertEquals("F-150 Raptor", vehicleFit("Ford F-150 Raptor 4WD 3.5L")?.model)
        assertEquals("Supra MkIII", vehicleFit("Toyota Supra MkIII 7M")?.model)
    }

    @Test
    fun spellingsAreMergedAndUnclearVehiclesDropped() {
        assertEquals(VehicleFit("Toyota", "Land Cruiser", "1998 4.7L V8 2UZ-FE"), vehicleFit("Toyota Landcruiser 1998 4.7L V8 2UZ-FE"))
        assertEquals("Chevrolet", vehicleFit("Chevy Silverado 1999-2004 V6/V8")?.make)
        assertNull(vehicleFit("1978 Datsun 280Z"))
        assertNull(vehicleFit("Chevrolet/GMC Diesel Vans 1999-2015 6.6L Duramax Diesel"))
        assertNull(vehicleFit("Ram V8 Gas"))
        assertNull(vehicleFit("Chevrolet 1987-1995 CK"))
        assertNull(vehicleFit("Nissan Frontier/Xterra 3.3L V6 VG33"))
        assertNull(vehicleFit("Ford Barra Engines"))
    }
}
