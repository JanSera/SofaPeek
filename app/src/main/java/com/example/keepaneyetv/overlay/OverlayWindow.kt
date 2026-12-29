package com.example.keepaneyetv.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.TextUtils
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
import com.example.keepaneyetv.BuildConfig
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
    private var offlineView = OfflineView(context, cameraName).apply { visibility = View.GONE }
    private var badge = StatusBadgeView(context, cameraName)
    private var eventBadge = EventBadgeView(context)
    private val pulse = PulseBorderView(context)
    private var eventSource: TriggerSource? = null
    // Transparent margin around the card for the event ring. The window is this much larger on every side
    // and applyGravity moves it out by the same amount, so the card never moves.
    private val ringPad = context.resources.getDimensionPixelSize(R.dimen.kae_event_ring_max)
    private val speaker = ImageView(context).apply {
        setImageResource(R.drawable.ic_speaker)
        imageTintList = ColorStateList.valueOf(ContextCompat.getColor(context, R.color.kae_text_muted))
    }
    private val vuMeter = VuMeterView(context)
    private var ui = context
    private var caption = captionView(context)
    // Caption state: the text is chosen in updateCaption(); captionRes avoids setting the same text again.
    private var watchSound = false
    private var watchMotion = false
    private var audioCaption = false
    private var captionRes = 0
    // Debug builds only: dBFS, threshold and motion ratio, redrawn a few times per second.
    private val debugText: TextView? = if (BuildConfig.DEBUG) {
        TextView(context).apply {
            typeface = ResourcesCompat.getFont(context, R.font.inter)
            setTextSize(TypedValue.COMPLEX_UNIT_PX, resources.getDimension(R.dimen.kae_overlay_caption_text_size))
            setTextColor(ContextCompat.getColor(context, R.color.kae_text_muted))
            includeFontPadding = false
            gravity = Gravity.END
        }
    } else {
        null
    }
    private var debugAtMs = 0L
    private var debugShown = Long.MIN_VALUE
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
    private var showName = true
    private var showStatus = true
    private var showMeter = true
    private val video = FrameLayout(context)
    private val content = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private val dotView = DotView(context).apply { visibility = View.GONE }
    private val hint = TextView(context).apply {
        setText(R.string.overlay_dot_hint)
        typeface = ResourcesCompat.getFont(context, R.font.inter)
        setTextSize(TypedValue.COMPLEX_UNIT_PX, resources.getDimension(R.dimen.kae_dot_hint_text_size))
        setTextColor(ContextCompat.getColor(context, R.color.kae_text_muted))
        includeFontPadding = false
        val padH = resources.getDimensionPixelSize(R.dimen.kae_pill_padding_horizontal)
        val padV = resources.getDimensionPixelSize(R.dimen.kae_pill_padding_vertical)
        setPadding(padH, padV, padH, padV)
        val pill = GradientDrawable().apply {
            setColor(ContextCompat.getColor(context, R.color.kae_overlay_pill))
        }
        background = pill
        addOnLayoutChangeListener { _, _, top, _, bottom, _, _, _, _ -> pill.cornerRadius = (bottom - top) / 2f }
        visibility = View.GONE
    }
    // The card (full window or dot). The window view is windowRoot: card plus the dot hint pill.
    private val root = FrameLayout(context)
    // FrameLayout re-measures MATCH_PARENT children with the final size only when there are two or more.
    // The pulse view is the only one, so the host measures it to its own size after its own measure.
    private val cardHost = object : FrameLayout(context) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
            pulse.measure(
                View.MeasureSpec.makeMeasureSpec(measuredWidth, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(measuredHeight, View.MeasureSpec.EXACTLY),
            )
        }
    }
    private val windowRoot = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        // Overlay geometry is absolute: the dot hint stays on the inner side and the footer order does not flip in RTL.
        layoutDirection = View.LAYOUT_DIRECTION_LTR
        gravity = Gravity.CENTER_VERTICAL
    }
    private val handler = Handler(Looper.getMainLooper())
    private val hideHint = Runnable {
        hint.visibility = View.GONE
        pushLayout()
    }
    private var collapsed = false
    // Size of the decoded picture, 0 until the player reports it.
    private var videoWidth = 0
    private var videoHeight = 0
    private var pixelRatio = 1f
    private val cardBackground: GradientDrawable

    val isCollapsed: Boolean get() = collapsed

    // Design 1 px border = 0.75 dp; getDimensionPixelSize gives at least one device pixel.
    private val stroke = context.resources.getDimensionPixelSize(R.dimen.kae_overlay_stroke)

    /** Called on the main thread when the window manager refuses an add or update. */
    var onWindowRefused: (() -> Unit)? = null

    /** Returns false when the window manager refused the update (the window is then removed). */
    private fun pushLayout(): Boolean {
        if (!added) return true
        try {
            windowManager.updateViewLayout(windowRoot, params)
        } catch (e: WindowManager.BadTokenException) {
            updateRefused()
            return false
        } catch (e: SecurityException) {
            updateRefused()
            return false
        } catch (e: IllegalArgumentException) {
            updateRefused()
            return false
        }
        return true
    }

    private fun updateRefused() {
        // added = false would make hide() skip removeView, so drop the client window here.
        try {
            windowManager.removeViewImmediate(windowRoot)
        } catch (e: IllegalArgumentException) {
            // Already gone.
        }
        refused()
    }

    private fun refused() {
        added = false
        onWindowRefused?.invoke()
    }

    init {
        cardBackground = GradientDrawable().apply {
            cornerRadius = context.resources.getDimension(R.dimen.kae_overlay_radius)
            setColor(ContextCompat.getColor(context, R.color.kae_overlay_card))
            setStroke(stroke, ContextCompat.getColor(context, R.color.kae_stroke))
        }
        root.background = cardBackground
        root.outlineProvider = ViewOutlineProvider.BACKGROUND
        root.clipToOutline = true
        root.setPadding(stroke, stroke, stroke, stroke)

        val match = ViewGroup.LayoutParams.MATCH_PARENT
        // Opaque bars beside a picture that is not 16:9; the card itself is slightly see-through.
        video.setBackgroundColor(ContextCompat.getColor(context, R.color.kae_bg_deep))
        video.addView(textureView, FrameLayout.LayoutParams(match, match))
        video.addView(placeholder, FrameLayout.LayoutParams(match, match))
        video.addView(offlineView, FrameLayout.LayoutParams(match, match))
        video.addView(badge, badgeParams())
        video.addView(eventBadge, eventBadgeParams())
        debugText?.let { video.addView(it, debugParams(it)) }
        val iconSize = context.resources.getDimensionPixelSize(R.dimen.kae_icon_size_small)
        val gap = context.resources.getDimensionPixelSize(R.dimen.kae_footer_gap)
        val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
        footer.addView(speaker, LinearLayout.LayoutParams(iconSize, iconSize))
        footer.addView(vuMeter, LinearLayout.LayoutParams(wrap, wrap).apply { marginStart = gap })
        footer.addView(caption, captionParams())
        content.addView(video, LinearLayout.LayoutParams(0, 0))
        content.addView(footer, LinearLayout.LayoutParams(match, wrap))
        val dotSize = context.resources.getDimensionPixelSize(R.dimen.kae_dot_size)
        root.addView(content, FrameLayout.LayoutParams(wrap, wrap, Gravity.CENTER))
        root.addView(dotView, FrameLayout.LayoutParams(dotSize, dotSize, Gravity.CENTER))
        cardHost.addView(root, FrameLayout.LayoutParams(wrap, wrap).apply { setMargins(ringPad, ringPad, ringPad, ringPad) })
        cardHost.addView(pulse, FrameLayout.LayoutParams(match, match))
        windowRoot.addView(cardHost, LinearLayout.LayoutParams(wrap, wrap))
        windowRoot.addView(hint, LinearLayout.LayoutParams(wrap, wrap))
        applyVideoSize()
        placeHint()
    }

    private fun badgeParams() =
        FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.BOTTOM or Gravity.START
            val inset = context.resources.getDimensionPixelSize(R.dimen.kae_overlay_pill_inset)
            setMargins(inset, inset, inset, inset)
        }

    private fun eventBadgeParams() =
        FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.TOP or Gravity.END
            val inset = context.resources.getDimensionPixelSize(R.dimen.kae_overlay_pill_inset)
            setMargins(inset, inset, inset, inset)
        }

    // Bottom-right of the video: the clock is top-left, the status pill bottom-left, the event badge top-right.
    // Fixed size from the widest text, so a text change never relayouts the window.
    private fun debugParams(view: TextView): FrameLayout.LayoutParams {
        val width = Math.ceil(view.paint.measureText(ui.getString(R.string.overlay_debug_level, -96, -36, 100f)).toDouble()).toInt()
        val height = view.paint.getFontMetricsInt(null)
        return FrameLayout.LayoutParams(width, height).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            val inset = context.resources.getDimensionPixelSize(R.dimen.kae_overlay_pill_inset)
            setMargins(inset, inset, inset, inset)
        }
    }

    // Takes the free width of the footer and is right-aligned in it.
    private fun captionParams() = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)

    private fun captionView(ui: Context) = TextView(ui).apply {
        gravity = Gravity.END
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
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
        this.ui = ui
        captionRes = 0
        offlineView.stopTicking()
        video.removeView(offlineView)
        video.removeView(badge)
        video.removeView(eventBadge)
        footer.removeView(caption)
        val match = ViewGroup.LayoutParams.MATCH_PARENT
        offlineView = OfflineView(ui, cameraName).apply {
            visibility = View.GONE
            showIcon(size != OverlaySize.S)
        }
        badge = StatusBadgeView(ui, cameraName)
        eventBadge = EventBadgeView(ui)
        badge.showParts(showName, showStatus)
        caption = captionView(ui)
        hint.text = ui.getString(R.string.overlay_dot_hint)
        // Above the texture view and the placeholder, below the pill.
        video.addView(offlineView, 2, FrameLayout.LayoutParams(match, match))
        video.addView(badge, badgeParams())
        video.addView(eventBadge, eventBadgeParams())
        footer.addView(caption, captionParams())
        lastState?.let { render(it) }
        updateFooter()
        applyEvent()
    }

    /** Element toggles. */
    fun applyElements(name: Boolean, status: Boolean, meter: Boolean) {
        showName = name
        showStatus = status
        showMeter = meter
        badge.showParts(name, status)
        updateFooter()
    }

    /** Which detection the caption names. The caption follows the settings. */
    fun setWatching(sound: Boolean, motion: Boolean) {
        if (sound == watchSound && motion == watchMotion) return
        watchSound = sound
        watchMotion = motion
        updateFooter()
    }

    /** "Audio on for this event". */
    fun setAudioCaption(on: Boolean) {
        if (on == audioCaption) return
        audioCaption = on
        updateFooter()
    }

    private fun updateCaption(offline: Boolean) {
        val res = when {
            offline -> R.string.overlay_offline_footer
            audioCaption -> R.string.overlay_caption_audio_event
            watchSound && watchMotion -> R.string.overlay_caption_sound_motion
            watchSound -> R.string.overlay_caption_sound
            watchMotion -> R.string.overlay_caption_motion
            else -> 0
        }
        if (res == captionRes) return
        captionRes = res
        caption.text = if (res == 0) "" else ui.getString(res)
    }

    // The only place that sets the footer, speaker, meter and caption visibility.
    private fun updateFooter() {
        val offline = lastState is ConnectionState.Offline
        val meter = showMeter && !offline
        updateCaption(offline)
        val hasCaption = captionRes != 0
        speaker.visibility = if (meter) View.VISIBLE else View.GONE
        vuMeter.visibility = if (meter) View.VISIBLE else View.GONE
        caption.visibility = if (hasCaption) View.VISIBLE else View.GONE
        // Hidden when all window elements are off (or collapsed). An empty bar (no meter, no caption) is hidden too.
        val anyElement = showMeter || showName || showStatus
        footer.visibility = if (!collapsed && (offline || (anyElement && (meter || hasCaption)))) View.VISIBLE else View.GONE
    }

    /** Debug builds only: current level, threshold and motion ratio in percent, at most 4 times per second and only when the text changes. */
    fun setDebugLevel(dbfs: Float, thresholdDbfs: Float, motionRatio: Float) {
        val view = debugText ?: return
        val now = SystemClock.elapsedRealtime()
        if (now - debugAtMs < DEBUG_INTERVAL_MS) return
        debugAtMs = now
        val level = dbfs.roundToInt()
        val threshold = thresholdDbfs.roundToInt()
        val permille = (motionRatio * 1000).roundToInt()
        val key = (level * 1000 + threshold).toLong() * 10_000 + permille
        if (key == debugShown) return
        debugShown = key
        view.text = ui.getString(R.string.overlay_debug_level, level, threshold, permille / 10f)
    }

    /** Latest sound level for the VU meter. Cheap: the meter redraws only when the lit bar count changes. */
    fun setSoundLevel(dbfs: Float) {
        vuMeter.setLevel(dbfs)
    }

    /** The active event source, or null for no event. Kept while collapsed or offline and shown again after. */
    fun setEvent(source: TriggerSource?) {
        if (source == eventSource) return
        eventSource = source
        applyEvent()
    }

    // The only place that sets the event visuals: none while collapsed (dot) or offline.
    private fun applyEvent() {
        val on = eventSource != null && !collapsed && lastState !is ConnectionState.Offline
        pulse.setActive(on)
        eventBadge.show(if (on) eventSource else null)
        vuMeter.setEvent(on)
        speaker.imageTintList = ColorStateList.valueOf(
            ContextCompat.getColor(context, if (on) R.color.kae_event else R.color.kae_text_muted),
        )
    }

    fun render(state: ConnectionState) {
        if (!added) return
        lastState = state
        dotView.render(state)
        badge.render(state)
        // The texture view stays visible: a hidden TextureView gets no surface and never renders.
        // Opaque views above it hide the video until the first frame and while offline.
        placeholder.visibility = if (state == ConnectionState.Playing) View.GONE else View.VISIBLE
        if (state is ConnectionState.Offline) {
            offlineView.render(state)
            offlineView.visibility = View.VISIBLE
        } else {
            offlineView.stopTicking()
            offlineView.visibility = View.GONE
        }
        updateFooter()
        applyEvent()
    }

    /** Before show() this only stores the values. After show() it updates the live window. */
    fun applyLayout(corner: OverlayCorner, size: OverlaySize) {
        this.corner = corner
        this.size = size
        offlineView.showIcon(size != OverlaySize.S)
        if (!collapsed) applyVideoSize()
        applyGravity()
        placeHint()
        if (!pushLayout()) return
        logLayout()
    }

    private fun logLayout() {
        val metrics = context.resources.displayMetrics
        val rect = OverlayLayout.videoRect(metrics.widthPixels, metrics.heightPixels, metrics.density, corner, size)
        Log.i(
            PlayerConstants.LOG_TAG,
            "layout corner=${corner.short()} size=$size video=${rect.width}x${rect.height} " +
                "x=${params.x + ringPad} y=${params.y + ringPad}" + if (collapsed) " dot" else "",
        )
    }

    /** Shrinks the same window to the dot. The texture view stays attached and visible at 2x2 px. */
    fun collapse() {
        if (collapsed) return
        collapsed = true
        video.layoutParams = LinearLayout.LayoutParams(DOT_TEXTURE_PX, DOT_TEXTURE_PX)
        val match = ViewGroup.LayoutParams.MATCH_PARENT
        textureView.layoutParams = FrameLayout.LayoutParams(match, match)
        updateFooter()
        applyEvent()
        root.background = null
        root.clipToOutline = false
        root.setPadding(0, 0, 0, 0)
        dotView.visibility = View.VISIBLE
        hint.visibility = View.VISIBLE
        handler.removeCallbacks(hideHint)
        if (!pushLayout()) return
        handler.postDelayed(hideHint, OverlayConstants.DOT_HINT_MS)
        Log.i(PlayerConstants.LOG_TAG, "dot collapsed corner=${corner.short()}")
    }

    /** Restores the full window at the current corner and size. */
    fun expand() {
        if (!collapsed) return
        collapsed = false
        handler.removeCallbacks(hideHint)
        hint.visibility = View.GONE
        dotView.visibility = View.GONE
        root.background = cardBackground
        root.clipToOutline = true
        root.setPadding(stroke, stroke, stroke, stroke)
        updateFooter()
        applyEvent()
        applyVideoSize()
        if (!pushLayout()) return
        logLayout()
        Log.i(PlayerConstants.LOG_TAG, "dot expanded corner=${corner.short()}")
    }

    // The hint sits on the inner side of the dot: right of it for left corners, left of it for right corners.
    private fun placeHint() {
        val left = corner == OverlayCorner.TOP_LEFT || corner == OverlayCorner.BOTTOM_LEFT
        val gap = context.resources.getDimensionPixelSize(R.dimen.kae_dot_hint_gap)
        windowRoot.removeView(hint)
        hint.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        ).apply {
            // The card host has ringPad of transparent margin on the inner side too: take it off the gap.
            val m = gap - ringPad
            if (left) marginStart = m else marginEnd = m
        }
        windowRoot.addView(hint, if (left) 1 else 0)
    }

    /** Size of the decoded picture. It is fitted into the 16:9 video area; the card does not change. */
    fun setVideoSize(width: Int, height: Int, pixelWidthHeightRatio: Float) {
        videoWidth = width
        videoHeight = height
        pixelRatio = pixelWidthHeightRatio
        if (!collapsed) fitTexture()
    }

    // The card's outer width is the rect width; the border padding comes out of the video.
    private fun videoAreaWidth(): Int {
        val metrics = context.resources.displayMetrics
        val rect = OverlayLayout.videoRect(metrics.widthPixels, metrics.heightPixels, metrics.density, corner, size)
        return rect.width - 2 * stroke
    }

    // Sizes the texture view itself, so the bars beside it are not part of its bitmap (motion detection).
    private fun fitTexture() {
        val w = videoAreaWidth()
        val fit = OverlayLayout.fitVideo(w, w * 9 / 16, videoWidth, videoHeight, pixelRatio)
        textureView.layoutParams = FrameLayout.LayoutParams(fit.width, fit.height, Gravity.CENTER)
    }

    private fun applyVideoSize() {
        val w = videoAreaWidth()
        val h = w * 9 / 16
        fitTexture()
        video.layoutParams = LinearLayout.LayoutParams(w, h)
        // The footer is exactly as wide as the video: a long caption is cut, it never widens the card.
        footer.layoutParams = LinearLayout.LayoutParams(w, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    // The user picks a screen corner, so left and right do not follow the text direction.
    @SuppressLint("RtlHardcoded")
    private fun applyGravity() {
        val metrics = context.resources.displayMetrics
        params.gravity = when (corner) {
            OverlayCorner.TOP_LEFT -> Gravity.TOP or Gravity.LEFT
            OverlayCorner.TOP_RIGHT -> Gravity.TOP or Gravity.RIGHT
            OverlayCorner.BOTTOM_LEFT -> Gravity.BOTTOM or Gravity.LEFT
            OverlayCorner.BOTTOM_RIGHT -> Gravity.BOTTOM or Gravity.RIGHT
        }
        // The window has ringPad of transparent margin around the card: move it out so the card stays put.
        params.x = (OverlayConstants.MARGIN_X_DP * metrics.density).roundToInt() - ringPad
        params.y = (OverlayConstants.MARGIN_Y_DP * metrics.density).roundToInt() - ringPad
    }

    private fun OverlayCorner.short() = when (this) {
        OverlayCorner.TOP_LEFT -> "TL"
        OverlayCorner.TOP_RIGHT -> "TR"
        OverlayCorner.BOTTOM_LEFT -> "BL"
        OverlayCorner.BOTTOM_RIGHT -> "BR"
    }

    /** Returns false if the window manager refused the window. The refusal is also reported to onWindowRefused. */
    fun show(): Boolean {
        if (added) return true
        applyGravity()
        try {
            windowManager.addView(windowRoot, params)
        } catch (e: WindowManager.BadTokenException) {
            refused()
            return false
        } catch (e: SecurityException) {
            refused()
            return false
        } catch (e: IllegalArgumentException) {
            refused()
            return false
        }
        added = true
        Log.i(PlayerConstants.LOG_TAG, "overlay added")
        return true
    }

    fun hide() {
        handler.removeCallbacks(hideHint)
        offlineView.stopTicking()
        if (!added) return
        try {
            windowManager.removeView(windowRoot)
        } catch (e: IllegalArgumentException) {
            // Already gone.
        }
        added = false
    }

    private companion object {
        const val DOT_TEXTURE_PX = 2
        const val DEBUG_INTERVAL_MS = 250L
    }
}
