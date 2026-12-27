package app.tvo.tv.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Écran de veille : des enfants passent devant la télé, donc rien qui fait peur et rien pour adultes, quel que soit le profil.
 * On croise le classement français, les classements américain, anglais et allemand, les genres et les mots-clés.
 * Dans le doute, le titre est refusé.
 */
object FamilySafe {
    // 27 horreur, 53 thriller, 80 crime, 10752 guerre, 9648 mystère, 10768 guerre et politique, 37 western
    private val SCARY = setOf(27, 53, 80, 10752, 9648, 10768, 37)
    private val KIDS = setOf(16, 10751, 10762)
    private val BAD_WORDS = Regex("horror|slasher|gore|splatter|serial killer|murder|demon|exorcis|haunted|zombie|tortur|rape|suicide|adult animation|adult cartoon|erotic|softcore|nudity|sex scene|sex comedy|sexual content|graphic violence|psychological thriller|cannibal|satan|drug addiction|drug abuse|drug dealer")

    /** Âge minimum d'un classement ; nul s'il ne dit rien (« NR ») ; 18 s'il est inconnu. */
    fun age(cert: String): Int? = when (val c = cert.trim().uppercase().removePrefix("-")) {
        "", "NR", "UR", "NOT RATED", "UNRATED" -> null
        "U", "TP", "ALL", "G", "TV-Y", "TV-G", "TOUS PUBLICS" -> 0
        "TV-Y7", "TV-Y7-FV" -> 7
        "PG", "TV-PG" -> 8
        "12A" -> 12
        "PG-13" -> 13
        "TV-14" -> 14
        "R", "NC-17", "TV-MA", "R18" -> 18
        else -> c.toIntOrNull() ?: 18
    }

    /** Premier tri sur les genres seuls, avant de lire la fiche complète. */
    fun genresOk(genres: Set<Int>, kidsOnly: Boolean): Boolean = genres.none { it in SCARY } && (!kidsOnly || genres.any { it in KIDS })

    /** @param kidsOnly profil enfant : seulement des titres faits pour les enfants. [poster] : affiche seule (Halloween), les genres qui font peur sont admis si le classement est sage. */
    fun ok(fr: List<String>, foreign: List<String>, genres: Set<Int>, keywords: List<String>, kidsOnly: Boolean, poster: Boolean = false): Boolean {
        val forKids = genres.any { it in KIDS }
        if (kidsOnly && !forKids) return false
        if ((!poster || kidsOnly) && (genres.any { it in SCARY } || keywords.any { BAD_WORDS.containsMatchIn(it.lowercase()) })) return false
        val f = fr.mapNotNull(::age).maxOrNull(); val o = foreign.mapNotNull(::age).maxOrNull() // le plus sévère compte
        if (o != null && o > (if (kidsOnly) 10 else 14)) return false
        if (f != null) return f <= 10
        // Pas de classement français : seulement les titres pour enfants, confirmés ailleurs ou rangés en « Famille » / « Enfants »
        return forKids && (if (o != null) o <= 10 else 10751 in genres || 10762 in genres)
    }

    /** Même décision à partir de la fiche TMDB (release_dates ou content_ratings, keywords). */
    fun ok(d: JsonObject, tv: Boolean, kidsOnly: Boolean, poster: Boolean = false): Boolean {
        fun JsonObject.str(k: String) = (this[k] as? JsonPrimitive)?.content
        fun JsonObject.list(k: String) = (this[k] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
        if (d.str("adult") == "true") return false
        val by = (d[if (tv) "content_ratings" else "release_dates"] as? JsonObject)?.list("results").orEmpty().associate { c ->
            c.str("iso_3166_1").orEmpty() to (if (tv) listOfNotNull(c.str("rating")) else c.list("release_dates").mapNotNull { it.str("certification") })
        }
        val words = (d["keywords"] as? JsonObject)?.let { it.list("keywords") + it.list("results") }.orEmpty().mapNotNull { it.str("name") }
        val genres = d.list("genres").mapNotNull { it.str("id")?.toIntOrNull() }.toSet()
        return ok(by["FR"].orEmpty(), listOf("US", "GB", "DE").flatMap { by[it].orEmpty() }, genres, words, kidsOnly, poster)
    }
}
