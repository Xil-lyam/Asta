package com.jarvis.assistant.ui

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import java.text.Normalizer

/** Voice commands for the photo window shown inside the island. */
object PhotosIle {
    val permission: String =
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE

    data class Order(val close: Boolean, val days: Int)

    fun parse(text: String): Order? {
        val t = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
        if (!Regex("\\bphotos?\\b").containsMatchIn(t)) return null
        if (Regex("\\b(ferme|fermer|cache|enleve)\\b").containsMatchIn(t)) return Order(true, 0)
        if (!Regex("\\b(montre|montrer|affiche|afficher|voir|ouvre mes)\\b").containsMatchIn(t)) return null
        val days = when {
            "aujourd" in t -> 1
            "hier" in t -> 2
            "semaine" in t -> 7
            "mois" in t -> 31
            else -> 0
        }
        return Order(false, days)
    }

    fun allowed(context: Context) = context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    fun latest(context: Context, days: Int): List<Uri> = runCatching {
        val since = if (days > 0) System.currentTimeMillis() / 1000 - days * 86400L else 0L
        val found = mutableListOf<Uri>()
        context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI, arrayOf(MediaStore.Images.Media._ID),
            "${MediaStore.Images.Media.DATE_ADDED} >= ?", arrayOf(since.toString()),
            "${MediaStore.Images.Media.DATE_ADDED} DESC",
        )?.use {
            while (it.moveToNext() && found.size < 20)
                found += ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, it.getLong(0))
        }
        found
    }.getOrDefault(emptyList())

    fun share(context: Context, photo: Uri) {
        val send = Intent(Intent.ACTION_SEND).setType("image/*").putExtra(Intent.EXTRA_STREAM, photo)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, "Partager la photo").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
