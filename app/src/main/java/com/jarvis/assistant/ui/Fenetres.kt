package com.jarvis.assistant.ui

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.content.ContentUris
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Size
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextClock
import android.widget.TextView
import com.jarvis.assistant.accessibility.JarvisAccessibilityService

/** Up to four small windows over the screen, each with its own task, opened by voice. */
object Fenetres {
    private val main = Handler(Looper.getMainLooper())
    private var root: View? = null
    private var manager: WindowManager? = null
    private val contents = mutableListOf<String>()

    private val numbers = mapOf("1" to 1, "un" to 1, "une" to 1, "premiere" to 1, "2" to 2, "deux" to 2, "deuxieme" to 2,
        "3" to 3, "trois" to 3, "troisieme" to 3, "4" to 4, "quatre" to 4, "quatrieme" to 4)

    /** [t] is the sentence in lower case without accents. Null when it is not about the windows. */
    fun handle(t: String): Pair<Boolean, String>? {
        if (!Regex("\\bfenetres?\\b").containsMatchIn(t)) return null
        val n = "(1|2|3|4|un|une|deux|trois|quatre)"
        val count = Regex("\\bouvr\\w* (?:moi )?$n fenetres?\\b").find(t)?.let { numbers[it.groupValues[1]] }
        val orders = Regex("(.+?) (?:dans|sur) (?:la )?(?:fenetre (?:numero )?$n|(premiere|deuxieme|troisieme|quatrieme) fenetre)\\b")
            .findAll(t).mapNotNull { m ->
                val at = numbers[m.groupValues[2].ifEmpty { m.groupValues[3] }] ?: return@mapNotNull null
                val what = m.groupValues[1].trim()
                    .replace(Regex("^.*\\bfenetres? (?=et |puis |mets |met |affiche )"), "")
                    .replace(Regex("^((et|puis|mets|met|affiche|moi) )+"), "")
                    .replace(Regex("^(la|le|les|l|de la|des) "), "")
                at to what
            }.toList()
        val closing = Regex("\\bferme\\w*\\b").containsMatchIn(t)
        if (count == null && orders.isEmpty() && !closing) return null
        val service = JarvisAccessibilityService.instance
            ?: return false to "Activez le contrôle du téléphone pour les fenêtres."
        main.post {
            if (closing) { close(); contents.clear() } else {
                val size = maxOf(count ?: contents.size, orders.maxOfOrNull { it.first } ?: 1)
                if (count != null) contents.clear()
                while (contents.size < size) contents.add("")
                orders.forEach { contents[it.first - 1] = it.second }
                show(service)
            }
        }
        return true to if (closing) "Fenêtres fermées." else "D’accord."
    }

    private fun close() {
        val v = root ?: return
        root = null
        runCatching { manager?.removeView(v) }
    }

    private fun show(service: AccessibilityService) {
        close()
        val d = service.resources.displayMetrics.density
        fun dp(n: Int) = (n * d).toInt()
        fun label(text: String, size: Float = 14f) = TextView(service).apply {
            this.text = text
            textSize = size
            setTextColor(Color.WHITE)
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        fun glass() = GradientDrawable().apply {
            setColor(0xF2080F2B.toInt())
            cornerRadius = 18 * d
            setStroke(dp(1), 0xFF8B5CFF.toInt())
        }

        val all = LinearLayout(service).apply { orientation = LinearLayout.VERTICAL }
        all.addView(label("✕ Fermer").apply {
            gravity = Gravity.CENTER
            background = glass()
            setOnClickListener { close(); contents.clear() }
        })
        var row: LinearLayout? = null
        contents.forEachIndexed { i, what ->
            if (i % 2 == 0) row = LinearLayout(service).also { all.addView(it) }
            val cell = LinearLayout(service).apply { orientation = LinearLayout.VERTICAL; background = glass() }
            val body = LinearLayout(service).apply { orientation = LinearLayout.VERTICAL }
            cell.addView(label("${i + 1}. ${what.ifEmpty { "vide" }}"))
            cell.addView(ScrollView(service).apply { addView(body) })
            when {
                "musique" in what -> {
                    body.addView(label("⏯ Pause / lecture", 15f).apply { setOnClickListener { MusiqueIle.toggle() } })
                    val songs = MusiqueIle.all(service)
                    if (songs.isEmpty()) body.addView(label("Aucune musique"))
                    songs.forEachIndexed { k, song ->
                        body.addView(label(song.title).apply {
                            setOnClickListener { MusiqueIle.queue.clear(); MusiqueIle.queue.addAll(songs); MusiqueIle.start(service, k) }
                        })
                    }
                }
                "photo" in what -> photos(service, body, dp(130))
                "heure" in what -> body.addView(TextClock(service).apply { textSize = 34f; setTextColor(Color.WHITE); gravity = Gravity.CENTER })
                "batterie" in what -> body.addView(label(
                    "${service.getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)} %", 34f))
                what.isNotEmpty() -> body.addView(label(what, 18f))
            }
            row?.addView(cell, LinearLayout.LayoutParams(0, dp(200), 1f).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) })
        }

        val p = WindowManager.LayoutParams(
            service.resources.displayMetrics.widthPixels - dp(12),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = TaskIsland.topOffset(service) + dp(48)
        }
        val wm = service.getSystemService(WindowManager::class.java)
        if (runCatching { wm.addView(all, p) }.isFailure) return
        root = all
        manager = wm
    }

    /** The latest pictures; touch one to see it larger, touch again to come back. */
    private fun photos(service: AccessibilityService, body: LinearLayout, height: Int) {
        val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE
        if (service.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
            body.addView(TextView(service).apply { text = "Autorisez les photos dans Asta"; setTextColor(Color.WHITE) })
            return
        }
        Thread {
            val found = mutableListOf<Uri>()
            runCatching {
                service.contentResolver.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, arrayOf(MediaStore.Images.Media._ID),
                    null, null, "${MediaStore.Images.Media.DATE_ADDED} DESC")?.use {
                    while (it.moveToNext() && found.size < 20)
                        found += ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, it.getLong(0))
                }
            }
            found.forEach { uri ->
                val picture = runCatching {
                    if (Build.VERSION.SDK_INT >= 29) service.contentResolver.loadThumbnail(uri, Size(400, 400), null)
                    else service.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 8 })
                    }
                }.getOrNull()
                main.post {
                    body.addView(ImageView(service).apply {
                        setImageBitmap(picture)
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        setOnClickListener {
                            val big = scaleType == ImageView.ScaleType.FIT_CENTER
                            scaleType = if (big) ImageView.ScaleType.CENTER_CROP else ImageView.ScaleType.FIT_CENTER
                            for (i in 0 until body.childCount) body.getChildAt(i).visibility = if (big || body.getChildAt(i) === this) View.VISIBLE else View.GONE
                        }
                    }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, height))
                }
            }
        }.start()
    }
}
