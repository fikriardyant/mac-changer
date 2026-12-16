package com.fikriardyant.macchanger.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SpeedMathTest {

    @Test
    fun `mbps converts bytes and elapsed time`() {
        assertEquals(20.0, SpeedMath.mbps(25_000_000L, 10_000L), 1e-9)
        assertEquals(8.0, SpeedMath.mbps(1_000_000L, 1_000L), 1e-9)
        assertEquals(0.0, SpeedMath.mbps(1_000_000L, 0L), 1e-9)
    }

    @Test
    fun `formatMbps picks a readable unit and precision`() {
        assertEquals("850 Mbps", SpeedMath.formatMbps(850.4))
        assertEquals("95.3 Mbps", SpeedMath.formatMbps(95.26))
        assertEquals("9.88 Mbps", SpeedMath.formatMbps(9.876))
        assertEquals("500 Kbps", SpeedMath.formatMbps(0.5))
        assertEquals("12 Kbps", SpeedMath.formatMbps(0.0123))
    }

    @Test
    fun `pingStats computes average min max and jitter`() {
        val stats = SpeedMath.pingStats(listOf(10.0, 20.0, 30.0))
        assertEquals(3, stats?.count)
        assertEquals(20.0, stats?.avgMs)
        assertEquals(10.0, stats?.minMs)
        assertEquals(30.0, stats?.maxMs)
        assertEquals(10.0, stats?.jitterMs)
        assertEquals(0.0, SpeedMath.pingStats(listOf(15.0))?.jitterMs)
        assertNull(SpeedMath.pingStats(emptyList()))
    }

    @Test
    fun `formatPing renders milliseconds`() {
        assertEquals("23 ms", SpeedMath.formatPing(23.4))
        assertEquals("<1 ms", SpeedMath.formatPing(0.4))
        assertEquals("—", SpeedMath.formatPing(null))
        assertTrue(SpeedMath.formatPing(120.6) == "121 ms")
    }
}
