package com.jarvis.assistant.ui

import android.content.Intent
import android.net.Uri
import com.jarvis.assistant.accessibility.JarvisAccessibilityService

/** Puts the operator's codes in the dialer; understands many ways of asking. */
object CodesForfait {
    private val internet = Regex("\\b(internet|net|connexion|data|megas?|gigas?)\\b")
    private val calls = Regex("\\b(appels?|appeler|minutes?)\\b")
    private val check = Regex("\\b(verifi\\w*|combien|reste\\w*|solde|consult\\w*|regarde|voir|montre|check)\\b")
    private val buy = Regex("\\b(mets?|mettre|activ\\w*|achet\\w*|prends|prendre|ajoute|recharge\\w*|veux|voudrais|faut|donne)\\b")
    private val other = Regex("\\b(scan\\w*|minuteur|alarme|rappel\\w*|musique|chanson|lampe|volume|mode|message|historique|journal|sonnerie|donnees|coupe|desactive|eteins|ferme|arrete|cherche|fenetres?)\\b|\\d")

    /** [t] is the sentence in lower case without accents. */
    fun handle(t: String): Pair<Boolean, String>? {
        if (t.split(" ").size > 10 || other.containsMatchIn(t)) return null
        val net = internet.containsMatchIn(t)
        val call = calls.containsMatchIn(t)
        val credit = Regex("\\b(credit|forfait|offre)\\b").containsMatchIn(t)
        val checking = check.containsMatchIn(t) && (credit || net || call)
        if (!checking && !(buy.containsMatchIn(t) && (net || call || "forfait" in t))) return null
        if (net == call) return true to "Internet ou appel ? Redites la demande avec l’un des deux."
        val suffix = if (net) "64" else "21"
        val code = if (checking) "#359*$suffix#" else "#322*$suffix#"
        val service = JarvisAccessibilityService.instance
            ?: return false to "Activez le contrôle du téléphone."
        val opened = service.launch(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(code))))
        return opened to if (opened) "Le code est prêt, appuyez sur appeler." else "Déverrouillez le téléphone."
    }
}
