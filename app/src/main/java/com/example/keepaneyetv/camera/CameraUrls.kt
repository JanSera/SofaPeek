package com.example.keepaneyetv.camera

import com.example.keepaneyetv.settings.StreamQuality

/** Builds the player URLs for a saved camera. Plain Kotlin. The result holds the password. */
object CameraUrls {
    sealed interface Result

    /** [fallback] is the decode fallback (sub stream on HIGH); [fallbackLabel] is null without one. */
    data class Urls(
        val primary: String,
        val fallback: String?,
        val primaryLabel: String,
        val fallbackLabel: String?,
    ) : Result {
        override fun toString(): String = "Urls(primary=$primaryLabel, fallback=$fallbackLabel)"
    }

    data object PasswordUnreadable : Result

    /** A stored URL does not parse. Not expected: the form validates before saving. */
    data object InvalidUrl : Result

    const val MAIN = "main"
    const val SUB = "sub"

    /**
     * LOW: sub if set, else main, no fallback. HIGH: main, with the sub as decode fallback.
     * [decrypt] returns null when the stored password cannot be read.
     */
    fun build(config: CameraConfig, quality: StreamQuality, decrypt: (String) -> String?): Result {
        val password = config.encryptedPassword?.let { decrypt(it) ?: return PasswordUnreadable }
        val main = full(config.mainUrl, config.user, password) ?: return InvalidUrl
        val subStored = config.subUrl?.takeIf { it.isNotBlank() }
        val sub = subStored?.let { full(it, config.user, password) ?: return InvalidUrl }
        return when {
            quality == StreamQuality.HIGH -> Urls(main, sub, MAIN, sub?.let { SUB })
            sub != null -> Urls(sub, null, SUB, null)
            else -> Urls(main, null, MAIN, null)
        }
    }

    private fun full(stored: String, user: String?, password: String?): String? {
        val url = (RtspUrl.parse(stored) as? RtspUrlResult.Ok)?.url ?: return null
        return url.copy(user = user, password = password).toUrlString()
    }
}
