package com.example.keepaneyetv.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.example.keepaneyetv.R
import com.example.keepaneyetv.player.ConnectionState

class OverlayWindow(private val context: Context, cameraName: String) {
    val textureView = TextureView(context)
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private var added = false

    private val placeholder = View(context).apply {
        setBackgroundColor(ContextCompat.getColor(context, R.color.kae_video_placeholder))
    }
    // The views with text are rebuilt by updateTexts() when the language or the camera name changes.
    private var offlineView = OfflineView(context).apply { visibility = View.GONE }
    private var badge = StatusBadgeView(context, cameraName)
    private var footer = footerView(context)
    private var lastState: ConnectionState? = null
    private val video = FrameLayout(context)
    private val root = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

    init {
        val metrics = context.resources.displayMetrics
        // Design 1 px border = 0.75 dp; getDimensionPixelSize gives at least one device pixel.
        val stroke = context.resources.getDimensionPixelSize(R.dimen.kae_overlay_stroke)
        root.background = GradientDrawable().apply {
            cornerRadius = context.resources.getDimension(R.dimen.kae_overlay_radius)
            setColor(ContextCompat.getColor(context, R.color.kae_overlay_card))
            setStroke(stroke, ContextCompat.getColor(context, R.color.kae_stroke))
        }
        root.outlineProvider = ViewOutlineProvider.BACKGROUND
        root.clipToOutline = true
        root.setPadding(stroke, stroke, stroke, stroke)

        val videoWidth = (metrics.widthPixels * WIDTH_FRACTION).toInt() - 2 * stroke
        val match = ViewGroup.LayoutParams.MATCH_PARENT
        video.addView(textureView, FrameLayout.LayoutParams(match, match))
        video.addView(placeholder, FrameLayout.LayoutParams(match, match))
        video.addView(offlineView, FrameLayout.LayoutParams(match, match))
        video.addView(badge, badgeParams())
        root.addView(video, LinearLayout.LayoutParams(videoWidth, videoWidth * 9 / 16))
        root.addView(footer, LinearLayout.LayoutParams(match, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    private fun badgeParams() =
        FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.TOP or Gravity.START
            val inset = context.resources.getDimensionPixelSize(R.dimen.kae_overlay_pill_inset)
            setMargins(inset, inset, inset, inset)
        }

    private fun footerView(ui: Context) = TextView(ui).apply {
        text = ui.getString(R.string.overlay_offline_footer)
        typeface = ResourcesCompat.getFont(ui, R.font.inter)
        setTextSize(TypedValue.COMPLEX_UNIT_PX, resources.getDimension(R.dimen.kae_overlay_caption_text_size))
        setTextColor(ContextCompat.getColor(ui, R.color.kae_text_muted))
        includeFontPadding = false
        setPadding(
            resources.getDimensionPixelSize(R.dimen.kae_footer_padding_horizontal),
            resources.getDimensionPixelSize(R.dimen.kae_footer_padding_vertical),
            resources.getDimensionPixelSize(R.dimen.kae_footer_padding_horizontal),
            resources.getDimensionPixelSize(R.dimen.kae_footer_padding_vertical),
        )
        visibility = View.GONE
    }

    /**
     * Replaces the pill, the offline view and the footer with new ones drawn with [ui] (a context with
     * the app language) and [cameraName]. The window and the texture view stay, so the video keeps playing.
     */
    fun updateTexts(ui: Context, cameraName: String) {
        offlineView.stopTicking()
        video.removeView(offlineView)
        video.removeView(badge)
        root.removeView(footer)
        val match = ViewGroup.LayoutParams.MATCH_PARENT
        offlineView = OfflineView(ui).apply { visibility = View.GONE }
        badge = StatusBadgeView(ui, cameraName)
        footer = footerView(ui)
        // Above the texture view and the placeholder, below the pill.
        video.addView(offlineView, 2, FrameLayout.LayoutParams(match, match))
        video.addView(badge, badgeParams())
        root.addView(footer, LinearLayout.LayoutParams(match, ViewGroup.LayoutParams.WRAP_CONTENT))
        lastState?.let { render(it) }
    }

    fun render(state: ConnectionState) {
        if (!added) return
        lastState = state
        badge.render(state)
        // The texture view stays visible: a hidden TextureView gets no surface and never renders.
        // Opaque views above it hide the video until the first frame and while offline.
        placeholder.visibility = if (state == ConnectionState.Playing) View.GONE else View.VISIBLE
        if (state is ConnectionState.Offline) {
            offlineView.render(state)
            offlineView.visibility = View.VISIBLE
            footer.visibility = View.VISIBLE
        } else {
            offlineView.stopTicking()
            offlineView.visibility = View.GONE
            footer.visibility = View.GONE
        }
    }

    fun show() {
        if (added) return
        val metrics = context.resources.displayMetrics
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            // No FLAG_NOT_TOUCHABLE: TV has no touch input, and that flag caps the window alpha at 0.8 (Android 12+).
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            x = (MARGIN_X_DP * metrics.density).toInt()
            y = (MARGIN_Y_DP * metrics.density).toInt()
        }
        windowManager.addView(root, params)
        added = true
    }

    fun hide() {
        if (!added) return
        offlineView.stopTicking()
        windowManager.removeView(root)
        added = false
    }

    private companion object {
        const val WIDTH_FRACTION = 0.30f
        const val MARGIN_X_DP = 48
        const val MARGIN_Y_DP = 27
    }
}
