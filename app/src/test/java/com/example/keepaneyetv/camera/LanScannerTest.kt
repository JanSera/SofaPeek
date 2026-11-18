package com.example.keepaneyetv.camera

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger

class LanScannerTest {
    @Test
    fun slash24() {
        val hosts = LanScanner.hosts("192.168.1.37", 24)
        assertEquals(253, hosts.size)
        assertEquals("192.168.1.1", hosts.first())
        assertEquals("192.168.1.254", hosts.last())
        assertFalse("192.168.1.37" in hosts)
        assertEquals("192.168.1.1" to "192.168.1.254", LanScanner.range("192.168.1.37", 24))
    }

    @Test
    fun slash16IsCappedAtTheTvs24() {
        val hosts = LanScanner.hosts("10.20.5.7", 16)
        assertEquals(253, hosts.size)
        assertEquals("10.20.5.1", hosts.first())
        assertEquals("10.20.5.254", hosts.last())
        assertEquals("10.20.5.1" to "10.20.5.254", LanScanner.range("10.20.5.7", 16))
    }

    @Test
    fun slash30() {
        assertEquals(listOf("192.168.1.10"), LanScanner.hosts("192.168.1.9", 30))
        assertEquals("192.168.1.9" to "192.168.1.10", LanScanner.range("192.168.1.9", 30))
    }

    @Test
    fun ownIpExcludedAtTheEdges() {
        assertEquals("192.168.1.2", LanScanner.hosts("192.168.1.1", 24).first())
        assertEquals("192.168.1.253", LanScanner.hosts("192.168.1.254", 24).last())
    }

    @Test
    fun scanSortsByIpOneEntryPerIpLowestPort() = runBlocking {
        val open = setOf("192.168.1.200" to 8554, "192.168.1.20" to 554, "192.168.1.20" to 8554, "192.168.1.3" to 8554)
        val progress = AtomicInteger()
        val found = LanScanner(connect = { ip, port, _ -> (ip to port) in open }, dispatcher = Dispatchers.Default)
            .scan("192.168.1.37", 24, onProgress = { _, total -> progress.incrementAndGet(); assertEquals(253, total) })
        assertEquals(
            listOf(LanHost("192.168.1.3", 8554), LanHost("192.168.1.20", 554), LanHost("192.168.1.200", 8554)),
            found,
        )
        assertEquals(253, progress.get())
    }

    @Test
    fun atMost32AtOnceWith300msTimeout() = runBlocking {
        val running = AtomicInteger()
        val peak = AtomicInteger()
        val timeouts = Collections.synchronizedSet(mutableSetOf<Int>())
        LanScanner(connect = { _, _, t ->
            timeouts += t
            peak.accumulateAndGet(running.incrementAndGet()) { a, b -> maxOf(a, b) }
            Thread.sleep(2)
            running.decrementAndGet()
            false
        }, dispatcher = Dispatchers.IO).scan("192.168.1.37", 24)
        assertTrue("peak ${peak.get()}", peak.get() <= 32)
        assertEquals(setOf(300), timeouts)
    }
}
