package com.jarvis.assistant.service

/** French text for the status messages shown in the notification, the island and the home screen. */
object NotifFr {
    private val exact = mapOf(
        "Ready" to "Prêt",
        "Starting…" to "Démarrage…",
        "Cancelled" to "Annulé",
        "Off" to "Désactivé",
        "Offline" to "Hors ligne",
        "Okay" to "D’accord",
        "Listening…" to "Je vous écoute…",
        "Didn't catch that" to "Je n’ai pas compris",
        "Nothing to cancel" to "Rien à annuler",
        "Unlock to view Asta" to "Déverrouillez pour voir Asta",
        "Please unlock your phone to continue." to "Veuillez déverrouiller votre téléphone pour continuer.",
        "Android is blocking the microphone. Open Asta once, then try again." to "Android bloque le micro. Ouvrez Asta une fois, puis réessayez.",
        "Microphone busy. Reconnecting…" to "Micro occupé. Reconnexion…",
        "Unlock Asta and type your command, or install offline English recognition." to "Déverrouillez et tapez votre commande, ou installez la reconnaissance anglaise hors ligne.",
        "Ready. Tap the mic to talk." to "Prêt. Touchez le micro pour parler.",
        "Typing…" to "Saisie en cours…",
        "Asking you a question…" to "Asta vous pose une question…",
        "Looking at the screen…" to "Analyse de l’écran…",
        "Still loading the model…" to "Chargement du modèle en cours…",
    )

    private val patterns: List<Pair<Regex, String>> = listOf(
        Regex("^Say \"(.*)\"$") to "Dites « $1 »",
        Regex("^On-device model ready\\. Say \"(.*)\"$") to "Modèle local prêt. Dites « $1 »",
        Regex("^Ready\\. Download the wake word in Settings to use \"(.*)\"\\.$") to "Prêt. Téléchargez le mot d’activation dans les réglages pour utiliser « $1 ».",
        Regex("^Downloading the on-device model… (.*)$") to "Téléchargement du modèle local… $1",
        Regex("^Thinking with (.*) \\(step (\\d+)\\)…$") to "Réflexion avec $1 (étape $2)…",
        Regex("^Thinking with (.*)…$") to "Réflexion avec $1…",
        Regex("^Working on: (.*)$") to "En cours : $1",
        Regex("^Asking: (.*)$") to "Question : $1",
        Regex("^Rate limit reached, trying again in (\\d+) seconds…$") to "Limite atteinte, nouvel essai dans $1 secondes…",
    )

    fun fr(text: String): String {
        exact[text]?.let { return it }
        for ((regex, french) in patterns) if (regex.matches(text)) return regex.replace(text, french)
        return com.jarvis.assistant.router.FrenchReplies.translate(text)
    }
}
