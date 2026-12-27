package com.jarvis.assistant.ui

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import java.text.Normalizer

/** Small player for the music files on the phone, controlled by voice and shown in the island. */
object MusiqueIle {
    data class Song(val title: String, val uri: Uri)

    val permission: String =
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE

    val queue = mutableListOf<Song>()
    var index = 0
        private set
    var onChange: () -> Unit = {}
    var onMini: () -> Unit = {}
    private fun changed() { onChange(); onMini() }
    fun all(context: Context): List<Song> = library(context)
    private var player: MediaPlayer? = null

    val active get() = player != null
    val playing get() = runCatching { player?.isPlaying == true }.getOrDefault(false)
    val current get() = queue.getOrNull(index)

    private fun plain(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").replace(Regex("[^a-z0-9]+"), " ").trim()

    private fun library(context: Context): List<Song> = runCatching {
        val songs = mutableListOf<Song>()
        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE),
            "${MediaStore.Audio.Media.IS_MUSIC} != 0", null, MediaStore.Audio.Media.TITLE,
        )?.use {
            while (it.moveToNext()) songs += Song(it.getString(1) ?: "Sans titre",
                ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, it.getLong(0)))
        }
        songs
    }.getOrDefault(emptyList())

    private fun search(songs: List<Song>, names: String): List<Song> =
        names.split(Regex(",| et | puis ")).map(::plain).filter { it.length >= 2 }
            .mapNotNull { n -> songs.firstOrNull { plain(it.title).contains(n) } }

    fun start(context: Context, position: Int) {
        val song = queue.getOrNull(position) ?: return
        release()
        index = position
        player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
                setDataSource(context.applicationContext, song.uri)
                prepare()
                setOnCompletionListener { if (index + 1 < queue.size) start(context, index + 1) else stop() }
                start()
            }
        }.getOrNull()
        changed()
    }

    fun toggle() {
        val p = player ?: return
        if (p.isPlaying) p.pause() else p.start()
        changed()
    }

    fun move(context: Context, step: Int) {
        if (queue.isNotEmpty()) start(context, (index + step + queue.size) % queue.size)
    }

    fun remove(context: Context, position: Int) {
        if (position !in queue.indices) return
        val wasCurrent = position == index
        queue.removeAt(position)
        if (position < index) index--
        if (queue.isEmpty()) stop() else if (wasCurrent) start(context, index.coerceAtMost(queue.lastIndex)) else changed()
    }

    private fun release() {
        runCatching { player?.release() }
        player = null
    }

    fun stop() {
        release()
        queue.clear()
        index = 0
        changed()
    }

    /** Runs a music order and returns the reply, or null when the sentence is not for this player. */
    fun handle(context: Context, text: String): Pair<Boolean, String>? {
        val t = plain(text)
        CodesForfait.handle(t)?.let { return it }
        ScanCreditActivity.handle(t)?.let { return it }
        Fenetres.handle(t)?.let { return it }
        if ("youtube" in t) return null
        val music = Regex("\\b(musique|chanson|morceau|liste|titre)s?\\b").containsMatchIn(t)
        if (active) {
            if (Regex("^(mets en )?pause( la musique)?$").matches(t)) { if (playing) toggle(); return true to "Pause." }
            if (Regex("^(reprends|reprendre|play|continue)( la musique)?$").matches(t)) { if (!playing) toggle(); return true to "Lecture." }
            if (Regex("^(suivant|suivante|(chanson|musique|titre) suivante?)$").matches(t)) { move(context, 1); return true to "Titre suivant." }
            if (Regex("^(precedent|precedente|(chanson|musique|titre) precedente?)$").matches(t)) { move(context, -1); return true to "Titre précédent." }
            if (Regex("^(stop|arrete|ferme)( la)? (musique|liste)$").matches(t)) { stop(); return true to "Musique arrêtée." }
            Regex("^avance a (?:la )?(?:(\\d+) minutes?|minute (\\d+))(?: (\\d+))?").find(t)?.let { m ->
                val minutes = m.groupValues[1].ifEmpty { m.groupValues[2] }.toInt()
                val seconds = m.groupValues[3].toIntOrNull() ?: 0
                runCatching { player?.seekTo((minutes * 60 + seconds) * 1000) }
                return true to "D’accord."
            }
            Regex("^(?:retire|enleve|supprime) (.+?) de la liste$").find(t)?.let { m ->
                val at = queue.indexOfFirst { plain(it.title).contains(m.groupValues[1]) }
                if (at < 0) return false to "Ce titre n’est pas dans la liste."
                remove(context, at)
                return true to "Titre retiré."
            }
        }
        if (music && active && Regex("^(montre|affiche|ouvre)\\b").containsMatchIn(t)) return true to "Voici la liste."
        val add = Regex("^ajoute (.+?) a la liste$").find(t)
        val play = Regex("^(?:mets|met|joue|lance|ecoute)(?: moi)?(?: de)?(?: la| le| une| un)?(?: (?:musique|chanson|morceau|titre)s?)?(?: (.+))?$").find(t)
        if (add == null && play == null) return null
        val names = (add ?: play)!!.groupValues[1]
        if (names.isEmpty() && !music) return null
        if (context.checkSelfPermission(permission) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            return if (music) false to "Ouvrez Asta et autorisez l’accès à la musique." else null
        val songs = library(context)
        if (names.isEmpty()) {
            if (songs.isEmpty()) return false to "Je ne trouve aucune musique sur le téléphone."
            queue.clear(); queue.addAll(songs.shuffled().take(20)); start(context, 0)
            return true to "Je lance la musique."
        }
        val found = search(songs, names)
        if (found.isEmpty()) return if (music || add != null) false to "Je ne trouve pas ce titre." else null
        if (add != null) {
            queue.addAll(found)
            if (player == null) start(context, 0) else changed()
            return true to "Ajouté à la liste."
        }
        queue.clear(); queue.addAll(found); start(context, 0)
        return true to "Lecture de ${found.first().title}."
    }
}
