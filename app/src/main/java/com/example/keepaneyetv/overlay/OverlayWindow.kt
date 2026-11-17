package com.example.keepaneyetv.overlay

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.example.keepaneyetv.R
import com.example.keepaneyetv.player.ConnectionState
import com.example.keepaneyetv.player.PlayerConstants
import kotlin.math.roundToInt

class OverlayWindow(private val context: Context, cameraName: String) {
    val textureView = TextureView(context)
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private var added = false
    private var corner = OverlayCorner.BOTTOM_RIGHT
    private var size = OverlaySize.M
    private var videoSizeText = ""
    // Same flags on add and on every update. No FLAG_NOT_TOUCHABLE: TV has no touch input,
    // and that flag caps the window alpha at 0.8 (Android 12+).
    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
        PixelFormat.TRANSLUCENT,
    )

    private val placeholder = View(context).apply {
        setBackgroundColor(ContextCompat.getColor(context, R.color.kae_video_placeholder))
    }
    // The views with text are rebuilt by updateTexts() when the language or the camera name changes.
    private var offlineView = OfflineView(context).apply { visibility = View.GONE }
    private var badge = StatusBadgeView(context, cameraName)
    private val speaker = ImageView(context).apply {
        setImageResource(R.drawable.ic_speaker)
        imageTintList = ColorStateList.valueOf(ContextCompat.getColor(context, R.color.kae_text_muted))
    }
    private val vuMeter = VuMeterView(context)
    private var caption = captionView(context)
    private val footer = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(
            resources.getDimensionPixelSize(R.dimen.kae_footer_padding_horizontal),
            resources.getDimensionPixelSize(R.dimen.kae_footer_padding_vertical),
            resources.getDimensionPixelSize(R.dimen.kae_footer_padding_horizontal),
            resources.getDimensionPixelSize(R.dimen.kae_footer_padding_vertical),
        )
    }
    private var lastState: ConnectionState? = null
    private val video = FrameLayout(context)
    private val root = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

    // Design 1 px border = 0.75 dp; getDimensionPixelSize gives at least one device pixel.
    private val stroke = context.resources.getDimensionPixelSize(R.dimen.kae_overlay_stroke)

    init {
        root.background = GradientDrawable().apply {
            cornerRadius = context.resources.getDimension(R.dimen.kae_overlay_radius)
            setColor(ContextCompat.getColor(context, R.color.kae_overlay_card))
            setStroke(stroke, ContextCompat.getColor(context, R.color.kae_stroke))
        }
        root.outlineProvider = ViewOutlineProvider.BACKGROUND
        root.clipToOutline = true
        root.setPadding(stroke, stroke, stroke, stroke)

        val match = ViewGroup.LayoutParams.MATCH_PARENT
        video.addView(textureView, FrameLayout.LayoutParams(match, match))
        video.addView(placeholder, FrameLayout.LayoutParams(match, match))
        video.addView(offlineView, FrameLayout.LayoutParams(match, match))
        video.addView(badge, badgeParams())
        val iconSize = context.resources.getDimensionPixelSize(R.dimen.kae_icon_size_small)
        val gap = context.resources.getDimensionPixelSize(R.dimen.kae_footer_gap)
        val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
        footer.addView(speaker, LinearLayout.LayoutParams(iconSize, iconSize))
        footer.addView(vuMeter, LinearLayout.LayoutParams(wrap, wrap).apply { marginStart = gap })
        footer.addView(caption, LinearLayout.LayoutParams(wrap, wrap))
        root.addView(video, LinearLayout.LayoutParams(0, 0))
        root.addView(footer, LinearLayout.LayoutParams(match, wrap))
        applyVideoSize()
    }

    private fun badgeParams() =
        FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.TOP or Gravity.START
            val inset = context.resources.getDimensionPixelSize(R.dimen.kae_overlay_pill_inset)
            setMargins(inset, inset, inset, inset)
        }

    private fun captionView(ui: Context) = TextView(ui).apply {
        text = ui.getString(R.string.overlay_offline_footer)
        typeface = ResourcesCompat.getFont(ui, R.font.inter)
        setTextSize(TypedValue.COMPLEX_UNIT_PX, resources.getDimension(R.dimen.kae_overlay_caption_text_size))
        setTextColor(ContextCompat.getColor(ui, R.color.kae_text_muted))
        includeFontPadding = false
        visibility = View.GONE
    }

    /**
     * Replaces the pill, the offline view and the footer caption with new ones drawn with [ui] (a context with
     * the app language) and [cameraName]. The window and the texture view stay, so the video keeps playing.
     */
    fun updateTexts(ui: Context, cameraName: String) {
        offlineView.stopTicking()
        video.removeView(offlineView)
        video.removeView(badge)
        footer.removeView(caption)
        val match = ViewGroup.LayoutParams.MATCH_PARENT
        val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
        offlineView = OfflineView(ui).apply { visibility = View.GONE }
        badge = StatusBadgeView(ui, cameraName)
        caption = captionView(ui)
        // Above the texture view and the placeholder, below the pill.
        video.addView(offlineView, 2, FrameLayout.LayoutParams(match, match))
        video.addView(badge, badgeParams())
        footer.addView(caption, LinearLayout.LayoutParams(wrap, wrap))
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
            speaker.visibility = View.GONE
            vuMeter.visibility = View.GONE
            caption.visibility = View.VISIBLE
        } else {
            offlineView.stopTicking()
            offlineView.visibility = View.GONE
            speaker.visibility = View.VISIBLE
            vuMeter.visibility = View.VISIBLE
            caption.visibility = View.GONE
        }
    }

    /** Before show() this only stores the values. After show() it updates the live window. */
    fun applyLayout(corner: OverlayCorner, size: OverlaySize) {
        this.corner = corner
        this.size = size
        applyVideoSize()
        applyGravity()
        if (added) windowManager.updateViewLayout(root, params)
        Log.i(
            PlayerConstants.LOG_TAG,
            "layout corner=${corner.short()} size=$size video=$videoSizeText x=${params.x} y=${params.y}",
        )
    }

    private fun applyVideoSize() {
        val metrics = context.resources.displayMetrics
        val rect = OverlayLayout.videoRect(metrics.widthPixels, metrics.heightPixels, metrics.density, corner, size)
        // The card's outer width is the rect width; the border padding comes out of the video.
        val w = rect.width - 2 * stroke
        val h = w * 9 / 16
        video.layoutParams = LinearLayout.LayoutParams(w, h)
        videoSizeText = "${w}x$h"
    }

    private fun applyGravity() {
        val metrics = context.resources.displayMetrics
        params.gravity = when (corner) {
            OverlayCorner.TOP_LEFT -> Gravity.TOP or Gravity.START
            OverlayCorner.TOP_RIGHT -> Gravity.TOP or Gravity.END
            OverlayCorner.BOTTOM_LEFT -> Gravity.BOTTOM or Gravity.START
            OverlayCorner.BOTTOM_RIGHT -> Gravity.BOTTOM or Gravity.END
        }
        params.x = (OverlayConstants.MARGIN_X_DP * metrics.density).roundToInt()
        params.y = (OverlayConstants.MARGIN_Y_DP * metrics.density).roundToInt()
    }

    private fun OverlayCorner.short() = when (this) {
        OverlayCorner.TOP_LEFT -> "TL"
        OverlayCorner.TOP_RIGHT -> "TR"
        OverlayCorner.BOTTOM_LEFT -> "BL"
        OverlayCorner.BOTTOM_RIGHT -> "BR"
    }

    fun show() {
        if (added) return
        applyGravity()
        windowManager.addView(root, params)
        added = true
        Log.i(PlayerConstants.LOG_TAG, "overlay added")
    }

    fun hide() {
        if (!added) return
        offlineView.stopTicking()
        windowManager.removeView(root)
        added = false
    }
}
