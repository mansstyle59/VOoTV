package app.tvo.tv.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * « Quoi regarder ? » : les envies, avec les genres TMDB exigés et refusés.
 * Même tableau sur mobile (SOI_MOODS et SOI_KIDS dans app.js) : garder les deux identiques.
 */
object Moods {
    /** [genres] : tous exigés. [no] : aucun toléré. [min] : note minimale. */
    class Rule(val genres: List<Int>, val no: List<Int>, val min: Double) {
        /** Contrôle final, film par film : une envie ne montre jamais un film hors sujet. */
        fun ok(o: JsonObject): Boolean {
            val g = (o["genre_ids"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.content?.toIntOrNull() }
            return g.containsAll(genres) && g.none { it in no }
        }
    }

    val LAUGH = Rule(listOf(35), listOf(18, 27, 53, 80, 99, 10752), 6.0)
    val FEAR = Rule(listOf(27), listOf(35, 16, 10751, 99), 6.0)
    val SUSPENSE = Rule(listOf(53), listOf(27, 35, 16, 10751, 10749, 99), 6.3)
    val ACTION = Rule(listOf(28), listOf(35, 16, 10751, 27, 10749, 99), 6.0)
    val ROMANCE = Rule(listOf(10749), listOf(27, 53, 80, 28, 10752, 16, 878, 99), 6.2)
    val EMOTION = Rule(listOf(18), listOf(27, 53, 28, 16, 80, 35, 878, 99), 7.0)
    val FAMILY = Rule(listOf(10751), listOf(27, 53, 80, 10752, 99), 6.0)
    val CARTOON = Rule(listOf(16, 10751), listOf(27, 53, 80, 10752, 99), 6.0)
    val ADVENTURE = Rule(listOf(12), listOf(27, 16, 35, 53, 80, 99), 6.0)
    val ESCAPE = Rule(listOf(878), listOf(27, 35, 16, 10749, 10751, 99), 6.0)

    // Profil Kids : toujours croisé avec « Famille », et chaque film vérifié ensuite par KidsRating
    private val KIDS_NO = listOf(27, 53, 80, 18, 10749, 10752, 99)
    val KIDS_FAMILY = Rule(listOf(10751), KIDS_NO, 0.0)
    val KIDS_LAUGH = Rule(listOf(35, 10751), KIDS_NO, 0.0)
    val KIDS_CARTOON = Rule(listOf(16, 10751), KIDS_NO, 0.0)
    val KIDS_ADVENTURE = Rule(listOf(12, 10751), KIDS_NO, 0.0)
    val KIDS_MAGIC = Rule(listOf(14, 10751), KIDS_NO, 0.0)

    /** « Sur mesure » : mélange libre, tous les genres cochés sont présents. */
    fun mix(genres: List<Int>) = Rule(genres.distinct(), emptyList(), 5.5)
}
