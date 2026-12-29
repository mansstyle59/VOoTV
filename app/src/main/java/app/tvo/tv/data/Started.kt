package app.tvo.tv.data

import app.tvo.tv.Tvo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Titres commencés et pas terminés (décision de Denis, 29/12/2026) : ils restent dans « Continuer à regarder », dans « Ma liste »
 * et en tête des pages Films et Séries jusqu'à la fin, profils Kids compris. Mêmes règles dans app.js (startedTitles, myList, nextToWatch).
 *
 * Une série dont le dernier épisode est vu n'est pas terminée s'il reste un épisode : l'épisode suivant est alors noté dans la
 * progression avec position = 0 et durée = 0. Un titre retiré à la main a position = 0 et une durée : il ne revient pas tout seul.
 */
object Started {
    /** Un titre par ligne, le plus récent d'abord. */
    fun list(all: List<Progress>): List<Progress> {
        val seen = all.filter { it.finished }.map { it.metaId }.toSet()
        return all.sortedByDescending { it.updatedAt }.distinctBy { it.metaId }.filter { started(it, it.metaId in seen) }
    }

    private fun begun(p: Progress) = p.position >= 30_000 || p.fraction >= 0.02f

    /** [seenBefore] : un autre épisode de la même série est déjà vu. */
    private fun started(p: Progress, seenBefore: Boolean) =
        !p.finished && (begun(p) || (p.type == "series" && seenBefore && (p.position > 0 || p.duration == 0L)))

    /** Épisode suivant, pas encore vraiment commencé : pas de temps restant à afficher. */
    fun isNext(p: Progress) = !p.finished && !begun(p)

    /** « S1 : É4 · reste 12 min » ou « S1 : É5 · Épisode suivant ». */
    fun label(p: Progress, position: String? = null): String {
        val ep = if (p.season != null) "S${p.season} : É${p.episode} · " else ""
        if (isNext(p)) return ep + "Épisode suivant"
        return ep + (if (position != null) "Reprendre à $position · " else "") + "reste ${((p.duration - p.position) / 60000).coerceAtLeast(1)} min"
    }

    /** Progression d'un titre de Ma liste. Un titre ajouté depuis un catalogue garde son numéro TMDB alors que la lecture note le numéro IMDb : on le retrouve par son nom. */
    fun of(x: LibraryItem, started: List<Progress>): Progress? =
        started.firstOrNull { it.metaId == x.id }
            ?: if (x.id.startsWith("tmdb:")) started.firstOrNull { !it.metaId.startsWith("tmdb:") && it.type == x.type && it.name.equals(x.name, ignoreCase = true) } else null

    /** Ma liste affichée : les titres ajoutés à la main, plus les titres commencés. Rien n'est écrit dans la liste enregistrée. */
    fun myList(library: List<LibraryItem>, started: List<Progress>): List<LibraryItem> {
        val known = library.mapNotNull { of(it, started)?.metaId }.toSet()
        val extra = started.filter { it.metaId !in known && (it.type == "movie" || it.type == "series") }
            .map { LibraryItem(it.metaId, it.type, it.name, it.poster, it.background, it.updatedAt) }
        return (if (extra.isEmpty()) library else (extra + library).sortedByDescending { it.addedAt })
            .map { x -> Featured.showName(x.type, x.name).let { if (it == x.name) x else x.copy(name = it) } }
    }

    /** Épisode à voir après [last] : le premier pas encore vu et déjà sorti, bonus exclus. Rien : la série est terminée (ou à jour). */
    fun nextEpisode(episodes: List<Video>, last: Progress, all: List<Progress>, today: String): Video? {
        val done = all.filter { it.metaId == last.metaId && it.finished }
        val seen = done.map { it.videoId }.toSet()
        val regular = episodes.filter { (it.season ?: 0) > 0 }
        // Un bonus vient d'être vu : on repart du dernier épisode normal regardé
        val from = if (last.season == 0) done.filter { (it.season ?: 0) > 0 }.maxByOrNull { it.updatedAt } else last
        var i = -1
        if (from != null) {
            i = regular.indexOfFirst { it.id == from.videoId }
            if (i < 0) i = regular.indexOfFirst { it.season == from.season && it.episode == from.episode }
            if (i < 0) return null
        }
        return regular.drop(i + 1).firstOrNull { it.id !in seen }?.takeIf { v -> v.released.isNullOrBlank() || v.released.take(10) <= today }
    }

    /** Ancien bouton « Supprimer » : il marquait tout comme vu, à la même seconde. Une série retirée ainsi ne doit pas revenir. */
    fun removedBefore(last: Progress, all: List<Progress>, since: Long): Boolean {
        if (last.updatedAt >= since || last.position != last.duration) return false
        val same = all.filter { it.metaId == last.metaId }
        return same.size == 1 || same.count { it.updatedAt == last.updatedAt } > 1
    }

    // ---- épisode suivant noté tout seul, quel que soit le lecteur ----
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    /** Séries à jour : pas de nouvelle recherche avant 6 h. */
    private val upToDate = HashMap<String, Long>()
    private var on = false

    fun start() {
        if (on) return
        on = true
        scope.launch {
            combine(Tvo.store.currentProfile, Tvo.store.progress) { p, l -> p?.id to l }.collectLatest { (pid, _) ->
                if (pid == null) return@collectLatest
                delay(400)
                while (Sync.playbackActive) delay(1500) // jamais pendant une vidéo
                var wait = 30_000L
                while (!runCatching { fill(pid) }.getOrElse { if (it is kotlinx.coroutines.CancellationException) throw it; false }) { delay(wait); wait = (wait * 2).coerceAtMost(1_800_000L) }
            }
        }
    }

    /** Renvoie false si une fiche n'a pas pu être lue (pas de connexion) : on réessaiera. */
    private suspend fun fill(pid: String): Boolean {
        val store = Tvo.store
        val since = store.startedSince
        val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).format(java.util.Date())
        var ok = true
        val all = store.progress.value
        val waiting = all.sortedByDescending { it.updatedAt }.distinctBy { it.metaId }
            .filter { it.type == "series" && it.finished && !removedBefore(it, all, since) }
        for (last in waiting) {
            val t = System.currentTimeMillis()
            if ((upToDate[last.videoId] ?: 0L) > t - 6 * 3_600_000L) continue
            val meta = runCatching { Tvo.client.meta(store.allowed(store.addons.value), last.type, last.metaId) }
                .getOrElse { if (it is kotlinx.coroutines.CancellationException) throw it; null }
            if (meta == null || meta.episodes.isEmpty()) { ok = false; continue }
            if (store.currentProfile.value?.id != pid) return true
            val now = store.progress.value
            val next = nextEpisode(meta.episodes, last, now, today)
            if (next == null) { upToDate[last.videoId] = t; continue }
            // Épisode suivant déjà entamé : on garde sa position
            val old = now.firstOrNull { it.videoId == next.id && it.position > 0 }
            store.saveProgress(pid, old?.copy(updatedAt = last.updatedAt + 1)
                ?: last.copy(videoId = next.id, season = next.season, episode = next.episode, episodeTitle = next.title, position = 0, duration = 0, updatedAt = last.updatedAt + 1))
        }
        return ok
    }
}
