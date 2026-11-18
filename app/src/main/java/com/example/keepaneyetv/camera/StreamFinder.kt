package com.example.keepaneyetv.camera

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

sealed interface FindResult {
    /** Codecs are RTSP encoding names (`H264`), null when the SDP named none. */
    data class Found(val main: String, val mainCodec: String?, val sub: String?, val subCodec: String?) : FindResult
    data object NotFound : FindResult
    data object WrongCredentials : FindResult
    data object Unreachable : FindResult
}

/** Probes one path; same contract as [RtspProbe.describe]. */
typealias PathProbe = (host: String, port: Int, path: String, user: String?, password: String?, timeoutMs: Int) -> ProbeResult

/**
 * Find stream paths (M3-T5b): tries the [StreamPathCatalog] main paths in order on one port.
 * The first found main wins, then its sub path is probed. Stops early when the first answer is
 * `Unauthorized` or `Unreachable`. When no path is found but some path answered `Unauthorized`,
 * the result is `WrongCredentials`. All probes together take at most [TOTAL_CAP_MS] by [now].
 * Plain Kotlin, cancellable; each probe runs on [dispatcher].
 */
class StreamFinder(
    private val probe: PathProbe,
    private val now: () -> Long,
    private val paths: List<StreamPath> = StreamPathCatalog.paths,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    suspend fun find(host: String, port: Int, user: String?, password: String?): FindResult {
        val deadline = now() + TOTAL_CAP_MS
        suspend fun probeOnce(path: String): ProbeResult? {
            val left = deadline - now()
            if (left <= 0) return null
            currentCoroutineContext().ensureActive()
            val r = withContext(dispatcher) { probe(host, port, path, user, password, minOf(left, PROBE_TIMEOUT_MS).toInt()) }
            currentCoroutineContext().ensureActive()
            return r
        }

        var refused = false
        for ((index, row) in paths.withIndex()) {
            val r = probeOnce(row.main) ?: break
            if (index == 0 && r == ProbeResult.Unauthorized) return FindResult.WrongCredentials
            if (index == 0 && r == ProbeResult.Unreachable) return FindResult.Unreachable
            if (r == ProbeResult.Unauthorized) refused = true
            if (r is ProbeResult.Found) {
                val sub = row.sub?.let { probeOnce(it) } as? ProbeResult.Found
                return FindResult.Found(row.main, r.codecs.firstOrNull(), sub?.let { row.sub }, sub?.codecs?.firstOrNull())
            }
        }
        return if (refused) FindResult.WrongCredentials else FindResult.NotFound
    }

    companion object {
        const val TOTAL_CAP_MS = 20_000L
        const val PROBE_TIMEOUT_MS = 2_000L

        /** `H264` → `H.264`, `H265`/`HEVC` → `H.265`, else the name as sent. */
        fun displayCodec(codec: String): String = when (codec.uppercase()) {
            "H264" -> "H.264"
            "H265", "HEVC" -> "H.265"
            else -> codec
        }
    }
}
