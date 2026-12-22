package com.jarvis.assistant.router

/** French for the fixed replies. X marks a variable part; anything unknown is left as it is. */
object FrenchReplies {
    private val table = listOf(
        "X matches X. Please say the full name." to "\$1 correspond à \$2. Dites le nom complet.",
        "X has no phone number saved." to "Aucun numéro n’est enregistré pour \$1.",
        "X isn't installed on this phone." to "\$1 n’est pas installé sur ce téléphone.",
        "Android didn't allow that." to "Android ne l’a pas autorisé.",
        "Android doesn't let apps switch X directly, so I opened its settings." to "Android ne permet pas de changer \$1 directement, j’ai ouvert les réglages.",
        "Calling X." to "J’appelle \$1.",
        "I asked Android to call X, but the call didn't start." to "J’ai demandé à Android d’appeler \$1, mais l’appel n’a pas démarré.",
        "I couldn't find anyone called X in your contacts." to "Je ne trouve personne appelé \$1 dans vos contacts.",
        "I couldn't open X." to "Je n’ai pas pu ouvrir \$1.",
        "I couldn't open settings." to "Je n’ai pas pu ouvrir les réglages.",
        "I couldn't save that." to "Je n’ai pas pu l’enregistrer.",
        "I couldn't start the call to X." to "Je n’ai pas pu lancer l’appel vers \$1.",
        "I don't have anything saved about that." to "Je n’ai rien enregistré à ce sujet.",
        "I haven't saved anything yet." to "Je n’ai encore rien enregistré.",
        "I found a video but couldn't tap it." to "J’ai trouvé une vidéo, mais je n’ai pas pu la toucher.",
        "I sent pause, but music is still playing." to "J’ai demandé la pause, mais la musique joue encore.",
        "I sent play, but nothing started. Open your music app first." to "Rien n’a démarré. Ouvrez d’abord votre application de musique.",
        "I'm not sure which one you meant, so I haven't called anyone." to "Je ne sais pas qui vous vouliez dire, je n’ai appelé personne.",
        "My memory isn't available right now." to "Ma mémoire n’est pas disponible pour le moment.",
        "Next track." to "Piste suivante.",
        "Previous track." to "Piste précédente.",
        "Paused." to "En pause.",
        "Playing." to "Lecture.",
        "Playing X." to "Lecture de \$1.",
        "Okay, I won't call." to "D’accord, je n’appelle pas.",
        "Okay, I won't open it." to "D’accord, je ne l’ouvre pas.",
        "Opening X settings." to "J’ouvre les réglages \$1.",
        "Please turn on phone control in the Asta app first." to "Activez d’abord le contrôle du téléphone dans l’application Asta.",
        "Sorry, that didn't work." to "Désolée, cela n’a pas fonctionné.",
        "Task stopped." to "Tâche arrêtée.",
        "The on-device model is already installed." to "Le modèle local est déjà installé.",
        "This phone has no flashlight I can use." to "Ce téléphone n’a pas de lampe utilisable.",
        "Web search requires an online mode." to "La recherche web nécessite le mode en ligne.",
        "YouTube search requires an online mode." to "La recherche YouTube nécessite le mode en ligne.",
        "I couldn't open YouTube's search." to "Je n’ai pas pu ouvrir la recherche YouTube.",
        "Which one: X?" to "Lequel : \$1 ?",
    ).map { (en, fr) -> Regex(en.split("X").joinToString("(.+?)") { Regex.escape(it) }) to fr }

    fun translate(text: String): String {
        for ((pattern, fr) in table) {
            val m = pattern.matchEntire(text) ?: continue
            return m.groupValues.indices.drop(1).fold(fr) { s, i -> s.replace("$$i", m.groupValues[i]) }
        }
        return text
    }
}
