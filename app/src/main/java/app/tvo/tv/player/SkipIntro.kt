package app.tvo.tv.player

import androidx.media3.common.Tracks
import androidx.media3.extractor.metadata.id3.ChapterFrame
import androidx.media3.extractor.metadata.id3.TextInformationFrame

/** Un chapitre du fichier vidéo : début, fin, et titre quand le fichier en donne un. */
data class ChapterSpan(val startMs: Long, val endMs: Long, val title: String = "")

/**
 * « Passer le générique » et « Passer le résumé » : TVO PROPOSE un bouton, l'utilisateur appuie dessus,
 * et seulement là la lecture avance. Jamais d'avance automatique.
 *
 * Source des temps, par ordre de confiance :
 * 1. Les chapitres du fichier quand ils existent et sont lisibles (voir [chaptersFromTracks] et le lecteur MPV).
 *    Un chapitre nommé « Intro », « Opening », « Générique »… donne la fin exacte du générique ;
 *    un chapitre nommé « Recap », « Previously », « Résumé »… donne « Passer le résumé ».
 *    Limite honnête : avec Media3 1.5.1, seuls les chapitres ID3 (rares sur les flux vidéo) sont exposés ;
 *    les chapitres MP4/Matroska ne sont pas accessibles publiquement avant Media3 1.11 (non mis à jour ici
 *    pour ne pas déstabiliser les lecteurs). Le lecteur MPV, lui, lit la liste des chapitres du conteneur.
 * 2. À défaut de chapitres : une durée par défaut prudente (réglage « Passer le générique », 90 s par défaut,
 *    désactivable) appliquée seulement au tout début d'un film ou d'un épisode assez long.
 * Aucune donnée externe d'horodatages (type introdb) n'est utilisée : ces bases ne sont ni complètes
 * ni garanties, et TVO ne veut pas promettre une précision qu'il n'a pas.
 */
object SkipIntro {

    enum class Kind { INTRO, RECAP }

    data class Offer(val kind: Kind, val targetMs: Long) {
        val label: String get() = if (kind == Kind.RECAP) "Passer le résumé" else "Passer le générique"
    }

    private val introWords = listOf("intro", "opening", "générique", "generique", "main title", "titles", "cold open", "générique de début")
    private val recapWords = listOf("recap", "previously", "résumé", "resume", "récap", "recapitulatif", "récapitulatif", "précédemment", "precedemment", "last time")

    fun classify(title: String): Kind? {
        val t = title.lowercase()
        if (recapWords.any { it in t }) return Kind.RECAP
        if (introWords.any { it in t }) return Kind.INTRO
        return null
    }

    /**
     * L'offre à afficher à cette position, ou null. [dismissed] = l'utilisateur a déjà passé ou ignoré
     * l'offre pour cette vidéo : on ne la repropose pas pendant la même lecture.
     */
    fun offer(positionMs: Long, durationMs: Long, type: String, chapters: List<ChapterSpan>, defaultSec: Int, dismissed: Boolean): Offer? {
        if (dismissed || type == "tv" || type == "channel" || durationMs <= 0) return null
        // 1) Chapitres du fichier : on est DANS le chapitre du générique ou du résumé
        for (c in chapters) {
            if (c.endMs <= c.startMs || positionMs < c.startMs || positionMs >= c.endMs) continue
            val kind = classify(c.title)
                // Chapitre sans titre tout au début, de durée plausible : c'est le générique
                ?: if (c.title.isBlank() && c.startMs <= 5_000 && c.endMs in 15_000..(durationMs / 4)) Kind.INTRO else null
            if (kind != null && c.endMs < durationMs - 30_000) return Offer(kind, c.endMs)
        }
        // 2) Durée par défaut du réglage : seulement au tout début, jamais sur un contenu court
        if (defaultSec > 0) {
            val target = defaultSec * 1000L
            if (positionMs < target && durationMs > target + 120_000) return Offer(Kind.INTRO, target)
        }
        return null
    }

    /** Chapitres ID3 présents dans les pistes du flux (Media3 1.5.1). Vide dans la grande majorité des flux. */
    @androidx.media3.common.util.UnstableApi
    fun chaptersFromTracks(tracks: Tracks): List<ChapterSpan> = runCatching {
        val out = mutableListOf<ChapterSpan>()
        for (g in tracks.groups) for (i in 0 until g.length) {
            val md = g.getTrackFormat(i).metadata ?: continue
            for (j in 0 until md.length()) {
                val e = md.get(j) as? ChapterFrame ?: continue
                // Media3 1.5.1 : le tableau subFrames de ChapterFrame est privé, accès par getSubFrameCount()/getSubFrame(i) ;
                // TextInformationFrame.value (String) plutôt que values, dont la présence en 1.5.1 n'est pas établie.
                val title = (0 until e.getSubFrameCount()).map { e.getSubFrame(it) }
                    .filterIsInstance<TextInformationFrame>()
                    .firstOrNull { it.id == "TIT2" }?.value.orEmpty()
                if (e.endTimeMs > e.startTimeMs) out += ChapterSpan(e.startTimeMs.toLong(), e.endTimeMs.toLong(), title)
            }
        }
        out
    }.getOrDefault(emptyList())
}
