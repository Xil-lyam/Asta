package com.jarvis.assistant.ui

import android.accessibilityservice.AccessibilityService
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import com.jarvis.assistant.R
import com.jarvis.assistant.Settings
import com.jarvis.assistant.service.JarvisService
import com.jarvis.assistant.service.JarvisService.Companion.Phase
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

/**
 * A small floating orb shown over other apps while you are not in Jarvis. Tap it to talk (it switches Jarvis on
 * first if it is off), tap again to cancel; drag it anywhere and it settles against the nearest side; hold it to
 * open Jarvis. It steps aside while phone control works, so it never sits under a tap, and it is hidden on the
 * lock screen and inside the Jarvis app. Turned on or off in Settings.
 *
 * Drawn as an accessibility overlay, like the task island, so it needs no extra permission. Main thread only.
 */
class FloatingBubble(private val service: AccessibilityService) {

    private val wm = service.getSystemService(WindowManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private val density = service.resources.displayMetrics.density
    private val settings = Settings(service)
    private var view: OrbView? = null
    private var params: WindowManager.LayoutParams? = null
    private var snap: ValueAnimator? = null

    /** The app in front, as last reported by the accessibility service (null until known). */
    @Volatile var foreground: String? = null

    /** Set when the screen goes off and cleared on unlock, so the bubble never shows on the lock screen. */
    @Volatile var awaitingUnlock = false

    private val size get() = (SIZE_DP * density).toInt()
    private val rest = Runnable { view?.animate()?.alpha(RESTING_ALPHA)?.setDuration(400)?.start() }
    private val refreshNow = Runnable { apply() }

    val isShowing get() = view != null

    /** Shows or hides the bubble to match the setting, the app in front, the lock screen and what Jarvis is doing. */
    fun refresh() {
        main.removeCallbacks(refreshNow)
        main.post(refreshNow)
    }

    private fun apply() {
        val locked = awaitingUnlock || service.getSystemService(KeyguardManager::class.java).isKeyguardLocked
        val phase = if (JarvisService.running) JarvisService.phase else Phase.OFF
        if (!shouldShow(settings.showBubble, locked, foreground, service.packageName, phase)) { hide(); return }
        val v = view ?: create() ?: return
        v.mode = phase
    }

    fun hide() {
        val v = view ?: return
        view = null
        params = null
        snap?.cancel()
        main.removeCallbacks(rest)
        v.animate().scaleX(0.3f).scaleY(0.3f).alpha(0f).setDuration(160)
            .withEndAction { runCatching { wm.removeView(v) } }.start()
    }

    // ---- Taps ----

    private fun onTap() {
        val phase = if (JarvisService.running) JarvisService.phase else Phase.OFF
        when (phase) {
            Phase.LISTENING, Phase.WORKING -> service.startService(Intent(service, JarvisService::class.java).setAction(JarvisService.ACTION_STOP_TASK))
            else -> {
                if (!runCatching { JarvisService.start(service, JarvisService.ACTION_LISTEN) }.getOrDefault(false)) { openApp(); return }
                // Some phones refuse to start the microphone from the background; then the app starts it.
                if (phase == Phase.OFF) main.postDelayed({ if (!JarvisService.running) openApp() }, 2500)
            }
        }
    }

    private fun openApp() {
        runCatching {
            service.startActivity(Intent(service, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    // ---- Window ----

    @SuppressLint("ClickableViewAccessibility")
    private fun create(): OrbView? {
        val v = OrbView(service)
        v.contentDescription = service.getString(R.string.bubble_description)
        val metrics = service.resources.displayMetrics
        val p = WindowManager.LayoutParams(
            size, size,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = if (settings.bubbleOnLeft) 0 else metrics.widthPixels - size
            y = (settings.bubbleY * metrics.heightPixels).toInt().coerceIn(0, maxOf(0, metrics.heightPixels - size))
            title = "Asta bubble"
        }
        v.setOnTouchListener(Dragger(v, p))
        return try {
            wm.addView(v, p)
            v.scaleX = 0.3f; v.scaleY = 0.3f; v.alpha = 0f
            v.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(320).setInterpolator(SpringInterpolator(0.6f)).start()
            view = v
            params = p
            main.postDelayed(rest, RESTING_AFTER_MS)
            v
        } catch (e: Exception) {
            null // e.g. the accessibility service was just turned off
        }
    }

    /** Moves the bubble with your finger; a short touch without moving is a tap, a long one opens Jarvis. */
    private inner class Dragger(private val v: View, private val p: WindowManager.LayoutParams) : View.OnTouchListener {
        private val slop = ViewConfiguration.get(service).scaledTouchSlop
        private var downX = 0f
        private var downY = 0f
        private var startX = 0
        private var startY = 0
        private var dragging = false
        private var longPressed = false
        private val longPress = Runnable { longPressed = true; v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); openApp() }

        override fun onTouch(view: View, e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    snap?.cancel()
                    main.removeCallbacks(rest)
                    v.animate().alpha(1f).scaleX(0.92f).scaleY(0.92f).setDuration(90).start()
                    downX = e.rawX; downY = e.rawY; startX = p.x; startY = p.y
                    dragging = false; longPressed = false
                    main.postDelayed(longPress, ViewConfiguration.getLongPressTimeout().toLong())
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX
                    val dy = e.rawY - downY
                    if (!dragging && (abs(dx) > slop || abs(dy) > slop) && !longPressed) {
                        dragging = true
                        main.removeCallbacks(longPress)
                    }
                    if (dragging) {
                        p.x = startX + dx.toInt()
                        p.y = startY + dy.toInt()
                        runCatching { wm.updateViewLayout(v, p) }
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    main.removeCallbacks(longPress)
                    v.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
                    if (dragging) settle(v, p)
                    else if (!longPressed && e.actionMasked == MotionEvent.ACTION_UP) { v.performClick(); onTap() }
                    main.postDelayed(rest, RESTING_AFTER_MS)
                }
            }
            return true
        }
    }

    /** Slides the bubble to the nearest side and remembers where it is. */
    private fun settle(v: View, p: WindowManager.LayoutParams) {
        val metrics = service.resources.displayMetrics
        val (x, y) = settledPosition(p.x, p.y, size, metrics.widthPixels, metrics.heightPixels)
        settings.bubbleOnLeft = x == 0
        settings.bubbleY = y.toFloat() / metrics.heightPixels
        val fromX = p.x
        val fromY = p.y
        snap = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 260
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                val f = it.animatedValue as Float
                p.x = (fromX + (x - fromX) * f).toInt()
                p.y = (fromY + (y - fromY) * f).toInt()
                if (view === v) runCatching { wm.updateViewLayout(v, p) }
            }
            start()
        }
    }

    /** The bubble itself: the launcher icon's night glass with its dot and voice bars, dimmed while Asta is off. */
    class OrbView(context: Context) : View(context) {
        var mode: Phase = Phase.IDLE
            set(value) { if (field != value) { field = value; invalidate() } }

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
        private val start = SystemClock.uptimeMillis()

        override fun onDraw(canvas: Canvas) {
            val cx = width / 2f
            val cy = height / 2f
            val full = min(width, height) / 2f
            val listening = mode == Phase.LISTENING
            val t = (SystemClock.uptimeMillis() - start) / 1000f
            val pulse = if (listening) (sin(t * 5f) + 1f) / 2f else 0f
            val r = full * (0.76f + 0.04f * pulse)
            val off = mode == Phase.OFF

            // Shadow, so it stands out on light and dark wallpapers alike.
            paint.shader = RadialGradient(cx, cy + r * 0.12f, r * 1.3f, intArrayOf(0x66000000, 0x00000000), floatArrayOf(0.6f, 1f), Shader.TileMode.CLAMP)
            canvas.drawCircle(cx, cy + r * 0.12f, r * 1.3f, paint)

            // Night-blue glass.
            paint.shader = LinearGradient(cx - r, cy - r, cx + r, cy + r, Color.rgb(28, 66, 140), Color.rgb(5, 9, 28), Shader.TileMode.CLAMP)
            canvas.drawCircle(cx, cy, r, paint)
            paint.shader = null
            line.strokeWidth = r * 0.05f
            line.color = Color.argb(if (off) 80 else 150, 214, 235, 255)
            canvas.drawCircle(cx, cy, r - line.strokeWidth / 2, line)

            // The island's dot and voice bars; the bars move while listening.
            val u = r / 31f
            paint.color = if (off) Color.argb(130, 140, 196, 255) else Color.rgb(140, 196, 255)
            canvas.drawCircle(cx - 15f * u, cy, 7f * u, paint)
            line.strokeWidth = 3.5f * u
            line.color = Color.argb(if (off) 130 else 255, 244, 247, 255)
            for ((i, half) in floatArrayOf(4f, 9f, 6f, 2f).withIndex()) {
                val h = half * u * if (listening) 0.6f + 0.6f * abs(sin(t * 6f + i)) else 1f
                val x = cx + (-1f + 7f * i) * u
                canvas.drawLine(x, cy - h, x, cy + h, line)
            }
            if (listening) postInvalidateOnAnimation()
        }
    }

    companion object {
        const val SIZE_DP = 60
        private const val RESTING_ALPHA = 0.6f
        private const val RESTING_AFTER_MS = 3500L

        /**
         * The bubble shows when it is switched on, the phone is unlocked, Jarvis's own app isn't in front, and phone
         * control isn't working (a tap aimed under the bubble would land on it).
         */
        fun shouldShow(enabled: Boolean, locked: Boolean, foreground: String?, ownPackage: String, phase: Phase): Boolean =
            enabled && !locked && foreground != ownPackage && phase != Phase.WORKING

        /** Where a bubble dropped at ([x], [y]) settles: against the nearer side, fully on screen. */
        fun settledPosition(x: Int, y: Int, size: Int, screenWidth: Int, screenHeight: Int): Pair<Int, Int> {
            val left = x + size / 2 < screenWidth / 2
            return (if (left) 0 else screenWidth - size) to y.coerceIn(0, maxOf(0, screenHeight - size))
        }
    }
}
