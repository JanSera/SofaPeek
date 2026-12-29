package com.example.keepaneyetv.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.example.keepaneyetv.R
import com.example.keepaneyetv.player.CameraError
import com.example.keepaneyetv.player.ConnectionState

/** Offline cover for the video area: icon, error title, reconnect countdown. Created in code only. */
@SuppressLint("ViewConstructor")
class OfflineView(context: Context, cameraName: String) : LinearLayout(context) {
    private val icon = ImageView(context)
    private val name = TextView(context)
    private val title = TextView(context)
    private val countdown = TextView(context)
    private val handler = Handler(Looper.getMainLooper())
    private var retryAtMs: Long? = null
    private var attempt = 0

    private val tick = object : Runnable {
        override fun run() {
            updateCountdown()
            if (retryAtMs != null && isAttachedToWindow) handler.postDelayed(this, TICK_MS)
        }
    }

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER
        setBackgroundColor(ContextCompat.getColor(context, R.color.kae_video_offline))
        val gap = resources.getDimensionPixelSize(R.dimen.kae_offline_gap)
        val iconSize = resources.getDimensionPixelSize(R.dimen.kae_icon_size_large)
        icon.apply {
            setImageResource(R.drawable.ic_wifi_off)
            setColorFilter(ContextCompat.getColor(context, R.color.kae_text_muted))
        }
        addView(icon, LayoutParams(iconSize, iconSize))
        name.apply {
            text = cameraName
            typeface = ResourcesCompat.getFont(context, R.font.inter)
            setTextSize(TypedValue.COMPLEX_UNIT_PX, resources.getDimension(R.dimen.kae_overlay_caption_text_size))
            setTextColor(ContextCompat.getColor(context, R.color.kae_text_muted))
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            includeFontPadding = false
        }
        addView(name, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { topMargin = gap })
        title.apply {
            typeface = ResourcesCompat.getFont(context, R.font.inter_semibold)
            setTextSize(TypedValue.COMPLEX_UNIT_PX, resources.getDimension(R.dimen.kae_overlay_offline_title_text_size))
            setTextColor(ContextCompat.getColor(context, R.color.kae_text))
            gravity = Gravity.CENTER
            includeFontPadding = false
        }
        addView(title, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { topMargin = gap })
        countdown.apply {
            typeface = ResourcesCompat.getFont(context, R.font.inter)
            setTextSize(TypedValue.COMPLEX_UNIT_PX, resources.getDimension(R.dimen.kae_overlay_caption_text_size))
            setTextColor(ContextCompat.getColor(context, R.color.kae_text_muted))
            gravity = Gravity.CENTER
            includeFontPadding = false
        }
        addView(countdown, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { topMargin = gap })
    }

    /** The wifi-off icon is hidden at size S. */
    fun showIcon(show: Boolean) {
        icon.visibility = if (show) View.VISIBLE else View.GONE
    }

    fun render(state: ConnectionState.Offline) {
        title.setText(titleFor(state.error))
        retryAtMs = state.retryAtMs
        attempt = state.attempt
        handler.removeCallbacks(tick)
        updateCountdown()
        if (retryAtMs != null && isAttachedToWindow) handler.postDelayed(tick, TICK_MS)
    }

    fun stopTicking() {
        handler.removeCallbacks(tick)
    }

    private fun updateCountdown() {
        val at = retryAtMs
        if (at == null) {
            countdown.text = ""
            return
        }
        val seconds = ((at - SystemClock.elapsedRealtime() + 999) / 1000).coerceAtLeast(0)
        countdown.text = context.getString(R.string.overlay_offline_reconnecting, seconds.toInt(), attempt)
    }

    override fun onDetachedFromWindow() {
        stopTicking()
        super.onDetachedFromWindow()
    }

    private fun titleFor(error: CameraError): Int = when (error) {
        CameraError.Unreachable -> R.string.overlay_error_unreachable
        CameraError.WrongCredentials -> R.string.overlay_error_wrong_credentials
        CameraError.NotFound -> R.string.overlay_error_not_found
        CameraError.UnsupportedFormat -> R.string.overlay_error_unsupported_format
        CameraError.Refused -> R.string.overlay_error_refused
        CameraError.Unknown -> R.string.overlay_error_unknown
    }

    private companion object {
        const val TICK_MS = 1000L
    }
}
