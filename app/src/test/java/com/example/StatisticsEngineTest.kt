package com.example

import com.example.core.analytics.*
import org.junit.Assert.*
import org.junit.Test

class StatisticsEngineTest {

    @Test
    fun `calculate descriptive stats with regular data`() {
        val data = listOf(6.0, 7.0, 8.0, 9.0, 10.0)
        val stats = StatisticsEngine.calculateDescriptiveStats(data, baseline = 6.0)

        assertEquals(5, stats.count)
        assertEquals(8.0, stats.mean, 0.001)
        assertEquals(8.0, stats.median, 0.001)
        assertEquals(6.0, stats.min, 0.001)
        assertEquals(10.0, stats.max, 0.001)
        assertEquals(1.581, stats.standardDeviation, 0.01)
        assertEquals(2.0, stats.baselineDelta!!, 0.001)
        assertEquals(1.0, stats.trendSlope, 0.001)
    }

    @Test
    fun `descriptive stats on empty data returns safe zeroes`() {
        val stats = StatisticsEngine.calculateDescriptiveStats(emptyList())
        assertEquals(0, stats.count)
        assertEquals(0.0, stats.mean, 0.0)
        assertEquals(0.0, stats.standardDeviation, 0.0)
        assertNull(stats.rollingAverage7Day)
    }

    @Test
    fun `IMR chart calculation computes valid moving ranges and control limits`() {
        // 10 stable data points with known small variations
        val values = listOf(
            1000L to 7.0,
            2000L to 7.2,
            3000L to 6.8,
            4000L to 7.4,
            5000L to 7.1,
            6000L to 6.9,
            7000L to 7.3,
            8000L to 7.0,
            9000L to 7.2,
            10000L to 7.1
        )

        val result = StatisticsEngine.calculateIMRChart(values)

        assertEquals(10, result.sampleSize)
        assertEquals(7.10, result.meanX, 0.05)
        assertTrue("MR average should be > 0", result.meanMR > 0.0)
        assertTrue("UCL_X should be greater than mean", result.uclX > result.meanX)
        assertTrue("LCL_X should be less than mean", result.lclX < result.meanX)
        assertTrue("Estimated sigma should be MR_bar / 1.128", result.estimatedSigma > 0.0)
        assertTrue("Process should be in control", result.isProcessInControl)
    }

    @Test
    fun `SPC Rule 1 detects out of control limit point`() {
        val values = listOf(
            1000L to 7.0,
            2000L to 7.1,
            3000L to 7.0,
            4000L to 7.2,
            5000L to 7.0,
            6000L to 7.1,
            7000L to 14.5, // Extreme outlier
            8000L to 7.0
        )

        val result = StatisticsEngine.calculateIMRChart(values)
        assertFalse(result.isProcessInControl)
        val outOfLimitFinding = result.findings.find { it.rule == SPCRuleType.POINT_BEYOND_LIMITS }
        assertNotNull("Should find Rule 1 violation", outOfLimitFinding)
        assertEquals(7, outOfLimitFinding!!.startIndex)
    }

    @Test
    fun `SPC Rule 2 detects 8 consecutive points on one side of center line`() {
        // 8 points below then 8 points above
        val values = mutableListOf<Pair<Long, Double>>()
        for (i in 1..8) {
            values.add(i.toLong() * 1000L to 5.0)
        }
        for (i in 9..16) {
            values.add(i.toLong() * 1000L to 9.0)
        }

        val result = StatisticsEngine.calculateIMRChart(values)
        assertFalse(result.isProcessInControl)
        val shiftFinding = result.findings.find { it.rule == SPCRuleType.RUN_OF_EIGHT }
        assertNotNull("Should detect 8 consecutive points shift", shiftFinding)
    }

    @Test
    fun `SPC Rule 3 detects 6 consecutive increasing points`() {
        val values = listOf(
            1000L to 4.0,
            2000L to 5.0,
            3000L to 6.0,
            4000L to 7.0,
            5000L to 8.0,
            6000L to 9.0,
            7000L to 9.0
        )

        val result = StatisticsEngine.calculateIMRChart(values)
        assertFalse(result.isProcessInControl)
        val trendFinding = result.findings.find { it.rule == SPCRuleType.TREND_OF_SIX }
        assertNotNull("Should detect trend of 6 consecutive points", trendFinding)
    }

    @Test
    fun `process capability Cp Cpk calculation with valid specification limits`() {
        val values = (1..20).map { idx ->
            idx.toLong() * 1000L to (7.0 + (idx % 3) * 0.2)
        }
        val imr = StatisticsEngine.calculateIMRChart(values)
        val capability = StatisticsEngine.calculateProcessCapability(
            imrResult = imr,
            usl = 9.0,
            lsl = 5.0
        )

        assertEquals(CapabilityValidity.VALID, capability.validity)
        assertNotNull(capability.cp)
        assertNotNull(capability.cpk)
        assertTrue("Cpk should be positive", capability.cpk!! > 0.0)
        assertTrue("Sigma level should be 3 * Cpk", capability.sigmaLevel!! > 0.0)
    }

    @Test
    fun `process capability is UNAVAILABLE when specification limits missing`() {
        val values = (1..10).map { it.toLong() * 1000L to 7.0 }
        val imr = StatisticsEngine.calculateIMRChart(values)
        val capability = StatisticsEngine.calculateProcessCapability(
            imrResult = imr,
            usl = null,
            lsl = null
        )

        assertEquals(CapabilityValidity.UNAVAILABLE, capability.validity)
        assertNull(capability.cpk)
    }

    @Test
    fun `Pareto calculation sorts descending and computes cumulative percentages`() {
        val raw = mapOf(
            "Screen Time" to 50,
            "Caffeine" to 30,
            "Late Dinner" to 20
        )
        val pareto = StatisticsEngine.calculatePareto(raw)

        assertEquals(3, pareto.size)
        assertEquals("Screen Time", pareto[0].category)
        assertEquals(50.0, pareto[0].percentage, 0.01)
        assertEquals(50.0, pareto[0].cumulativePercentage, 0.01)

        assertEquals("Caffeine", pareto[1].category)
        assertEquals(30.0, pareto[1].percentage, 0.01)
        assertEquals(80.0, pareto[1].cumulativePercentage, 0.01)

        assertEquals("Late Dinner", pareto[2].category)
        assertEquals(20.0, pareto[2].percentage, 0.01)
        assertEquals(100.0, pareto[2].cumulativePercentage, 0.01)
    }

    @Test
    fun `Pearson correlation computes positive and negative coefficients accurately`() {
        val x = listOf(1.0, 2.0, 3.0, 4.0, 5.0)
        val yPos = listOf(2.0, 4.0, 6.0, 8.0, 10.0)
        val yNeg = listOf(10.0, 8.0, 6.0, 4.0, 2.0)

        val posResult = StatisticsEngine.calculatePearsonCorrelation(x, yPos, "X", "YPos")
        assertNotNull(posResult)
        assertEquals(1.0, posResult!!.coefficient, 0.001)
        assertTrue(posResult.associationStrength.contains("Strong Positive"))

        val negResult = StatisticsEngine.calculatePearsonCorrelation(x, yNeg, "X", "YNeg")
        assertNotNull(negResult)
        assertEquals(-1.0, negResult!!.coefficient, 0.001)
        assertTrue(negResult.associationStrength.contains("Strong Negative"))
    }
}
