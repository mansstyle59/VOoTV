package app.tvo.tv.player

import app.tvo.tv.data.PlayRequest
import app.tvo.tv.data.StreamItem

/** Que faire quand la lecture échoue ou se fige : décisions seulement, le lecteur les applique. */
object Recovery {
    enum class Step { Reconnect, RefreshLink, NextSource, GiveUp }

    const val MAX_RECONNECT = 3
    const val MAX_SOURCES = 3

    /**
     * @param http code de réponse du serveur, ou null (coupure réseau, délai dépassé)
     * @param started le film avait déjà commencé
     * @param auto source choisie par TVO (reprise, épisode suivant) : on ne change jamais une source choisie à la main
     */
    fun next(http: Int?, started: Boolean, auto: Boolean, reconnects: Int, refreshed: Boolean, sourcesTried: Int): Step {
        val dead = isDead(http)
        // Beaucoup de liens passent par l'add-on, qui en fabrique un neuf à chaque demande : un seul nouvel essai suffit souvent
        if (dead && started && reconnects == 0) return Step.Reconnect
        if (!dead && http != 416 && reconnects < MAX_RECONNECT) return Step.Reconnect
        if (!refreshed) return Step.RefreshLink // lien expiré : on redemande le même fichier à l'add-on
        if (auto && !started && sourcesTried < MAX_SOURCES) return Step.NextSource
        return Step.GiveUp
    }

    fun isDead(http: Int?) = http == 401 || http == 403 || http == 404 || http == 410

    fun reconnectDelayMs(attempt: Int): Long = 1_000L shl attempt.coerceIn(0, 3)

    private fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    /** Le même fichier, avec un lien tout neuf. Null si l'add-on ne le propose plus ou redonne le même lien mort. */
    fun sameFile(req: PlayRequest, fresh: List<StreamItem>): StreamItem? {
        val name = req.sourceName?.let(::norm)?.takeIf { it.isNotEmpty() } ?: return null
        val mine = fresh.filter { it.addonName == req.addonName && it.url != null }
        val same = mine.filter { norm(it.name + it.title) == name }.ifEmpty { mine.filter { norm(it.name) == name } }
        if (same.any { it.url == req.url }) return null
        return same.singleOrNull() ?: same.firstOrNull { req.bingeGroup != null && it.bingeGroup == req.bingeGroup }
    }

    /** La meilleure source en dessous de [quality] (4 = 4K, 3 = 1080p…), dans la même langue ; à défaut la première version française (certains add-ons, comme Lumio, n'écrivent pas la langue). Qualité inconnue écartée. */
    fun lighterSource(list: List<StreamItem>, current: String, quality: Int, lang: String, langOf: (StreamItem) -> String): StreamItem? =
        list.filter { it.url != null && it.url != current && it.quality in 1 until quality }.let { l ->
            l.filter { langOf(it) == lang && lang.isNotEmpty() }.maxByOrNull { it.quality }
                ?: l.filter { langOf(it) in FRENCH }.maxByOrNull { it.quality } ?: l.filter { langOf(it) == lang }.maxByOrNull { it.quality }
        }
    private val FRENCH = setOf("VF", "MULTI", "VFQ")

    /** La source suivante de la liste (déjà triée), dans la même langue que celle qui a échoué. */
    fun nextSource(list: List<StreamItem>, tried: Set<String>, lang: String, langOf: (StreamItem) -> String): StreamItem? {
        val left = list.filter { it.url != null && it.url !in tried }
        return left.firstOrNull { langOf(it) == lang } ?: left.firstOrNull().takeIf { lang.isEmpty() }
    }
}

/** Lien mort : inutile de le redemander quatre fois, le lecteur passe tout de suite à la suite (gain d'environ 3 secondes). */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal object DeadLinkPolicy : androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy() {
    override fun getRetryDelayMsFor(info: androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo): Long {
        val e = info.exception as? androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
        return if (Recovery.isDead(e?.responseCode)) androidx.media3.common.C.TIME_UNSET else super.getRetryDelayMsFor(info)
    }
}
