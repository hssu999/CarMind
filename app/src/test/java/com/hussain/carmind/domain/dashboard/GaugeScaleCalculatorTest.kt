package com.hussain.carmind.domain.dashboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GaugeScaleCalculatorTest {

    @Test
    fun `auto scale avoids awkward splits like 44 88 132 176 on 0 to 220`() {
        val layout = GaugeScaleCalculator.computeScale(
            minValue = 0f,
            maxValue = 220f,
            manualStep = null,
            defaultStep = null
        )

        val labels = layout.majorTicks.map { it.label }
        assertFalse(labels.contains("44"))
        assertFalse(labels.contains("88"))
        assertFalse(labels.contains("132"))
        assertEquals(20f, layout.stepUsed, 0.01f)
        assertEquals("0", labels.first())
        assertEquals("220", labels.last())
    }

    @Test
    fun `manual step applies exact graduations between min and max`() {
        val layout = GaugeScaleCalculator.computeScale(
            minValue = 0f,
            maxValue = 100f,
            manualStep = 20f
        )

        assertEquals(20f, layout.stepUsed, 0.01f)
        assertEquals(listOf("0", "20", "40", "60", "80", "100"), layout.majorTicks.map { it.label })
        assertTrue(layout.minorFractions.isNotEmpty())
    }

    @Test
    fun `rpm omits k abbreviation by default and formats k only when enabled`() {
        val plain = GaugeScaleCalculator.computeScale(
            minValue = 0f,
            maxValue = 8000f,
            manualStep = 1000f,
            useKAbbreviation = false
        )
        assertEquals(
            listOf("0", "1000", "2000", "3000", "4000", "5000", "6000", "7000", "8000"),
            plain.majorTicks.map { it.label }
        )

        val abbreviated = GaugeScaleCalculator.computeScale(
            minValue = 0f,
            maxValue = 8000f,
            manualStep = 1000f,
            useKAbbreviation = true
        )
        assertEquals(
            listOf("0", "1k", "2k", "3k", "4k", "5k", "6k", "7k", "8k"),
            abbreviated.majorTicks.map { it.label }
        )
    }

    @Test
    fun `signed span anchors ticks symmetrically at zero`() {
        val layout = GaugeScaleCalculator.computeScale(
            minValue = -25f,
            maxValue = 25f,
            manualStep = 10f
        )

        assertEquals(listOf("-20", "-10", "0", "10", "20"), layout.majorTicks.map { it.label })
    }

    @Test
    fun `x1000 tachometer scale renders clean 0 to 7 labels`() {
        val layout7500 = GaugeScaleCalculator.computeScale(
            minValue = 0f,
            maxValue = 7500f,
            manualStep = 1000f,
            useX1000Scale = true
        )
        assertEquals(
            listOf("0", "1", "2", "3", "4", "5", "6", "7"),
            layout7500.majorTicks.map { it.label }
        )

        val layout8000 = GaugeScaleCalculator.computeScale(
            minValue = 0f,
            maxValue = 8000f,
            manualStep = 1000f,
            useX1000Scale = true
        )
        assertEquals(
            listOf("0", "1", "2", "3", "4", "5", "6", "7", "8"),
            layout8000.majorTicks.map { it.label }
        )
    }
}
