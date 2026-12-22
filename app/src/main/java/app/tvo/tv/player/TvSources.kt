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
            startPosition = at, bingeGroup = s.bingeGroup, addonName = s.addonName, sourceName = s.name + s.title, auto = false, rec = 0)

    /**
     * MPV et VLC : que relancer après une coupure à [at] ms ? Même lien, puis lien neuf, puis encore le même lien ; null = on prévient.
     * [healthy] : le film tournait normalement depuis une minute, on repart de zéro.
     */
    suspend fun afterCut(req: PlayRequest, at: Long, started: Boolean, healthy: Boolean): PlayRequest? {
        val n = if (healthy) 0 else req.rec
        val again = req.copy(startPosition = at, rec = n + 1)
        suspend fun fresh() = Recovery.sameFile(req, load(req, onlyAddon = req.addonName))?.let { switched(req, it, at).copy(rec = n + 1) }
        if (!started && n == 0) return fresh()
        return when (n) {
            0 -> { kotlinx.coroutines.delay(1_000); again }
            1 -> fresh() ?: again
            2 -> { kotlinx.coroutines.delay(4_000); again }
            else -> null
        }
    }
}
