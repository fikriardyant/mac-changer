package com.fikriardyant.macchanger.core

import java.util.Locale
import kotlin.math.abs

/** Pure speed-test math: throughput conversion, formatting, ping statistics. */
object SpeedMath {

    data class PingStats(
        val count: Int,
        val avgMs: Double,
        val minMs: Double,
        val maxMs: Double,
        val jitterMs: Double
    )

    fun mbps(totalBytes: Long, elapsedMs: Long): Double {
        if (totalBytes <= 0L || elapsedMs <= 0L) return 0.0
        val seconds = elapsedMs / 1000.0
        return totalBytes * 8.0 / seconds / 1_000_000.0
    }

    fun formatMbps(mbps: Double): String = when {
        mbps >= 100.0 -> String.format(Locale.US, "%.0f Mbps", mbps)
        mbps >= 10.0 -> String.format(Locale.US, "%.1f Mbps", mbps)
        mbps >= 1.0 -> String.format(Locale.US, "%.2f Mbps", mbps)
        mbps >= 0.001 -> String.format(Locale.US, "%.0f Kbps", mbps * 1000.0)
        else -> String.format(Locale.US, "%.1f Kbps", mbps * 1000.0)
    }

    fun pingStats(samplesMs: List<Double>): PingStats? {
        val samples = samplesMs.filter { it.isFinite() && it >= 0.0 }
        if (samples.isEmpty()) return null
        val jitter = if (samples.size < 2) {
            0.0
        } else {
            samples.zipWithNext { a, b -> abs(b - a) }.average()
        }
        return PingStats(
            count = samples.size,
            avgMs = samples.average(),
            minMs = samples.min(),
            maxMs = samples.max(),
            jitterMs = jitter
        )
    }

    fun formatPing(ms: Double?): String = when {
        ms == null -> "—"
        ms < 1.0 -> "<1 ms"
        else -> String.format(Locale.US, "%.0f ms", ms)
    }
}
