package com.example.keepaneyetv.camera

import kotlinx.serialization.Serializable

/**
 * A saved camera. `mainUrl` and `subUrl` are stored without user info (`RtspUrl.withoutUserInfo()`).
 * Both streams use the same [user] and password.
 */
@Serializable
data class CameraConfig(
    val name: String,
    val mainUrl: String,
    val subUrl: String? = null,
    val user: String? = null,
    val encryptedPassword: String? = null,
) {
    override fun toString(): String =
        "CameraConfig(name=$name, mainUrl=$mainUrl, subUrl=$subUrl, user=$user)"
}
