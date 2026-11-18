package com.example.keepaneyetv.camera

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class StreamFinderTest {
    private var now = 0L
    private val calls = mutableListOf<String>()

    /** [answers] by path; other paths give NotFound. Each probe takes [probeMs] of fake time. */
    private fun finder(answers: Map<String, ProbeResult>, probeMs: Long = 100) = StreamFinder(
        probe = { _, _, path, _, _, _ ->
            calls += path
            now += probeMs
            answers[path] ?: ProbeResult.NotFound
        },
        now = { now },
        dispatcher = Dispatchers.Unconfined,
    )

    private fun find(f: StreamFinder) = runBlocking { f.find("10.0.0.5", 554, "admin", "pw") }

    private val mains = StreamPathCatalog.paths.map { it.main }

    @Test
    fun triesAllMainsInCatalogOrder() {
        assertEquals(FindResult.NotFound, find(finder(emptyMap())))
        assertEquals(mains, calls)
    }

    @Test
    fun firstFoundMainWinsThenProbesItsSub() {
        val r = find(finder(mapOf(
            "/Streaming/Channels/101" to ProbeResult.Found(listOf("H265")),
            "/Streaming/Channels/102" to ProbeResult.Found(listOf("H264")),
            "/videoMain" to ProbeResult.Found(listOf("H264")),
        )))
        assertEquals(FindResult.Found("/Streaming/Channels/101", "H265", "/Streaming/Channels/102", "H264"), r)
        assertEquals(listOf("/stream1", "/Preview_01_main", "/Streaming/Channels/101", "/Streaming/Channels/102"), calls)
    }

    @Test
    fun subNotFoundGivesMainOnly() {
        val r = find(finder(mapOf("/stream1" to ProbeResult.Found(listOf("H264")))))
        assertEquals(FindResult.Found("/stream1", "H264", null, null), r)
        assertEquals(listOf("/stream1", "/stream2"), calls)
    }

    @Test
    fun rowWithoutSubProbesNoSub() {
        val r = find(finder(mapOf("/ch1/main" to ProbeResult.Found(emptyList()))))
        assertEquals(FindResult.Found("/ch1/main", null, null, null), r)
        assertEquals("/ch1/main", calls.last())
    }

    @Test
    fun unauthorizedFirstStopsEarly() {
        assertEquals(FindResult.WrongCredentials, find(finder(mapOf("/stream1" to ProbeResult.Unauthorized))))
        assertEquals(listOf("/stream1"), calls)
    }

    @Test
    fun unreachableFirstStopsEarly() {
        assertEquals(FindResult.Unreachable, find(finder(mapOf("/stream1" to ProbeResult.Unreachable))))
        assertEquals(listOf("/stream1"), calls)
    }

    @Test
    fun laterUnauthorizedDoesNotStop() {
        val r = find(finder(mapOf(
            "/Preview_01_main" to ProbeResult.Unauthorized,
            "/videoMain" to ProbeResult.Found(listOf("H264")),
        )))
        assertEquals(FindResult.Found("/videoMain", "H264", null, null), r)
    }

    @Test
    fun laterUnauthorizedAndNothingFoundIsWrongCredentials() {
        val r = find(finder(mapOf("/Streaming/Channels/101" to ProbeResult.Unauthorized)))
        assertEquals(FindResult.WrongCredentials, r)
        assertEquals(mains, calls)
    }

    @Test
    fun unauthorizedBeforeTheCapIsWrongCredentials() {
        val f = finder(mapOf("/Preview_01_main" to ProbeResult.Unauthorized), probeMs = 6_000)
        assertEquals(FindResult.WrongCredentials, find(f))
        assertEquals(4, calls.size)
    }

    @Test
    fun totalCapOf20s() {
        val f = finder(emptyMap(), probeMs = 6_000)
        assertEquals(FindResult.NotFound, find(f))
        assertEquals(4, calls.size)
    }

    @Test
    fun probeTimeoutIsTheRestOfTheCap() {
        val timeouts = mutableListOf<Int>()
        val f = StreamFinder(
            probe = { _, _, _, _, _, t -> timeouts += t; now += 9_500; ProbeResult.NotFound },
            now = { now },
            dispatcher = Dispatchers.Unconfined,
        )
        runBlocking { f.find("h", 554, "u", "p") }
        assertEquals(listOf(2000, 2000, 1000), timeouts)
    }

    @Test
    fun displayCodec() {
        assertEquals("H.264", StreamFinder.displayCodec("H264"))
        assertEquals("H.265", StreamFinder.displayCodec("H265"))
        assertEquals("MP4V-ES", StreamFinder.displayCodec("MP4V-ES"))
    }
}
