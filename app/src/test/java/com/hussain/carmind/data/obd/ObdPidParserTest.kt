package com.hussain.carmind.data.obd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ObdPidParserTest {

    @Test
    fun `initialization sequence matches required ELM327 order`() {
        val commands = Elm327Protocol.INITIALIZATION_SEQUENCE.map { it.command }
        assertEquals(
            listOf("ATZ", "ATE0", "ATL0", "ATS0", "ATH0", "ATAT2", "ATAL", "ATSP0"),
            commands
        )
    }

    @Test
    fun `cleanRawResponse strips prompt, echo, and SEARCHING status`() {
        val raw = "010C\rSEARCHING...\r\n410C1AF8\r>"
        val cleaned = Elm327Protocol.cleanRawResponse(raw, sentCommand = "010C")
        assertEquals("410C1AF8", cleaned)
    }

    @Test
    fun `parseRpm decodes spaced, unspaced, and CAN-header frames`() {
        // 0x1A = 26, 0xF8 = 248 -> ((26 * 256) + 248) / 4 = 1726 RPM
        assertEquals(1726, ObdPidParser.parseRpm("410C1AF8"))
        assertEquals(1726, ObdPidParser.parseRpm("41 0C 1A F8"))
        assertEquals(1726, ObdPidParser.parseRpm("7E804410C1AF8"))
        assertEquals(1726, ObdPidParser.parseRpm("7E8 04 41 0C 1A F8"))
        assertNull(ObdPidParser.parseRpm("NO DATA"))
    }

    @Test
    fun `parseSpeed decodes kmh accurately`() {
        assertEquals(95, ObdPidParser.parseSpeed("410D5F"))
        assertEquals(0, ObdPidParser.parseSpeed("41 0D 00"))
        assertNull(ObdPidParser.parseSpeed("UNABLE TO CONNECT"))
    }

    @Test
    fun `parseCoolantTemp offsets by minus 40`() {
        // 0x82 = 130 -> 130 - 40 = 90 C
        assertEquals(90, ObdPidParser.parseCoolantTemp("410582"))
        // 0x1E = 30 -> 30 - 40 = -10 C
        assertEquals(-10, ObdPidParser.parseCoolantTemp("41 05 1E"))
    }

    @Test
    fun `parseStft and parseLtft decode positive and negative trims`() {
        // 0x80 = 128 -> 0.0%
        assertEquals(0.0f, ObdPidParser.parseStft("410680")!!, 0.01f)
        // 0x78 = 120 -> ((120 - 128) * 100) / 128 = -6.25 -> -6.2% (round half to even)
        assertEquals(-6.2f, ObdPidParser.parseStft("410678")!!, 0.01f)
        // 0x8A = 138 -> ((138 - 128) * 100) / 128 = +7.8125 -> +7.8%
        assertEquals(7.8f, ObdPidParser.parseLtft("41078A")!!, 0.01f)
    }

    @Test
    fun `parseMaf decodes grams per second`() {
        // 0x06 = 6, 0x72 = 114 -> (6*256 + 114) / 100 = 16.50 g/s
        assertEquals(16.5f, ObdPidParser.parseMaf("41100672")!!, 0.01f)
    }

    @Test
    fun `parseBatteryVoltage supports ATRV and PID 0142`() {
        assertEquals(14.2f, ObdPidParser.parseBatteryVoltage("14.2V")!!, 0.01f)
        assertEquals(12.6f, ObdPidParser.parseBatteryVoltage("12.6 V")!!, 0.01f)
        assertNull(ObdPidParser.parseBatteryVoltage("?"))
        // 0x3778 = 14200 mV -> 14.2 V
        assertEquals(14.2f, ObdPidParser.parseControlModuleVoltage("41423778")!!, 0.01f)
    }

    @Test
    fun `fuel economy calculator returns zero while stationary and realistic km per L when cruising`() {
        assertEquals(0f, FuelEconomyCalculator.calculateKmPerLiter(speedKmh = 0, mafGramsPerSec = 2.8f), 0.01f)
        val cruiseKmPerL = FuelEconomyCalculator.calculateKmPerLiter(speedKmh = 90, mafGramsPerSec = 16.5f)
        assertTrue("Expected realistic highway km/L in 14..20, was $cruiseKmPerL", cruiseKmPerL in 14f..20f)
    }

    @Test
    fun `init response validator accepts ELM reset banner and OK responses`() {
        val atz = Elm327Protocol.INITIALIZATION_SEQUENCE.first()
        val ate0 = Elm327Protocol.INITIALIZATION_SEQUENCE[1]
        assertTrue(Elm327Protocol.isInitResponseValid(atz, "ELM327 v2.2"))
        assertTrue(Elm327Protocol.isInitResponseValid(atz, "vLinker FS v2.2.78"))
        assertTrue(Elm327Protocol.isInitResponseValid(ate0, "OK"))
        assertFalse(Elm327Protocol.isInitResponseValid(ate0, "?"))
    }

    @Test
    fun `obd adapter name matcher identifies vLinker and ELM327 devices`() {
        assertTrue(ObdPermissions.isLikelyObdAdapterName("Vgate vLinker FS"))
        assertTrue(ObdPermissions.isLikelyObdAdapterName("OBDII ELM327 v1.5"))
        assertFalse(ObdPermissions.isLikelyObdAdapterName("JBL Flip 6"))
        assertFalse(ObdPermissions.isLikelyObdAdapterName(null))
    }
}
