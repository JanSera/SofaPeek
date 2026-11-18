package com.example.keepaneyetv.detection

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer

/**
 * Passes 16-bit PCM through unchanged and publishes the RMS level (dBFS) of the latest 50 ms block.
 * Other encodings leave the processor inactive. Runs on the playback thread: no allocation, locks
 * or logging in [queueInput].
 */
@OptIn(UnstableApi::class)
class RmsAudioProcessor(private val nowMs: () -> Long) : BaseAudioProcessor() {
    @Volatile
    private var lastDbfs: Float = DetectionConstants.SOUND_FLOOR_DBFS

    @Volatile
    private var lastBlockAtMs = Long.MIN_VALUE

    /** Level of the latest block, or the floor when no block finished in the last [SOUND_LEVEL_STALE_MS]. */
    fun levelDbfs(nowMs: Long): Float {
        val at = lastBlockAtMs
        if (at == Long.MIN_VALUE || nowMs - at > SOUND_LEVEL_STALE_MS) return DetectionConstants.SOUND_FLOOR_DBFS
        return lastDbfs
    }

    private var sumSquares = 0.0
    private var count = 0
    private var blockSamples = 0

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) return AudioFormat.NOT_SET
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        // AudioProcessingPipeline also calls queueInput with the shared EMPTY_BUFFER to drain output.
        // replaceOutputBuffer(0) then returns that same EMPTY_BUFFER, and put(self) throws.
        if (size == 0) return
        val out = replaceOutputBuffer(size)
        if (blockSamples <= 0) {
            // Invalid format: pass the data through unmetered.
            out.put(inputBuffer)
            out.flip()
            return
        }
        // Media3 PCM is little-endian. Read the bytes directly so the buffer's order() is irrelevant.
        var i = inputBuffer.position()
        val end = i + size - 1
        while (i < end) {
            val s = ((inputBuffer.get(i + 1).toInt() shl 8) or (inputBuffer.get(i).toInt() and 0xFF))
            sumSquares += (s * s).toDouble()
            if (++count >= blockSamples) {
                lastDbfs = Rms.dbfs(sumSquares, count)
                lastBlockAtMs = nowMs()
                sumSquares = 0.0
                count = 0
            }
            i += 2
        }
        out.put(inputBuffer)
        out.flip()
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        sumSquares = 0.0
        count = 0
        blockSamples = blockSamplesFor(inputAudioFormat)
    }

    override fun onReset() {
        sumSquares = 0.0
        count = 0
        blockSamples = 0
        lastDbfs = DetectionConstants.SOUND_FLOOR_DBFS
        lastBlockAtMs = Long.MIN_VALUE
    }

    // 50 ms of samples over all channels. 0 for an invalid format (the level is then not metered).
    private fun blockSamplesFor(format: AudioFormat): Int {
        if (format.sampleRate <= 0 || format.channelCount <= 0) return 0
        return maxOf(1, format.sampleRate / BLOCKS_PER_SECOND) * format.channelCount
    }

    companion object {
        /** Older than this, the level counts as silence. Above 200 ms: the sink is fed in bursts. */
        const val SOUND_LEVEL_STALE_MS = 500L
        private const val BLOCKS_PER_SECOND = 20
    }
}
