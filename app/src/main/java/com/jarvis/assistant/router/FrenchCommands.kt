package com.jarvis.assistant.router

import java.text.Normalizer

/** Turns common French phrasings into the English commands the router already knows. Anything else is left as is. */
object FrenchCommands {
    private fun r(p: String) = Regex("^(?:$p)$")

    private val RULES = listOf(
        r("(?:continue|continuer|reprends)(?: la)? routine") to "continue routine",
        r("(?:annule|annuler|arrete|arreter)(?: la)? routine") to "cancel routine",
        r("annule|annuler|arrete|arrete toi") to "cancel",
        r("(?:parle|reponds|ecoute)(?: moi)?(?: en)? francais|mode francais") to "speak french",
        r("(?:parle|reponds|ecoute)(?: moi)?(?: en)? anglais|mode anglais") to "speak english",
        r("retour|reviens en arriere") to "go back",
        r("(?:va a l |retourne a l |ecran d )?accueil") to "go home",
        r("(?:ouvre|montre|affiche)(?: moi)? (?:les |mes )?notifications") to "open notifications",
        r("(?:fais|prends|prend)(?: une| un)? capture(?: d ecran)?|capture d ecran") to "take a screenshot",
        r("ver+ouil+(?:e|es|er|ez)? (?:le |mon )?(?:telephone|tel|ecran)") to "lock phone",
        r("dever+ouil+(?:e|es|er|ez)? (?:le |mon )?(?:telephone|tel|ecran)") to "unlock phone",
        r("(?:configure|change|regle) (?:le |mon )?code(?: de deverrouillage)?") to "setup unlock code",
        r("(?:etein[st]?|eteindre) (?:le |mon )?(?:telephone|tel)") to "power off phone",
        r("(?:monte|augmente) (?:le )?(?:son|volume)") to "volume up",
        r("(?:baisse|diminue) (?:le )?(?:son|volume)") to "volume down",
        r("allume (?:la )?(?:lampe|lampe torche|torche)") to "turn on flashlight",
        r("eteins (?:la )?(?:lampe|lampe torche|torche)") to "turn off flashlight",
        r("(?:(?:fais )?clignoter|clignote) (?:la )?(?:lampe|lampe torche|torche)|fais clignoter (?:la )?(?:lampe|lampe torche|torche)") to "blink flashlight",
        r("(?:prends|prend|fais)(?: moi)?(?: une| un)? photo") to "take a photo",
        r("(?:prends|prend|fais)(?: moi)?(?: une| un)? selfie") to "take a selfie",
        r("(?:prends|prend|fais|filme|enregistre)(?: moi)?(?: une| un)? video") to "take a video",
        r("(?:mets |mets la musique en )?pause") to "pause music",
        r("(?:reprends|lance|mets) (?:la )?musique") to "play music",
        r("(?:chanson|musique|piste) suivante") to "next song",
        r("(?:chanson|musique|piste) precedente") to "previous song",
        r("quelle heure (?:est il|il est)|il est quelle heure") to "what time is it",
        r("(?:on est )?quel jour(?: sommes nous| on est)?|quelle est la date") to "what is the date",
    )
    private val OPEN = r("(?:ouvre|lance|demarre) (.+)")

    // Matched on the raw sentence, so the routine's name keeps its accents.
    private val RUN_ROUTINE = Regex(
        "^\\s*(?:(?:hey )?asta[, ]+)?(?:lance|lancer|démarre|demarre|exécute|execute)\\s+(?:la\\s+)?routine\\s+(.+?)[\\s.!]*$",
        RegexOption.IGNORE_CASE,
    )

    // Also matched on the raw sentence, so the contact's name keeps its accents.
    private val CALL = Regex(
        "^\\s*(?:(?:hey )?asta[, ]+)?(?:appel(?:le|les|er|ez)?|téléphone à|passe un appel à)\\s+(?:à |sur )?" +
            "(?:ma |mon |mes |le numéro |le numero |au )?(.+?)(?:,? s['’]il (?:te|vous) pla[iî]t)?[\\s.!?]*$",
        RegexOption.IGNORE_CASE,
    )

    /** "appelle maman" or "appelle le numéro 06…". Calls through another app are left to phone control. */
    private fun call(raw: String): String? {
        val who = CALL.matchEntire(raw)?.groupValues?.get(1) ?: return null
        val first = who.lowercase().substringBefore(' ')
        if (first in setOf("moi", "vidéo", "video") || " sur " in who.lowercase()) return null
        val number = who.all { it.isDigit() || it in " .-+" }
        return "call " + if (number) who.replace(".", "").replace("-", "") else who
    }

    fun toEnglish(raw: String): String {
        call(raw)?.let { return it }
        RUN_ROUTINE.matchEntire(raw)?.let { return "run routine " + it.groupValues[1] }
        val t = Normalizer.normalize(raw.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("[^a-z0-9]+"), " ").trim()
            .removePrefix("jarvis ").removePrefix("asta ")
            .removeSuffix(" s il te plait").removeSuffix(" s il vous plait")
        RULES.firstOrNull { it.first.matches(t) }?.let { return it.second }
        return OPEN.matchEntire(t)?.let { "open " + it.groupValues[1].replace(Regex("^(?:l application |l appli )"), "") } ?: raw
    }
}
