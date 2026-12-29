package com.example.keepaneyetv.detection

object Luma {
    /** Writes `(R + 2G + B) / 4` of each ARGB pixel into [out]. No allocation. [out] must be as large as [argb]. */
    fun fromArgb(argb: IntArray, out: ByteArray) {
        for (i in argb.indices) {
            val p = argb[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            out[i] = ((r + 2 * g + b) shr 2).toByte()
        }
    }
}
