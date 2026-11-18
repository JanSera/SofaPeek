package com.example.keepaneyetv.detection

import kotlin.math.log10
import kotlin.math.sqrt

object Rms {
    private const val FULL_SCALE_16BIT = 32768.0

    /** Level in dBFS of [count] 16-bit PCM samples whose squares add up to [sumSquares]. */
    fun dbfs(sumSquares: Double, count: Int): Float {
        if (count <= 0 || sumSquares <= 0.0) return DetectionConstants.SOUND_FLOOR_DBFS
        val rms = sqrt(sumSquares / count)
        val db = (20.0 * log10(rms / FULL_SCALE_16BIT)).toFloat()
        return maxOf(db, DetectionConstants.SOUND_FLOOR_DBFS)
    }
}
