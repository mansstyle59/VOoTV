package app.tvo.tv.ui

import kotlinx.coroutines.ensureActive
import app.tvo.tv.Tvo
import app.tvo.tv.data.IdleCat
import app.tvo.tv.data.IdleMix
import app.tvo.tv.data.MetaPreview
import app.tvo.tv.data.StreamItem
import app.tvo.tv.data.Tmdb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Titres de l'écran de veille (demande de Denis) : au cinéma, tendances du jour, tendances de la semaine (avec le top 10) et nouveautés, à tour de rôle (voir IdleMix).
 * À Noël s'ajoute la catégorie des films de Noël récents ; à Halloween, celle des films d'Halloween, en AFFICHE seulement : jamais leur bande-annonce, des enfants passent devant la télé.
 * Un titre n'entre ici qu'après trois vérifications : bande-annonce française tout public, source en VF trouvée par les add-ons, lien qui répond.
 * Seule exception : un film encore seulement au cinéma n'a pas de source. Il passe avec « Pas encore disponible » à la place du bouton Regarder ([Ready.locked]).
 */
object FreshReleases {
    /** [trailer] nul = affiche seule. [event] : « christmas », « halloween » ou nul. [rank] : place dans le top 10 de la semaine. [locked] : seulement au cinéma, rien à lire. */
    class Ready(val item: MetaPreview, val trailer: String?, val cat: IdleCat, val event: String?, val rank: Int?, val locked: Boolean)
    private class Candidate(val item: MetaPreview, val cat: IdleCat, val event: String?, val rank: Int?)
    private class Seen(val ready: Ready?, val at: Long)
    private const val KEEP = 12 * 3600_000L // au-delà de 12 h, on revérifie (un lien peut disparaître)
    private const val RETRY = 30 * 60_000L // une liste n'a pas répondu : on la redemande plus tôt
    private val seen = LinkedHashMap<String, Seen>()
    private var addonsKey = ""
    private var candidates: List<Candidate> = emptyList()
    private var candidatesAt = 0L

    @Synchronized fun ready(): List<Ready> = seen.values.filter { System.currentTimeMillis() - it.at < KEEP }.mapNotNull { it.ready }
    @Synchronized fun clear() { seen.clear(); addonsKey = ""; candidates = emptyList() }
    @Synchronized private fun put(id: String, r: Ready?) { seen[id] = Seen(r, System.currentTimeMillis()) }
    @Synchronized private fun known(id: String) = seen[id]?.let { System.currentTimeMillis() - it.at < KEEP } == true
    @Synchronized private fun sameAddons(key: String) { if (key != addonsKey) { seen.clear(); addonsKey = key } }

    /**
     * Vérifie les titres un par un, jusqu'à [stock] titres prêts et jamais passés dans chaque catégorie, ou [max] essais.
     * [go] faux = on s'arrête (quelqu'un utilise la télé). À rappeler régulièrement : le stock se refait à mesure que les titres passent.
     */
    suspend fun prepare(stock: Int = 4, max: Int = 30, kidsOnly: Boolean = false, go: () -> Boolean = { true }) {
        // TEMPORAIRE : pas de clé TMDB sur GitHub, donc des titres d'essai
        IdleCat.entries.forEach { c -> (1..2).forEach { i ->
            val lock = c == IdleCat.CINEMA
            val id = "tmdb:movie:${c.ordinal}$i"
            put(id, Ready(MetaPreview(id, "movie", "Film essai ${c.name} $i", description = "Résumé d'essai pour vérifier la mise en page de l'écran de veille sur la télé.", releaseInfo = "2026", imdbRating = "7.4", genres = listOf("Family", "Animation")),
                "aqz-KE-bpKQ", c, if (c == IdleCat.SEASON) "christmas" else null, if (c == IdleCat.TREND_WEEK) i else null, lock)) } }
        if (true) return
        val addons = Tvo.store.allowed(Tvo.store.addons.value)
        sameAddons(addons.joinToString("|") { it.url })
        if (candidates.isEmpty() || System.currentTimeMillis() - candidatesAt > KEEP) {
            val lists = load(kidsOnly)
            candidates = IdleMix.mix(lists) { it.item.id }.map { it.second }
            android.util.Log.i("VEILLE", "listes " + lists.mapValues { it.value.size } + " candidats " + candidates.size + " addons " + addons.size)
            candidatesAt = System.currentTimeMillis() - if (lists.values.any { it.isEmpty() }) KEEP - RETRY else 0L
        }
        val before = Tvo.store.idlePlayed().toSet()
        var tries = 0
        // Les titres jamais passés d'abord ; les autres seulement s'il n'y a presque plus rien à montrer
        for (c in candidates.sortedBy { it.item.id in before }) {
            val m = c.item
            if (!go() || tries >= max) return
            if (known(m.id)) continue
            val ready = ready()
            if (m.id in before) { if (ready.size >= 12) return }
            else { val played = Tvo.store.idlePlayed(); if (ready.count { it.cat == c.cat && it.item.id !in played } >= stock) continue }
            tries++
            val poster = c.event == "halloween"
            val key = if (poster) null else Tmdb.trailerFamilyFr(m.type, m.id, kidsOnly)
            val clean = if (poster) Tmdb.posterOk(m.id, kidsOnly) else key != null
            val locked = clean && !poster && m.type == "movie" && Tmdb.cinemaOnly(m.id)
            val ok = clean && (locked || watchableInFrench(m))
            kotlinx.coroutines.currentCoroutineContext().ensureActive() // profil changé entre-temps : ce résultat ne vaut plus
            android.util.Log.i("VEILLE", "verif ${c.cat} rang=${c.rank} ${m.name} ba=${key != null} cinema=$locked ok=$ok")
            put(m.id, if (ok) Ready(m, key, c.cat, c.event, c.rank, locked) else null)
        }
    }

    /** Les titres à vérifier, par catégorie. Un film de la fête reste un film de la fête, même s'il est aussi dans une autre liste. */
    private suspend fun load(kidsOnly: Boolean): Map<IdleCat, List<Candidate>> {
        val ev = Tmdb.currentEvent()?.takeIf { it == "christmas" || it == "halloween" }
        val season = ev?.let { Tmdb.seasonFilms(it, kidsOnly) }.orEmpty()
        val seasonIds = season.map { it.id }.toSet()
        val top = Tmdb.top10(null).mapIndexed { i, m -> m.id to i + 1 }.toMap()
        fun list(cat: IdleCat, items: List<MetaPreview>) = cat to items.filter { it.id !in seasonIds }.map { Candidate(it, cat, null, top[it.id]) }
        val lists = mapOf(
            list(IdleCat.CINEMA, Tmdb.idleCinema(kidsOnly)),
            list(IdleCat.TREND_DAY, Tmdb.idleTrends("day", kidsOnly).filter { it.id !in top }), // le top 10 reste dans la semaine
            list(IdleCat.TREND_WEEK, Tmdb.idleTrends("week", kidsOnly)),
            list(IdleCat.NEW, Tmdb.freshVod(kidsOnly)),
        )
        return if (ev == null) lists else lists + (IdleCat.SEASON to season.map { Candidate(it, IdleCat.SEASON, ev, null) })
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
