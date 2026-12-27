package com.jarvis.assistant.ui

import android.content.Intent
import android.net.Uri
import com.jarvis.assistant.accessibility.JarvisAccessibilityService

/** Puts the operator's codes in the dialer; the person presses call. */
object CodesForfait {
    /** [t] is the sentence in lower case without accents. */
    fun handle(t: String): Pair<Boolean, String>? {
        val check = Regex("^verifie\\w*(?: (?:mon|le|mes))?(?: (?:credit|forfait))+(?: (?:de|d))? (internet|appels?)$").find(t)
        val set = Regex("^(?:mets|met)(?: moi)?(?: (?:en|le|la|l|un|une|du|forfait))* (internet|appels?)$").find(t)
        val kind = (check ?: set)?.groupValues?.get(1) ?: return null
        val suffix = if (kind == "internet") "64" else "21"
        val code = if (check != null) "#359*$suffix#" else "#322*$suffix#"
        val service = JarvisAccessibilityService.instance
            ?: return false to "Activez le contrôle du téléphone."
        val opened = service.launch(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(code))))
        return opened to if (opened) "Le code est prêt, appuyez sur appeler." else "Déverrouillez le téléphone."
    }
}
