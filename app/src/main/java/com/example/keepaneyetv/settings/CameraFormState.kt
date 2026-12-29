package com.example.keepaneyetv.settings

import com.example.keepaneyetv.camera.CameraConfig
import com.example.keepaneyetv.camera.RtspUrl
import com.example.keepaneyetv.camera.RtspUrlError
import com.example.keepaneyetv.camera.RtspUrlResult

enum class CameraFormMode { DETAILS, URL }

enum class FormField { HOST, PORT, MAIN_PATH, SUB_PATH, MAIN_URL, SUB_URL, USER, PASSWORD, NAME }

enum class FormError { NotRtsp, MissingHost, BadPort, Malformed, PasswordRequired, Required }

/**
 * Values of the camera form. Plain Kotlin, immutable: every change returns a copy.
 *
 * Details mode uses [host], [port], [mainPath], [subPath]; URL mode uses [mainUrl], [subUrl].
 * Details mode has one address for both streams, so a sub stream on another host or port
 * can only be edited in URL mode.
 * [keptEncryptedPassword] and [keptPassword] hold the saved password; they are used while the
 * password field is empty. [reEnterPassword] is set when the saved password could not be decrypted.
 */
data class CameraFormState(
    val mode: CameraFormMode = CameraFormMode.DETAILS,
    val host: String = "",
    val port: String = RtspUrl.DEFAULT_PORT.toString(),
    val mainPath: String = "",
    val subPath: String = "",
    val mainUrl: String = "",
    val subUrl: String = "",
    val user: String = "",
    val password: String = "",
    val name: String = "",
    val keptEncryptedPassword: String? = null,
    val keptPassword: String? = null,
    val reEnterPassword: Boolean = false,
    val errors: Map<FormField, FormError> = emptyMap(),
) {
    val hasKeptPassword: Boolean get() = keptEncryptedPassword != null

    /** False in URL mode when details mode could not hold both addresses; [switchMode] then does nothing. */
    val canSwitchToDetails: Boolean
        get() {
            val main = (RtspUrl.parse(mainUrl) as? RtspUrlResult.Ok)?.url ?: return true
            val sub = (RtspUrl.parse(subUrl) as? RtspUrlResult.Ok)?.url ?: return true
            return sameAddress(main, sub)
        }

    fun value(field: FormField): String = when (field) {
        FormField.HOST -> host
        FormField.PORT -> port
        FormField.MAIN_PATH -> mainPath
        FormField.SUB_PATH -> subPath
        FormField.MAIN_URL -> mainUrl
        FormField.SUB_URL -> subUrl
        FormField.USER -> user
        FormField.PASSWORD -> password
        FormField.NAME -> name
    }

    /** Sets one field and clears its error. */
    fun update(field: FormField, value: String): CameraFormState = when (field) {
        FormField.HOST -> copy(host = value)
        FormField.PORT -> copy(port = value)
        FormField.MAIN_PATH -> copy(mainPath = value)
        FormField.SUB_PATH -> copy(subPath = value)
        FormField.MAIN_URL -> copy(mainUrl = value)
        FormField.SUB_URL -> copy(subUrl = value)
        FormField.USER -> copy(user = value)
        FormField.PASSWORD -> copy(password = value)
        FormField.NAME -> copy(name = value)
    }.copy(errors = errors - field)

    /**
     * Moves user info out of a URL field: user and password go into their fields, the URL keeps
     * no user info. Does nothing when the text has no user. When the text is not a valid RTSP URL
     * (for example a `?` in the password), it splits on the last `@` if the rest after that `@` is
     * a valid RTSP URL and the user info has a user and no `/` (else the `@` may be in the path).
     * Text that stays unsplit is shown with [maskUserInfo].
     */
    fun splitUserInfo(field: FormField): CameraFormState {
        val text = value(field)
        val url = (RtspUrl.parse(text) as? RtspUrlResult.Ok)?.url ?: splitInvalid(text) ?: return this
        val u = url.user ?: return this
        return update(field, url.withoutUserInfo()).copy(user = u, password = url.password ?: password)
    }

    /**
     * Switches between details and URL mode, converting the values with [RtspUrl].
     * When the values to convert are invalid, the mode stays and the errors are set.
     * URL mode also stays when the sub URL has its own host or port ([canSwitchToDetails]).
     */
    fun switchMode(): CameraFormState = when (mode) {
        CameraFormMode.DETAILS -> {
            val errs = detailsErrors()
            when {
                host.isBlank() && mainPath.isBlank() ->
                    copy(mode = CameraFormMode.URL, mainUrl = "", subUrl = "", errors = emptyMap())
                errs.isNotEmpty() -> copy(errors = errs)
                else -> {
                    val p = port.trim().toInt()
                    copy(
                        mode = CameraFormMode.URL,
                        mainUrl = ok(RtspUrl.of(host, p, mainPath, null, null)).withoutUserInfo(),
                        subUrl = if (subPath.isBlank()) "" else ok(RtspUrl.of(host, p, subPath, null, null)).withoutUserInfo(),
                        errors = emptyMap(),
                    )
                }
            }
        }
        CameraFormMode.URL -> {
            val s = splitUserInfo(FormField.MAIN_URL).splitUserInfo(FormField.SUB_URL)
            val errs = s.urlErrors()
            when {
                s.mainUrl.isBlank() && s.subUrl.isBlank() ->
                    s.copy(mode = CameraFormMode.DETAILS, host = "", mainPath = "", subPath = "", errors = emptyMap())
                errs.isNotEmpty() -> s.copy(errors = errs)
                !s.canSwitchToDetails -> s.copy(errors = emptyMap())
                else -> {
                    val main = ok(RtspUrl.parse(s.mainUrl))
                    val sub = if (s.subUrl.isBlank()) null else ok(RtspUrl.parse(s.subUrl))
                    s.copy(
                        mode = CameraFormMode.DETAILS,
                        host = main.host,
                        port = main.port.toString(),
                        mainPath = main.path,
                        subPath = sub?.path ?: "",
                        errors = emptyMap(),
                    )
                }
            }
        }
    }

    /** Per-field errors of the current mode. Empty when the form can be tested and saved. */
    fun validate(): Map<FormField, FormError> {
        val errs = if (mode == CameraFormMode.DETAILS) detailsErrors() else urlErrors()
        return if (reEnterPassword && password.isEmpty()) errs + (FormField.PASSWORD to FormError.PasswordRequired) else errs
    }

    /**
     * The values to keep when the activity is recreated; restore them with [restored]. The password
     * is left out. A null entry is a text that could hold one (user info, or a URL that is not valid
     * yet) and is not kept.
     */
    fun toSaved(): List<String?> =
        listOf(mode.name) + SAVED_FIELDS.map { f -> value(f).takeIf { safeToSave(f, it) } }

    /** This state (the initial one) with the values from [toSaved] put back. */
    fun restored(saved: List<String?>): CameraFormState =
        SAVED_FIELDS.zip(saved.drop(1)).fold(copy(mode = CameraFormMode.valueOf(saved.first()!!))) { s, (f, v) ->
            if (v == null) s else s.update(f, v)
        }

    private fun safeToSave(field: FormField, text: String): Boolean = when (field) {
        FormField.HOST -> '@' !in text
        FormField.MAIN_URL, FormField.SUB_URL ->
            text.isBlank() || ('@' !in text && RtspUrl.parse(text) is RtspUrlResult.Ok)
        // A path or a name may hold a `@`, but not a whole URL with one.
        else -> !("://" in text && '@' in text)
    }

    /** Errors that block Find stream paths (details mode): address, port, user and a password are needed. */
    fun findPathErrors(): Map<FormField, FormError> {
        val errs = detailsErrors().toMutableMap()
        if (user.isBlank()) errs[FormField.USER] = FormError.Required
        if (password.isEmpty() && keptPassword == null) errs[FormField.PASSWORD] = FormError.Required
        return errs
    }

    /**
     * Main and sub URL with the user and the password to use (typed, or the kept one).
     * Null when the address fields are invalid. Contains the password: never log it.
     */
    fun connectionUrls(): Pair<RtspUrl, RtspUrl?>? {
        val s = normalized()
        val addrErrors = if (s.mode == CameraFormMode.DETAILS) s.detailsErrors() else s.urlErrors()
        if (addrErrors.isNotEmpty()) return null
        val u = s.user.trim().ifEmpty { null }
        val pw = s.password.ifEmpty { s.keptPassword }
        fun build(base: RtspUrl) = ok(RtspUrl.of(base.host, base.port, base.path, u, pw))
        return if (s.mode == CameraFormMode.DETAILS) {
            val p = s.port.trim().toInt()
            val main = ok(RtspUrl.of(s.host, p, s.mainPath, u, pw))
            val sub = if (s.subPath.isBlank()) null else ok(RtspUrl.of(s.host, p, s.subPath, u, pw))
            main to sub
        } else {
            val main = build(ok(RtspUrl.parse(s.mainUrl)))
            val sub = if (s.subUrl.isBlank()) null else build(ok(RtspUrl.parse(s.subUrl)))
            main to sub
        }
    }

    /**
     * The camera to store, or null when [validate] finds errors. URLs are stored without user info.
     * An empty password field keeps the saved password. [encrypt] may throw (KeyStore failure).
     */
    fun toCameraConfig(encrypt: (String) -> String, defaultName: String): CameraConfig? {
        val s = normalized()
        if (s.validate().isNotEmpty()) return null
        val (main, sub) = s.connectionUrls() ?: return null
        val encrypted = when {
            main.user == null -> null
            s.password.isNotEmpty() -> encrypt(s.password)
            else -> s.keptEncryptedPassword
        }
        return CameraConfig(
            name = s.name.trim().ifEmpty { defaultName },
            mainUrl = main.withoutUserInfo(),
            subUrl = sub?.withoutUserInfo(),
            user = main.user,
            encryptedPassword = encrypted,
        )
    }

    /** In URL mode, user info typed into a URL field moves into the user and password fields. */
    private fun normalized(): CameraFormState =
        if (mode == CameraFormMode.URL) splitUserInfo(FormField.MAIN_URL).splitUserInfo(FormField.SUB_URL) else this

    private fun detailsErrors(): Map<FormField, FormError> {
        val errs = mutableMapOf<FormField, FormError>()
        val p = port.trim().toIntOrNull()?.takeIf { it in 1..65535 }
        if (p == null) errs[FormField.PORT] = FormError.BadPort
        val r = RtspUrl.of(host, p ?: RtspUrl.DEFAULT_PORT, mainPath, null, null)
        if (r is RtspUrlResult.Invalid) errs[FormField.HOST] = r.reason.toFormError()
        return errs
    }

    private fun urlErrors(): Map<FormField, FormError> {
        val errs = mutableMapOf<FormField, FormError>()
        (RtspUrl.parse(mainUrl) as? RtspUrlResult.Invalid)?.let { errs[FormField.MAIN_URL] = it.reason.toFormError() }
        if (subUrl.isNotBlank()) {
            (RtspUrl.parse(subUrl) as? RtspUrlResult.Invalid)?.let { errs[FormField.SUB_URL] = it.reason.toFormError() }
        }
        return errs
    }

    override fun toString(): String = "CameraFormState(mode=$mode, host=$host, port=$port, user=$user)"

    companion object {
        private val SAVED_FIELDS = FormField.entries - FormField.PASSWORD

        /** Fills the form from a saved camera. The password field stays empty. */
        fun fromCameraConfig(config: CameraConfig, decrypt: (String) -> String?): CameraFormState {
            val blob = config.encryptedPassword
            val plain = blob?.let(decrypt)
            val base = CameraFormState(
                user = config.user ?: "",
                name = config.name,
                keptEncryptedPassword = if (plain != null) blob else null,
                keptPassword = plain,
                reEnterPassword = blob != null && plain == null,
            )
            val main = (RtspUrl.parse(config.mainUrl) as? RtspUrlResult.Ok)?.url
                ?: return base.copy(mode = CameraFormMode.URL, mainUrl = config.mainUrl, subUrl = config.subUrl ?: "")
            val sub = config.subUrl?.let { (RtspUrl.parse(it) as? RtspUrlResult.Ok)?.url }
            return base.copy(
                mode = modeFor(main, sub),
                host = main.host,
                port = main.port.toString(),
                mainPath = main.path,
                subPath = sub?.path ?: "",
                mainUrl = main.withoutUserInfo(),
                subUrl = sub?.withoutUserInfo() ?: "",
            )
        }

        /** Prefill from full URLs (debug builds). User and password go into their fields. */
        fun fromUrls(main: String, sub: String): CameraFormState {
            val m = (RtspUrl.parse(main) as? RtspUrlResult.Ok)?.url ?: return CameraFormState()
            val s = (RtspUrl.parse(sub) as? RtspUrlResult.Ok)?.url
            return CameraFormState(
                mode = modeFor(m, s),
                host = m.host,
                port = m.port.toString(),
                mainPath = m.path,
                subPath = s?.path ?: "",
                mainUrl = m.withoutUserInfo(),
                subUrl = s?.withoutUserInfo() ?: "",
                user = m.user ?: "",
                password = m.password ?: "",
            )
        }

        /**
         * URL field text for the box when it is not being edited: user info is shown as `•••`
         * (`rtsp://•••@host/x`), so a password that could not be split never stays visible.
         * For a valid URL the user info ends where [RtspUrl.parse] ends it; otherwise at the last `@`.
         */
        fun maskUserInfo(text: String): String {
            val start = text.indexOf("://").let { if (it < 0) 0 else it + 3 }
            val rest = text.substring(start)
            val at = if (RtspUrl.parse(text) is RtspUrlResult.Ok) {
                rest.substring(0, rest.indexOf('?').let { if (it < 0) rest.length else it }).lastIndexOf('@')
            } else {
                rest.lastIndexOf('@')
            }
            return if (at < 0) text else text.substring(0, start) + "•••" + rest.substring(at)
        }

        /** An invalid URL text split on its last `@`; null when there is no user or the split is ambiguous. */
        private fun splitInvalid(text: String): RtspUrl? {
            val t = text.trim()
            val start = t.indexOf("://").takeIf { it >= 0 }?.plus(3) ?: return null
            val at = t.lastIndexOf('@').takeIf { it >= start } ?: return null
            val info = t.substring(start, at)
            if ('/' in info || info.substringBefore(':').isEmpty()) return null
            val rest = (RtspUrl.parse(t.substring(0, start) + t.substring(at + 1)) as? RtspUrlResult.Ok)?.url ?: return null
            // The parser percent-decodes user and password; `?` is escaped so it does not end the user info.
            val decoded = (RtspUrl.parse("rtsp://${info.replace("?", "%3F")}@h") as? RtspUrlResult.Ok)?.url ?: return null
            return rest.copy(user = decoded.user, password = decoded.password)
        }

        private fun sameAddress(main: RtspUrl, sub: RtspUrl): Boolean =
            main.host.equals(sub.host, ignoreCase = true) && main.port == sub.port

        /** The mode that can show both streams without losing the sub address. */
        private fun modeFor(main: RtspUrl, sub: RtspUrl?): CameraFormMode =
            if (sub == null || sameAddress(main, sub)) CameraFormMode.DETAILS else CameraFormMode.URL

        private fun ok(r: RtspUrlResult): RtspUrl = (r as RtspUrlResult.Ok).url

        private fun RtspUrlError.toFormError(): FormError = when (this) {
            RtspUrlError.NotRtsp -> FormError.NotRtsp
            RtspUrlError.MissingHost -> FormError.MissingHost
            RtspUrlError.BadPort -> FormError.BadPort
            RtspUrlError.Malformed -> FormError.Malformed
        }
    }
}
