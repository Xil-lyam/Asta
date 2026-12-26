package com.jarvis.assistant.ui

import android.app.Activity
import android.os.Bundle
import android.text.InputType
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import com.jarvis.assistant.UnlockCode

/** Where the owner types the PIN. It stays on the phone. */
class UnlockCodeActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val field = EditText(this).apply {
            hint = "Code PIN (chiffres)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        fun done(message: String) {
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
            finish()
        }
        val save = Button(this).apply {
            text = "Enregistrer"
            setOnClickListener {
                val pin = field.text.toString()
                if (pin.length < 4 || !pin.all { it in '0'..'9' }) field.error = "4 chiffres minimum"
                else { UnlockCode(context).save(pin); done("Code enregistré") }
            }
        }
        val delete = Button(this).apply {
            text = "Supprimer le code"
            setOnClickListener { UnlockCode(context).clear(); done("Code supprimé") }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
            addView(field); addView(save); addView(delete)
        })
    }
}
