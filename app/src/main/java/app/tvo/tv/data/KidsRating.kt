package app.tvo.tv.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Profil Kids : uniquement des titres pour les 0 à 8 ans (décision de Denis, 29/12/2026).
 * - La classification américaine décide : G, TV-Y, TV-Y7 ou TV-G passent ; PG, TV-PG et au-dessus sont refusés.
 * - Un classement français, anglais ou allemand au-dessus de 8 ans fait refuser le titre, même s'il est « G » aux États-Unis.
 * - Sans classement américain : il faut un classement « tous publics » ailleurs ET le genre Famille ou Enfants.
 * - Aucun classement connu : refusé.
 * Même règle sur mobile (kidsRatingOk dans app.js) : garder les deux identiques.
 */
object KidsRating {
    private val US_OK = setOf("G", "TV-Y", "TV-Y7", "TV-Y7-FV", "TV-G")
    private val NONE = setOf("", "NR", "UR", "NOT RATED", "UNRATED")
    private val KIDS = setOf(16, 10751, 10762)
    // 18 drame, 80 policier, 10763 journal, 10764 téléréalité, 10766 feuilleton, 10767 talk-show
    private val GROWN_UP = setOf(18, 80, 10763, 10764, 10766, 10767)
    private val FAMILY = setOf(10751, 10762)
    // 27 horreur, 53 thriller, 10752 guerre, 10768 guerre et politique
    private val SCARY = setOf(27, 53, 10752, 10768)

    fun ok(us: List<String>, others: List<String>, genres: Set<Int>, tv: Boolean = false): Boolean {
        if (genres.none { it in KIDS } || genres.any { it in SCARY }) return false
        val u = us.map { it.trim().uppercase() }.filter { it !in NONE }
        if (u.any { it !in US_OK }) return false
        // Séries : pas de drame, policier, téléréalité ou feuilleton « familial » (plutôt pour les grands), et « TV-G » demande le genre Famille ou Enfants
        if (tv && 10762 !in genres && (genres.any { it in GROWN_UP } || ("TV-G" in u && 10751 !in genres))) return false
        val ages = others.mapNotNull(FamilySafe::age)
        if (ages.any { it > 8 }) return false
        return u.isNotEmpty() || (ages.isNotEmpty() && ages.all { it < 8 } && genres.any { it in FAMILY })
    }

    /** Même décision à partir de la fiche TMDB (avec release_dates pour un film, content_ratings pour une série). */
    fun ok(d: JsonObject, tv: Boolean): Boolean {
        fun JsonObject.str(k: String) = (this[k] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content
        fun JsonObject.list(k: String) = (this[k] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
        if (d.str("adult") == "true") return false
        val by = (d[if (tv) "content_ratings" else "release_dates"] as? JsonObject)?.list("results").orEmpty().associate { c ->
            c.str("iso_3166_1").orEmpty() to (if (tv) listOfNotNull(c.str("rating")) else c.list("release_dates").mapNotNull { it.str("certification") })
        }
        return ok(by["US"].orEmpty(), listOf("FR", "GB", "DE").flatMap { by[it].orEmpty() }, d.list("genres").mapNotNull { it.str("id")?.toIntOrNull() }.toSet(), tv)
    }
}
