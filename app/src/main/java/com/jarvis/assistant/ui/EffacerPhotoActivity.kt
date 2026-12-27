package com.jarvis.assistant.ui

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast

/** Invisible screen that shows Android's own "delete this photo?" question. */
class EffacerPhotoActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = intent.data
        if (uri == null || Build.VERSION.SDK_INT < 30) {
            Toast.makeText(this, "Effacement possible à partir d’Android 11", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        if (savedInstanceState != null) return
        runCatching {
            startIntentSenderForResult(MediaStore.createDeleteRequest(contentResolver, listOf(uri)).intentSender, 1, null, 0, 0, 0)
        }.onFailure { finish() }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        finish()
    }
}
