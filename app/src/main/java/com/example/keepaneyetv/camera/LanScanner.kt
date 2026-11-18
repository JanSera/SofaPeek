package com.example.keepaneyetv.camera

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.atomic.AtomicInteger

/** A host that accepted a TCP connection on [port]. */
data class LanHost(val ip: String, val port: Int)

/**
 * Find cameras (M3-T5b): TCP connect to the RTSP ports of every host in the TV's subnet, capped at
 * the /24 that contains the TV. Plain Kotlin, cancellable. Logs nothing.
 */
class LanScanner(
    private val connect: (ip: String, port: Int, timeoutMs: Int) -> Boolean = ::tcpConnect,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /**
     * Hosts that answer, sorted by IP, one entry per IP with the lowest port that answered.
     * [onProgress] gets (hosts done, hosts total); it may be called from any thread.
     */
    suspend fun scan(
        ownAddress: String,
        prefixLength: Int,
        ports: List<Int> = DEFAULT_PORTS,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): List<LanHost> = coroutineScope {
        val hosts = hosts(ownAddress, prefixLength)
        val gate = Semaphore(MAX_PARALLEL)
        val done = AtomicInteger()
        val sortedPorts = ports.sorted()
        hosts.map { ip ->
            async(dispatcher) {
                gate.withPermit {
                    val port = sortedPorts.firstOrNull { connect(ip, it, CONNECT_TIMEOUT_MS) }
                    onProgress(done.incrementAndGet(), hosts.size)
                    port?.let { LanHost(ip, it) }
                }
            }
        }.awaitAll().filterNotNull().sortedBy { toInt(it.ip).toUInt() }
    }

    companion object {
        val DEFAULT_PORTS = listOf(554, 8554)
        const val CONNECT_TIMEOUT_MS = 300
        const val MAX_PARALLEL = 32

        /** First and last host address of the scanned range (the TV itself may be one of them). */
        fun range(ownAddress: String, prefixLength: Int): Pair<String, String> {
            val (first, last) = rangeInts(ownAddress, prefixLength)
            return toIp(first) to toIp(last)
        }

        /** The addresses to scan: the subnet's hosts, at most the /24 that contains the TV, without the TV. */
        fun hosts(ownAddress: String, prefixLength: Int): List<String> {
            val own = toInt(ownAddress)
            val (first, last) = rangeInts(ownAddress, prefixLength)
            return (first.toUInt()..last.toUInt()).map { it.toInt() }.filter { it != own }.map(::toIp)
        }

        private fun rangeInts(ownAddress: String, prefixLength: Int): Pair<Int, Int> {
            require(prefixLength in 0..32) { "prefix" }
            val prefix = maxOf(prefixLength, 24)
            val mask = -1 shl (32 - prefix)
            val network = toInt(ownAddress) and mask
            val broadcast = network or mask.inv()
            // /31 and /32 have no network or broadcast address.
            return if (prefix >= 31) network to broadcast else (network + 1) to (broadcast - 1)
        }

        fun toInt(ip: String): Int {
            val parts = ip.trim().split('.')
            require(parts.size == 4) { "not IPv4" }
            return parts.fold(0) { acc, p ->
                val b = p.toInt()
                require(b in 0..255) { "not IPv4" }
                (acc shl 8) or b
            }
        }

        fun toIp(v: Int): String = "${(v ushr 24) and 255}.${(v ushr 16) and 255}.${(v ushr 8) and 255}.${v and 255}"

        private fun tcpConnect(ip: String, port: Int, timeoutMs: Int): Boolean = try {
            Socket().use { it.connect(InetSocketAddress(ip, port), timeoutMs) }
            true
        } catch (e: IOException) {
            false
        }
    }
}
