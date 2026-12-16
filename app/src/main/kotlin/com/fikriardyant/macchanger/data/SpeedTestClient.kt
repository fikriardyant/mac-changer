package com.fikriardyant.macchanger.data

import com.fikriardyant.macchanger.core.SpeedMath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import java.util.Random
import java.util.concurrent.atomic.AtomicLong

/**
 * Free speed measurement against Cloudflare's public speed-test endpoints
 * (no API key): `__down?bytes=N` streams N zero bytes, `__up` accepts a POST
 * body. Ping uses ICMP echo via [InetAddress.isReachable] to 1.1.1.1.
 * Downloads/uploads run over parallel connections and are capped by both a
 * total byte budget and a deadline so slow links stay bounded.
 */
object SpeedTestClient {

    private const val USER_AGENT = "Mozilla/5.0 (Android) MAC-Changer-SpeedTest"
    private const val DOWN_BYTES_TOTAL = 50_000_000L
    private const val UP_BYTES_TOTAL = 25_000_000L
    private const val CONNECTIONS = 4
    private const val DEADLINE_MS = 45_000L
    private const val BUFFER_SIZE = 64 * 1024

    suspend fun ping(host: String = "1.1.1.1", samples: Int = 5): SpeedMath.PingStats? =
        withContext(Dispatchers.IO) {
            val results = mutableListOf<Double>()
            var index = 0
            while (index < samples && currentCoroutineContext().isActive) {
                try {
                    val address = InetAddress.getByName(host)
                    val start = System.nanoTime()
                    if (address.isReachable(2_000)) {
                        results += (System.nanoTime() - start) / 1_000_000.0
                    }
                } catch (_: Exception) {
                    // Unreachable sample: simply not counted.
                }
                index++
                if (index < samples) delay(150)
            }
            SpeedMath.pingStats(results)
        }

    suspend fun download(onProgress: (Double) -> Unit = {}): Double = coroutineScope {
        val counter = AtomicLong(0)
        val startNanos = System.nanoTime()
        val deadlineNanos = startNanos + DEADLINE_MS * 1_000_000L
        val progressJob = async(Dispatchers.IO) {
            while (isActive) {
                onProgress(SpeedMath.mbps(counter.get(), elapsedMs(startNanos)))
                delay(250)
            }
        }
        try {
            (1..CONNECTIONS).map {
                async(Dispatchers.IO) {
                    downloadConnection(DOWN_BYTES_TOTAL / CONNECTIONS, counter, deadlineNanos)
                }
            }.awaitAll()
        } finally {
            progressJob.cancel()
        }
        SpeedMath.mbps(counter.get(), elapsedMs(startNanos))
    }

    suspend fun upload(onProgress: (Double) -> Unit = {}): Double = coroutineScope {
        val counter = AtomicLong(0)
        val startNanos = System.nanoTime()
        val deadlineNanos = startNanos + DEADLINE_MS * 1_000_000L
        val progressJob = async(Dispatchers.IO) {
            while (isActive) {
                onProgress(SpeedMath.mbps(counter.get(), elapsedMs(startNanos)))
                delay(250)
            }
        }
        try {
            (1..CONNECTIONS).map {
                async(Dispatchers.IO) {
                    uploadConnection(UP_BYTES_TOTAL / CONNECTIONS, counter, deadlineNanos)
                }
            }.awaitAll()
        } finally {
            progressJob.cancel()
        }
        SpeedMath.mbps(counter.get(), elapsedMs(startNanos))
    }

    private suspend fun downloadConnection(
        bytesEach: Long,
        counter: AtomicLong,
        deadlineNanos: Long
    ) {
        val connection = (URL("https://speed.cloudflare.com/__down?bytes=$bytesEach")
            .openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 20_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            connection.inputStream.use { input ->
                val buffer = ByteArray(BUFFER_SIZE)
                while (currentCoroutineContext().isActive && System.nanoTime() < deadlineNanos) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    counter.addAndGet(read.toLong())
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun uploadConnection(
        bytesEach: Long,
        counter: AtomicLong,
        deadlineNanos: Long
    ) {
        val connection = (URL("https://speed.cloudflare.com/__up")
            .openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 10_000
            readTimeout = 20_000
            setChunkedStreamingMode(BUFFER_SIZE)
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Content-Type", "application/octet-stream")
        }
        try {
            val buffer = ByteArray(BUFFER_SIZE).also { Random().nextBytes(it) }
            var sent = 0L
            connection.outputStream.use { output ->
                while (sent < bytesEach &&
                    currentCoroutineContext().isActive &&
                    System.nanoTime() < deadlineNanos
                ) {
                    val chunk = minOf(buffer.size.toLong(), bytesEach - sent).toInt()
                    output.write(buffer, 0, chunk)
                    sent += chunk
                    counter.addAndGet(chunk.toLong())
                }
                output.flush()
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IOException("HTTP $code")
            }
            connection.inputStream.use { it.readBytes() }
        } finally {
            connection.disconnect()
        }
    }

    private fun elapsedMs(startNanos: Long): Long =
        (System.nanoTime() - startNanos) / 1_000_000L
}
