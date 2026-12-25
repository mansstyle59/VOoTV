package app.tvo.tv.player

import app.tvo.tv.Tvo
import app.tvo.tv.data.PlayRequest
import app.tvo.tv.data.StreamItem

/** Sources du film / de l'épisode en cours, pour en changer depuis les lecteurs de la télé (même tri que la page Sources). */
object TvSources {
    suspend fun load(req: PlayRequest, onlyAddon: String? = null): List<StreamItem> {
        val addons = Tvo.store.allowed(Tvo.store.addons.value).filter { onlyAddon == null || it.manifest.name == onlyAddon }
        if (onlyAddon != null) Tvo.client.forgetStreams(addons, req.type, req.videoId)
        val all = Tvo.client.streamsWithin(20_000, addons, req.type, req.videoId)
        return all.filter { s ->
            val t = (s.name + " " + s.title).lowercase()
            s.url != null && !Tvo.store.isBad(s.url) && "⬇" !in t && "uncached" !in t && "non en cache" !in t && "[dl]" !in t
        }.distinctBy { it.url }.map { it to app.tvo.tv.ui.langRank(lang(it)) * 10 + it.quality }.sortedByDescending { it.second }.map { it.first }
    }

    fun lang(s: StreamItem): String = app.tvo.tv.ui.srcLang(s)

    fun label(s: StreamItem): String =
        listOf(app.tvo.tv.data.AddonClient.qualityLabel(s.quality), lang(s)).filter { it.isNotEmpty() }.joinToString(" · ") + " — " + s.addonName

    /** Même film / épisode avec une autre source, reprise à [at] ms. */
    fun switched(req: PlayRequest, s: StreamItem, at: Long): PlayRequest =
        req.copy(url = s.url ?: req.url, headers = s.headers, subtitles = (s.subtitles + req.subtitles).distinctBy { it.url }.take(40),
            startPosition = at, bingeGroup = s.bingeGroup, addonName = s.addonName, sourceName = s.name + s.title, auto = false, rec = 0, tried = emptyList(), started = false)

    /** Langue de la source en cours, pour la remplacer par une source de la même langue. */
    fun langOf(req: PlayRequest, list: List<StreamItem>): String = list.firstOrNull { it.url == req.url }?.let(::lang)
        ?: lang(StreamItem(req.addonName.orEmpty(), req.sourceName.orEmpty(), "", req.url, null, null, emptyMap(), emptyList(), null, 0))

    /** Internet répond-il (adresses connues ou serveurs des add-ons) ? Sinon, inutile de changer de source : on attend qu'il revienne. */
    suspend fun online(): Boolean = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val own = Tvo.store.addons.value.mapNotNull { a -> runCatching { java.net.URI(a.url.replace("stremio://", "https://")).let { it.host to (if (it.port > 0) it.port else if (it.scheme == "http") 80 else 443) } }.getOrNull() }
        (listOf("1.1.1.1" to 443, "8.8.8.8" to 443) + own.filter { it.first != null }.distinct().take(3)).any { (h, p) ->
            runCatching { java.net.Socket().use { it.connect(java.net.InetSocketAddress(h, p), 2_500) } }.isSuccess }
    }

    /** Attend le retour d'Internet (10 minutes au plus). Faux s'il n'est pas revenu. */
    suspend fun awaitOnline(onWait: () -> Unit = {}): Boolean {
        val end = android.os.SystemClock.elapsedRealtime() + 10 * 60_000L
        while (!online()) {
            if (android.os.SystemClock.elapsedRealtime() > end) return false
            onWait(); kotlinx.coroutines.delay(3_000)
        }
        return true
    }

    /**
     * MPV et VLC : que relancer après une coupure à [at] ms ? Même lien, puis lien neuf, puis une autre source de la même langue ; null = on prévient.
     * [healthy] : le film tournait normalement depuis une minute, on repart de zéro.
     */
    suspend fun afterCut(req: PlayRequest, at: Long, started: Boolean, healthy: Boolean): PlayRequest? {
        if (!awaitOnline()) return null
        val n = if (healthy) 0 else req.rec
        val again = req.copy(startPosition = at, rec = n + 1, started = started)
        if (started && n == 0) { kotlinx.coroutines.delay(1_000); return again }
        if (req.live) return if (n < Recovery.MAX_RECONNECT) { kotlinx.coroutines.delay(Recovery.reconnectDelayMs(n)); again } else null
        if (n == (if (started) 1 else 0))
            Recovery.sameFile(req, load(req, onlyAddon = req.addonName))?.let { return switched(req, it, at).copy(rec = n + 1, auto = req.auto, tried = req.tried, started = started) }
        val tried = (if (healthy) emptyList() else req.tried) + req.url
        if (!Recovery.canSwitch(started, req.auto, tried.size - 1)) return null
        val list = load(req)
        return Recovery.nextSource(list, tried.toSet(), langOf(req, list), ::lang)?.let { switched(req, it, at).copy(auto = true, tried = tried, rec = 1, started = started) }
    }
}
