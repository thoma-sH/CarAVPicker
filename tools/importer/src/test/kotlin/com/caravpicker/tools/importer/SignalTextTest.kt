package com.caravpicker.tools.importer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Every string here was copied from an AudioControl, Car Toys, Pro Audio Center, NVX, DS18,
// Stetsom, Taramps or XS Power listing.
class SignalTextTest {
    @Test
    fun dspChannelsWrittenSideBySide() {
        assertEquals(DspChannels(8, 10), dspChannels("Audio Control DM-810 8 Input 10 Output DSP Matrix Processor"))
        assertEquals(DspChannels(8, 10), dspChannels("AudioControl DM-810 8 by 10 Ch. Matrix Digital Signal Processor Car DSP, DM810"))
        assertEquals(DspChannels(4, 5), dspChannels("Audison bit Ten D 4-In/5-Out Digital Signal Processor with Optical Input"))
        assertEquals(DspChannels(6, 8), dspChannels("Mosconi DSP Digital Signal Processor (6 CHANNELS IN, 8 CHANNELS OUT, AUDIOPHILE"))
        assertEquals(DspChannels(2, 6), dspChannels("2-Channel In and 6-Channel Out Digital Sound Processor (DSP) with Bluetooth"))
        assertEquals(DspChannels(4, 8), dspChannels("Stetsom STX 2496 Digital Audio Processor 4 Inputs & 8 Outputs RCA"))
    }

    @Test
    fun dspChannelsInModelCodes() {
        assertEquals(DspChannels(2, 8), dspChannels("DSP 2.8X TEAM"))
        assertEquals(DspChannels(2, 4), dspChannels("Taramps PRO 2.4S Audio Processor"))
        assertEquals(DspChannels(4, 6), dspChannels("Mosconi ATOMO 4|6 DSP Digital Signal Processor"))
    }

    @Test
    fun dspChannelsInSeparateSentences() {
        assertEquals(DspChannels(8, 10), dspChannels("8 high-level inputs and 10 RCA outputs"))
        assertEquals(
            DspChannels(4, 8),
            dspChannels("Accepts four high-level inputs that also support low-level preamp signals. Eight analog preamp outputs, with up to 4 V RMS output"),
        )
        assertEquals(DspChannels(2, 4), dspChannels("The STX2448 features 2 audio inputs (A and B) and 4 independent outputs"))
        assertEquals(DspChannels(4, 8), dspChannels("With 4 RCA inputs and 8 fully configurable RCA outputs, this DSP lets you build"))
    }

    @Test
    fun dspChannelsNeedBothCounts() {
        assertNull(dspChannels("Hertz H8 DSP 8-Channel Digital Signal Processor"))
        assertNull(dspChannels("Calibration takes about 30 seconds to complete, with no special equipment needed for the input"))
    }

    @Test
    fun bluetoothThatIsBuiltIn() {
        assertTrue(hasBluetooth("Bluetooth 5.0 with aptX HD, aptX, AAC, and SBC codecs"))
        assertFalse(hasBluetooth("Optional AC-BT24 Bluetooth Streamer/Programmer"))
        assertFalse(hasBluetooth("30 band equalizer | Signal Delay"))
    }

    @Test
    fun converterChannelCounts() {
        assertEquals(2, converterChannels("AudioControl LC2i PRO 2-Channel Line Output Converter with ACR-1 Bass Knob"))
        assertEquals(8, converterChannels("AudioControl LC8I Eight Channel Line Output Converter with Auxiliary Input"))
        assertEquals(4, converterChannels("IBLOC04 METRA Speaker Wire-to-RCA Line-Out Converter 4 Channel 60 Watt"))
        assertNull(converterChannels("PAC SNI-35 Line Output Converter"))
    }

    @Test
    fun activeAndPassiveConverters() {
        assertEquals(true, converterIsActive("The AudioControl LC7i, six channel active line converter"))
        assertEquals(true, converterIsActive("Current Draw: 200 mA Recommended Fuse Rating: 1 A"))
        assertEquals(false, converterIsActive("It's a passive 2-channel solution. Red LED indicates when DC offset is active"))
        assertEquals(false, converterIsActive("Transformer Design Isolates Ground Loops"))
        assertNull(converterIsActive("12-volt output for amplifier remote turn-on"))
    }

    @Test
    fun converterInputPower() {
        assertEquals(55, converterMaxWatts("Accepts speaker-level inputs up to 55 watts RMS per channel"))
        assertEquals(400, converterMaxWatts("Maximum Speaker Level Input: 40 Vrms / 400 W (20kΩ setting)"))
        assertNull(converterMaxWatts("Provides RCA line-level outputs up to 8 volts RMS"))
    }

    @Test
    fun titlesThatNameASignalPart() {
        assertEquals(SignalKind.Converter, signalKind("XLOC44X 4 Input / 4 Output Line Output Converter with Impedance Matching and Remote Level Control"))
        assertEquals(SignalKind.Converter, signalKind("47KEYLOC KICKER KEYLOC Smart DSP Powered Line-Out Converter 2 Channel"))
        assertEquals(SignalKind.Dsp, signalKind("Rockford Fosgate DSR1 Digital Signal Processor"))
        assertEquals(SignalKind.Dsp, signalKind("Taramps PRO 2.8S Audio Processor"))
        assertNull(signalKind("Kicker KEY200.4 4-Channel Amplifier with DSP"))
        assertNull(signalKind("XLOCXLC Remote Level Controller for X-Series Active Line Output Converters"))
        assertNull(signalKind("AXXESS AXDSPX-HN3 DSP Data Interface & Plug-and-Play Kit for Honda 2016–2022"))
        assertNull(signalKind("AudioControl AC-LGD-60 Load Generating Device Pair, 150W Maximum Input"))
    }

    @Test
    fun modelNamesInTitles() {
        assertEquals("LC2i PRO", signalModel("AudioControl LC2i PRO 2-Channel Line Output Converter with ACR-1 Bass Knob", "AudioControl"))
        assertEquals("DM-810", signalModel("AudioControl DM-810 8 by 10 Ch. Matrix Digital Signal Processor Car DSP, DM810", "AudioControl"))
        assertEquals("46KISLOC2", signalModel("46KISLOC2 KICKER Speaker Wire-to-RCA Line-Out Converter 2 Channel w/LOC+12v Turn on Lead", "Kicker"))
        assertEquals("bit Ten D", signalModel("Audison bit Ten D 4-In/5-Out Digital Signal Processor with Optical Input", "Audison"))
        assertEquals("DSP 10", signalModel("Goldhorn DSP 10 10-Channel Digital Signal Processor", "Goldhorn"))
        assertEquals("LP7-2 LocPRO", signalModel("PAC Audio LP7-2 LocPRO Series 2 Channel Line Output Converter", "PAC"))
        assertEquals("XMICROLOC2", signalModel("XMICROLOC2 300W RMS 2-Channel Micro Line Output Converter with Remote Turn-on Trigger", "NVX"))
        assertEquals("STX 2496", signalModel("Stetsom STX 2496 Digital Audio Processor 4 Inputs & 8 Outputs RCA", "Stetsom"))
    }

    @Test
    fun ampHoursWrittenLabelFirst() {
        assertEquals(80, labelledAmpHours("Ah – 80 RC – 160 AGM"))
        assertEquals(20, labelledAmpHours("Equivalent AGM Amp Hours: 60 | Cranking Amps: 500 | Amp Hours: 20"))
        assertEquals(23, labelledAmpHours("Ah – 23 Ah Pb Eq* – 69"))
        assertNull(labelledAmpHours("Reserve Capacity: 160 minutes"))
    }
}
