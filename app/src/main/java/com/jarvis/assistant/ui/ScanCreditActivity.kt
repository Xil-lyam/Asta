package com.jarvis.assistant.ui

import android.app.Activity
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.jarvis.assistant.accessibility.JarvisAccessibilityService

/** Takes a photo of a top-up card, reads its code and puts #321*code# in the dialer. */
class ScanCreditActivity : Activity() {
    private var photo: Uri? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {
            photo = savedInstanceState.getString("photo")?.let(Uri::parse)
            return
        }
        if (Build.VERSION.SDK_INT < 29) return end("Le scan demande Android 10 ou plus")
        runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "scan-credit-${System.currentTimeMillis()}.jpg")
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            }
            photo = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            startActivityForResult(Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, photo), 1)
        }.onFailure { end("Impossible d’ouvrir l’appareil photo") }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("photo", photo?.toString())
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val uri = photo
        if (resultCode != RESULT_OK || uri == null) return end(null)
        val image = runCatching { InputImage.fromFilePath(this, uri) }.getOrNull() ?: return end("Photo illisible")
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(image)
            .addOnSuccessListener { text ->
                val code = text.textBlocks.flatMap { it.lines }
                    .flatMap { line -> Regex("\\d(?:[ -]?\\d)+").findAll(line.text).map { it.value.filter(Char::isDigit) }.toList() }
                    .filter { it.length in 12..18 }
                    .maxByOrNull { if (it.length == 16) 100 else it.length }
                if (code == null) end("Code non trouvé, reprenez la photo de plus près")
                else {
                    runCatching { startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode("#321*$code#")))) }
                    end("Vérifiez le code avant d’appeler")
                }
            }
            .addOnFailureListener { end("Lecture impossible") }
    }

    private fun end(message: String?) {
        photo?.let { runCatching { contentResolver.delete(it, null, null) } }
        photo = null
        message?.let { Toast.makeText(this, it, Toast.LENGTH_LONG).show() }
        finish()
    }

    companion object {
        /** [t] is the sentence in lower case without accents. */
        fun handle(t: String): Pair<Boolean, String>? {
            if (!Regex("\\bs[ck]an\\w*\\b.*\\b(credit|recharge)\\b").containsMatchIn(t)) return null
            val service = JarvisAccessibilityService.instance
                ?: return false to "Activez le contrôle du téléphone pour scanner."
            val opened = service.launch(Intent(service, ScanCreditActivity::class.java))
            return opened to if (opened) "Prenez la carte en photo." else "Déverrouillez le téléphone."
        }
    }
}
