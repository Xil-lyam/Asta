package com.jarvis.assistant.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.SweepGradient
import android.util.AttributeSet
import android.view.View
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Asta's orb: a glass sphere with a lit rim and light ribbons flowing inside. It turns slowly when
 * ready, pulses while listening, spins faster while working and turns grey when off.
 */
class ArcReactorView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    enum class Mode { OFF, IDLE, LISTENING, WORKING }

    var mode: Mode = Mode.OFF
        set(value) { field = value; invalidate() }

    /** Disable for screenshots/tests so a single static frame is drawn. */
    var animate = true

    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val ribbon = Path()
    private val startTime = System.currentTimeMillis()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val t = if (animate) (System.currentTimeMillis() - startTime) / 1000f else 0.4f
        val cx = width / 2f
        val cy = height / 2f
        val half = min(width, height) / 2f
        if (half <= 0f) return
        val speed = when (mode) { Mode.OFF -> 0f; Mode.IDLE -> 0.6f; Mode.LISTENING -> 1.5f; Mode.WORKING -> 2.8f }
        val pulse = if (mode == Mode.LISTENING) 0.05f * sin(t * 6f) else 0.015f * sin(t * 1.4f)
        val r = half * 0.62f * (1f + if (mode == Mode.OFF) 0f else pulse)
        val on = mode != Mode.OFF
        val deep = if (on) Color.rgb(24, 76, 210) else Color.rgb(50, 54, 66)
        val light = if (on) Color.rgb(120, 214, 255) else Color.rgb(120, 126, 140)
        val violet = if (on) Color.rgb(108, 92, 255) else Color.rgb(84, 88, 100)

        // Halo around the sphere.
        glow.shader = RadialGradient(cx, cy, half, intArrayOf(alpha(deep, 0), alpha(deep, 110), alpha(deep, 0)),
            floatArrayOf(0.4f, 0.64f, 1f), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, half, glow)
        // Dark glass body, brighter towards the edge.
        glow.shader = RadialGradient(cx - r * 0.25f, cy - r * 0.2f, r * 1.3f,
            intArrayOf(Color.rgb(2, 5, 18), Color.rgb(4, 12, 40), alpha(deep, 200)),
            floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, r, glow)

        line.shader = SweepGradient(cx, cy, intArrayOf(light, deep, violet, alpha(deep, 40), light), null)
        canvas.save()
        canvas.rotate(t * 30f * speed - 30f, cx, cy)
        line.strokeWidth = r * 0.14f
        line.alpha = 60
        canvas.drawCircle(cx, cy, r * 0.93f, line)
        line.strokeWidth = r * 0.04f
        line.alpha = 255
        canvas.drawCircle(cx, cy, r * 0.98f, line)
        // Ribbons of light: waves across the sphere that fade into the rim.
        for (k in 0 until 3) {
            ribbon.rewind()
            val phase = t * speed * (1.1f + k * 0.35f) + k * 2.1f
            for (i in 0..40) {
                val u = i / 40f
                val x = cx - r * 0.95f + 1.9f * r * u
                val y = cy + r * (0.18f + 0.1f * k) +
                    sin(u * PI.toFloat()) * r * (0.34f * sin(u * 4.2f + phase) + 0.12f * cos(phase * 0.7f))
                if (i == 0) ribbon.moveTo(x, y) else ribbon.lineTo(x, y)
            }
            line.strokeWidth = r * (0.11f - 0.03f * k)
            line.alpha = 70
            canvas.drawPath(ribbon, line)
            line.strokeWidth = r * 0.022f
            line.alpha = 220
            canvas.drawPath(ribbon, line)
        }
        canvas.restore()

        if (animate && on && isAttachedToWindow) postInvalidateOnAnimation()
    }

    private fun alpha(c: Int, a: Int) = Color.argb(a, Color.red(c), Color.green(c), Color.blue(c))
}
