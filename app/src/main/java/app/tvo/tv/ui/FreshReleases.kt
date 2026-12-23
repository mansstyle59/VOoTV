package app.tvo.tv.ui

import kotlinx.coroutines.ensureActive
import app.tvo.tv.Tvo
import app.tvo.tv.data.MetaPreview
import app.tvo.tv.data.StreamItem
import app.tvo.tv.data.Tmdb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Titres de l'écran de veille (demande de Denis) : seulement des nouveautés de l'année, sorties en VOD, qu'on peut regarder TOUT DE SUITE en français.
 * À Noël, une fois sur deux un film de Noël récent. À Halloween, une fois sur deux un film d'Halloween, en AFFICHE seulement : jamais sa bande-annonce, des enfants passent devant la télé.
 * Un titre n'entre ici qu'après trois vérifications : bande-annonce française tout public, source en VF trouvée par les add-ons, lien qui répond.
 */
object FreshReleases {
    /** [trailer] nul = affiche seule. [event] : « christmas », « halloween » ou nul (nouveauté). */
    class Ready(val item: MetaPreview, val trailer: String?, val event: String?)
    private class Candidate(val item: MetaPreview, val event: String?)
    private class Seen(val ready: Ready?, val at: Long)
    private const val KEEP = 12 * 3600_000L // au-delà de 12 h, on revérifie (un lien peut disparaître)
    private val seen = LinkedHashMap<String, Seen>()
    private var addonsKey = ""
    private var candidates: List<Candidate> = emptyList()
    private var candidatesAt = 0L

    @Synchronized fun ready(): List<Ready> = seen.values.filter { System.currentTimeMillis() - it.at < KEEP }.mapNotNull { it.ready }
    @Synchronized fun clear() { seen.clear(); addonsKey = ""; candidates = emptyList() }
    @Synchronized private fun put(id: String, r: Ready?) { seen[id] = Seen(r, System.currentTimeMillis()) }
    @Synchronized private fun known(id: String) = seen[id]?.let { System.currentTimeMillis() - it.at < KEEP } == true
    @Synchronized private fun sameAddons(key: String) { if (key != addonsKey) { seen.clear(); addonsKey = key } }

    /** Vérifie les nouveautés une par une, jusqu'à [target] titres prêts ou [max] essais. [go] faux = on s'arrête (quelqu'un utilise la télé). */
    suspend fun prepare(target: Int = 12, max: Int = 30, kidsOnly: Boolean = false, go: () -> Boolean = { true }) {
        val addons = Tvo.store.allowed(Tvo.store.addons.value)
        sameAddons(addons.joinToString("|") { it.url })
        if (candidates.isEmpty() || System.currentTimeMillis() - candidatesAt > KEEP) { candidates = load(kidsOnly); candidatesAt = System.currentTimeMillis() }
        var tries = 0
        for (c in candidates) {
            val m = c.item
            if (!go() || ready().size >= target || tries >= max) return
            if (known(m.id)) continue
            tries++
            val poster = c.event == "halloween"
            val key = if (poster) null else Tmdb.trailerFamilyFr(m.type, m.id, kidsOnly)
            val ok = (if (poster) Tmdb.posterOk(m.id, kidsOnly) else key != null) && watchableInFrench(m)
            kotlinx.coroutines.currentCoroutineContext().ensureActive() // profil changé entre-temps : ce résultat ne vaut plus
            put(m.id, if (ok) Ready(m, key, c.event) else null)
        }
    }

    /** Les titres à vérifier : films de la fête et nouveautés en alternance. Un film de la fête reste un film de la fête, même s'il est aussi une nouveauté. */
    private suspend fun load(kidsOnly: Boolean): List<Candidate> {
        val ev = Tmdb.currentEvent()?.takeIf { it == "christmas" || it == "halloween" }
        val season = ev?.let { Tmdb.seasonFilms(it, kidsOnly) }.orEmpty().map { Candidate(it, ev) }
        val fresh = Tmdb.freshVod(kidsOnly).map { Candidate(it, null) }
        return (0 until maxOf(season.size, fresh.size)).flatMap { listOfNotNull(season.getOrNull(it), fresh.getOrNull(it)) }.let { l -> val ids = season.map { it.item.id }.toSet(); l.filter { it.event != null || it.item.id !in ids } }
    }

    /** Vrai si au moins une source en VF (ou MULTI avec piste française) répond maintenant. */
    private suspend fun watchableInFrench(m: MetaPreview): Boolean {
        val imdb = Tmdb.imdbId(m.id) ?: return false
        val vid = if (m.type == "series") "$imdb:1:1" else imdb
        val addons = Tvo.store.allowed(Tvo.store.addons.value)
        // On s'arrête au premier add-on qui a une bonne source, sans attendre les plus lents
        return withTimeoutOrNull(25_000) {
            flow { Tvo.client.streams(addons, m.type, vid).collect { a -> emit(a.items.filter { usable(it) }.sortedByDescending { langRank(srcLang(it)) * 10 + it.quality }.take(3).any { works(it) }) } }.firstOrNull { it }
        } == true
    }

    private val CAM = Regex("\\b(cam|camrip|hdcam|ts|hdts|telesync|tc|hdtc|telecine|screener|dvdscr)\\b", RegexOption.IGNORE_CASE)
    internal fun usable(s: StreamItem): Boolean {
        val t = "${s.name} ${s.title}"; val l = t.lowercase()
        if (s.url?.startsWith("http") != true || Tvo.store.isBad(s.url) || CAM.containsMatchIn(t)) return false // pas de film filmé au cinéma
        if ("⬇" in t || "uncached" in l || "non en cache" in l || "[dl]" in l) return false // à télécharger d'abord
        return srcLang(s) in setOf("VF", "VFQ", "MULTI")
    }

    private val http by lazy { Tvo.http.newBuilder().connectTimeout(5, java.util.concurrent.TimeUnit.SECONDS).readTimeout(5, java.util.concurrent.TimeUnit.SECONDS).followRedirects(true).build() }
    /** Même test que la page Sources : le lien mène à une vraie vidéo ; un MULTI doit vraiment contenir du français quand on peut le lire. */
    private suspend fun works(s: StreamItem): Boolean = withContext(Dispatchers.IO) {
        val u = s.url!!
        val ok = runCatching {
            http.newCall(okhttp3.Request.Builder().url(u).head().apply { s.headers.forEach { (k, v) -> header(k, v) } }.build()).execute().use { r ->
                val ct = r.header("Content-Type").orEmpty().lowercase(); val len = r.header("Content-Length")?.toLongOrNull() ?: -1L
                (r.isSuccessful || r.code == 405) && !ct.startsWith("text/html") && "json" !in ct && (".m3u8" in u || "mpegurl" in ct || len !in 1..60_000_000L)
            }
        }.getOrDefault(false)
        if (!ok || srcLang(s) != "MULTI") return@withContext ok
        (Tvo.store.audioHasFrench(u) ?: app.tvo.tv.player.SourceProbe.hasFrench(http, u, s.headers)?.also { Tvo.store.recordAudio(u, it) }) != false
    }
}
