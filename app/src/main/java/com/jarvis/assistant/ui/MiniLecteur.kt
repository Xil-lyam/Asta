package com.jarvis.assistant.ui

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** A small window shown while music plays: choose a title, pause, skip or close. Main thread only. */
object MiniLecteur {
    private val main = Handler(Looper.getMainLooper())
    private var root: LinearLayout? = null
    private var manager: WindowManager? = null

    fun show(service: AccessibilityService) {
        main.post { create(service) }
    }

    private fun close() {
        val v = root ?: return
        root = null
        MusiqueIle.onMini = {}
        runCatching { manager?.removeView(v) }
    }

    private fun create(service: AccessibilityService) {
        close()
        val d = service.resources.displayMetrics.density
        fun dp(n: Int) = (n * d).toInt()
        fun label(text: String, size: Float) = TextView(service).apply {
            this.text = text
            textSize = size
            setTextColor(Color.WHITE)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(10), dp(10), dp(10), dp(10))
        }

        val box = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(8))
            // Verre liquide mini lecteur : fond translucide et reflet.
            background = android.graphics.drawable.LayerDrawable(arrayOf(
                GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    intArrayOf(0xC02A3D73.toInt(), 0xAA101A40.toInt(), 0xC01B2F66.toInt())).apply {
                    cornerRadius = 28 * d
                    setStroke(dp(1), 0x99FFFFFF.toInt())
                },
                GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(0x55FFFFFF, 0x0AFFFFFF, 0x00FFFFFF)).apply { cornerRadius = 28 * d },
            ))
        }
        val title = label("", 15f)
        val buttons = LinearLayout(service).apply { gravity = Gravity.CENTER }
        fun button(text: String, action: () -> Unit) = label(text, 18f).apply {
            gravity = Gravity.CENTER
            setOnClickListener { action() }
            buttons.addView(this, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        val list = LinearLayout(service).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(service).apply { addView(list) }

        button("⏮") { MusiqueIle.move(service, -1) }
        val pause = button("⏸") { MusiqueIle.toggle() }
        button("⏭") { MusiqueIle.move(service, 1) }
        button("☰") { scroll.visibility = if (scroll.visibility == View.VISIBLE) View.GONE else View.VISIBLE }
        button("✕") { MusiqueIle.stop(); close() }

        box.addView(title)
        box.addView(buttons)
        box.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(240)))

        fun update() {
            title.text = MusiqueIle.current?.title ?: "Choisissez un titre"
            pause.text = if (MusiqueIle.playing) "⏸" else "▶"
        }

        Thread {
            val songs = MusiqueIle.all(service)
            main.post {
                if (songs.isEmpty()) list.addView(label("Aucune musique trouvée", 14f))
                songs.forEachIndexed { i, song ->
                    list.addView(label(song.title, 14f).apply {
                        setOnClickListener {
                            scroll.visibility = View.GONE
                            MusiqueIle.queue.clear()
                            MusiqueIle.queue.addAll(songs)
                            MusiqueIle.start(service, i)
                        }
                    })
                }
            }
        }.start()

        val p = WindowManager.LayoutParams(
            minOf(service.resources.displayMetrics.widthPixels - dp(32), dp(360)),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = TaskIsland.topOffset(service) + dp(48)
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                blurBehindRadius = dp(12)
            }
        }
        val wm = service.getSystemService(WindowManager::class.java)
        if (runCatching { wm.addView(box, p) }.isFailure) return
        root = box
        manager = wm
        MusiqueIle.onMini = { main.post { if (MusiqueIle.active) update() else close() } }
        update()
    }
}
