package app.tvo.tv.player

import app.tvo.tv.Tvo
import app.tvo.tv.data.PlayRequest
import app.tvo.tv.data.StreamItem
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.withTimeoutOrNull

/** Sources du film / de l'épisode en cours, pour en changer depuis les lecteurs de la télé (même tri que la page Sources). */
object TvSources {
    suspend fun load(req: PlayRequest): List<StreamItem> {
        val addons = Tvo.store.allowed(Tvo.store.addons.value)
        val all = withTimeoutOrNull(20_000) { Tvo.client.streams(addons, req.type, req.videoId).toList().flatMap { it.items } } ?: emptyList()
        return all.filter { s ->
            val t = (s.name + " " + s.title).lowercase()
            s.url != null && !Tvo.store.isBad(s.url) && !Tvo.store.isWrong(req.videoId, s.url) && "⬇" !in t && "uncached" !in t && "non en cache" !in t && "[dl]" !in t
        }.distinctBy { it.url }.sortedByDescending { app.tvo.tv.ui.langRank(lang(it)) * 10 + it.quality }
    }

    fun lang(s: StreamItem): String = app.tvo.tv.ui.srcLang(s)

    fun label(s: StreamItem): String =
        listOf(app.tvo.tv.data.AddonClient.qualityLabel(s.quality), lang(s)).filter { it.isNotEmpty() }.joinToString(" · ") + " — " + s.addonName

    /** Même film / épisode avec une autre source, reprise à [at] ms. */
    fun switched(req: PlayRequest, s: StreamItem, at: Long): PlayRequest =
        req.copy(url = s.url ?: req.url, headers = s.headers, subtitles = (s.subtitles + req.subtitles).distinctBy { it.url }.take(40),
            startPosition = at, bingeGroup = s.bingeGroup, addonName = s.addonName)
}
