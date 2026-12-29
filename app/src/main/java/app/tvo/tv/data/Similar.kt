package app.tvo.tv.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * « Similaires » : recommandations et similaires TMDB, filtrés sur les genres du titre de départ puis sur les thèmes, et classés.
 * Même règle sur mobile (similarRank et similarThemes dans app.js) : garder les deux identiques.
 */
object Similar {
    private val FAMILY = setOf(10751, 10762)
    private val NOT_KIDS = setOf(27, 53, 80, 10749, 10752, 10768)
    private val DARK = setOf(27, 53, 80, 10752, 10768)
    // Actualités, télé-réalité, feuilletons quotidiens, plateaux : seulement si le titre de départ en est un
    private val SHOWS = setOf(10763, 10764, 10766, 10767)
    private fun weight(g: Int) = when (g) { 18 -> 0.5; 35, 10751 -> 0.7; 16 -> 0.3; else -> 1.0 }

    private fun str(o: JsonObject, k: String) = (o[k] as? JsonPrimitive)?.content
    private fun year(o: JsonObject) = (str(o, "release_date") ?: str(o, "first_air_date"))?.take(4)?.toIntOrNull()
    private fun ids(o: JsonObject): Set<Int> =
        ((o["genre_ids"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content?.toIntOrNull() }
            ?: (o["genres"] as? JsonArray)?.mapNotNull { g -> (g as? JsonObject)?.let { str(it, "id")?.toIntOrNull() } }
            ?: emptyList()).toSet()

    /** [origin] : fiche TMDB du titre de départ. [rec] : recommandations. [sim] : « similaires », plus bruités donc filtrés plus fort. */
    fun rank(kind: String, origin: JsonObject, rec: List<JsonObject>, sim: List<JsonObject>, kids: Boolean): List<Scored> {
        val og = ids(origin)
        val total = og.sumOf { weight(it) }
        val forKids = 10762 in og || (16 in og && 10751 in og)
        val scored = ArrayList<Scored>()
        fun add(list: List<JsonObject>, fromRec: Boolean) = list.forEachIndexed { i, c ->
            val g = ids(c)
            // Jamais un film pour une série, ni l'inverse
            if (str(c, "media_type").let { it != null && it != kind } || str(c, if (kind == "tv") "title" else "name") != null) return@forEachIndexed
            if (str(c, "id") == str(origin, "id") || str(c, "adult") == "true" || str(c, "poster_path").let { it == null || it == "null" }) return@forEachIndexed
            if ((kids || forKids) && g.none { it in FAMILY }) return@forEachIndexed
            if (kids && g.any { it in NOT_KIDS }) return@forEachIndexed
            if ((16 in g) != (16 in og) || (99 in g) != (99 in og)) return@forEachIndexed
            if ((27 in g) != (27 in og)) return@forEachIndexed // horreur avec horreur seulement
            if (35 in og && 35 !in g) return@forEachIndexed // une comédie appelle une comédie
            if (10751 in g && og.any { it in DARK }) return@forEachIndexed // pas de film de famille après un titre sombre
            if (g.any { it in SHOWS && it !in og }) return@forEachIndexed
            val share = if (total == 0.0) 0.0 else og.filter { it in g }.sumOf { weight(it) } / total
            if (total > 0.0 && share < (if (fromRec) 0.34 else 0.6)) return@forEachIndexed
            if (!fromRec && (total == 0.0 || (str(c, "vote_count")?.toIntOrNull() ?: 0) < 50)) return@forEachIndexed
            var score = (if (fromRec) 1.0 else 0.4) + 1.5 * share - 0.1 * g.count { it !in og } - 0.005 * i
            if (str(c, "original_language") == str(origin, "original_language")) score += 0.3
            val a = year(origin); val b = year(c)
            if (a != null && b != null) score += 0.2 * (1.0 - minOf(kotlin.math.abs(a - b), 20) / 20.0)
            scored.add(Scored(score, c, share))
        }
        add(rec, true)
        add(sim, false)
        return scored.sortedByDescending { it.score }.distinctBy { str(it.o, "id") }.take(if (kids) 40 else 30)
    }

    class Scored(val score: Double, val o: JsonObject, val share: Double)

    // Mots-clés techniques ou trop vagues : ils ne disent rien de l'ambiance
    private val DULL = Regex("credits? ?(scene|stinger)|stinger|based on|woman director|sequel|prequel|remake|reboot|spin.?off|imax|3d|anthology|miniseries|cartoon|live action|new york|los angeles|london|california|paris|usa", RegexOption.IGNORE_CASE)

    /** Thèmes d'un titre : ses mots-clés TMDB utiles. [answer] : réponse de /movie/ID/keywords ou /tv/ID/keywords. */
    fun themes(answer: JsonObject): Set<String> = ((answer["keywords"] ?: answer["results"]) as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
        .filter { !DULL.containsMatchIn(str(it, "name") ?: "") }.mapNotNull { str(it, "id") }.toSet()

    /** Deuxième tri, sur les thèmes : sans thème commun, il faut presque les mêmes genres. [themes] : ceux de chaque titre (nul si inconnus). */
    fun byThemes(kind: String, origin: JsonObject, scored: List<Scored>, own: Set<String>, themes: List<Set<String>?>, kids: Boolean): List<JsonObject> {
        val og = ids(origin)
        val wide = kind == "tv" && 10765 in og // « Science-fiction et fantastique » mélange sorciers et vaisseaux
        return scored.mapIndexedNotNull { i, s ->
            val k = themes.getOrNull(i); val g = ids(s.o)
            val common = if (k == null) 0 else own.count { it in k }
            val known = own.size > 1 && !k.isNullOrEmpty()
            val funny = 35 in g && 35 !in og // une comédie ne suit un titre sérieux que si le sujet est le même
            val more = g.any { it !in og } // un genre de plus sans thème commun : une autre ambiance
            val ok = if (!known) s.share >= 0.6 && !funny && g.none { it in DARK && it !in og } else common >= (if (funny || (s.share < 0.5 && og.isNotEmpty())) 2 else 1) || (s.share >= 0.8 && !wide && !more)
            if (ok) (s.score + 0.3 * minOf(common, 4)) to s.o else null
        }.sortedByDescending { it.first }.map { it.second }.take(if (kids) 40 else 20) // Kids : beaucoup seront refusés ensuite par KidsRating
    }
}
