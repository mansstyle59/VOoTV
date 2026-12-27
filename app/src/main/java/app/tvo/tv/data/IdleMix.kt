package app.tvo.tv.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Catégories de l'écran de veille, dans l'ordre où elles tournent. [SEASON] : films de Noël ou d'Halloween, seulement à ces périodes. */
enum class IdleCat { CINEMA, TREND_DAY, TREND_WEEK, NEW, SEASON }

/** Rotation de l'écran de veille : mélange des listes et choix du titre suivant (sans réseau ni écran). */
object IdleMix {
    /** Un titre de chaque catégorie à tour de rôle. Un titre présent dans plusieurs listes n'est gardé qu'une fois. */
    fun <T> mix(lists: Map<IdleCat, List<T>>, id: (T) -> String): List<Pair<IdleCat, T>> {
        val queues = IdleCat.entries.mapNotNull { c -> lists[c]?.iterator()?.let { c to it } }
        val taken = HashSet<String>()
        return buildList {
            do {
                var added = false
                for ((cat, q) in queues) while (q.hasNext()) {
                    val t = q.next()
                    if (taken.add(id(t))) { add(cat to t); added = true; break }
                }
            } while (added)
        }
    }

    /**
     * Titre suivant parmi [ready] : jamais passé d'abord, dans la catégorie qui suit [last]. Quand tout est passé, le plus anciennement vu.
     * [played] : identifiants déjà passés, du plus ancien au plus récent.
     */
    fun <T> pick(ready: List<T>, played: List<String>, last: IdleCat?, id: (T) -> String, cat: (T) -> IdleCat): T? {
        val order = IdleCat.entries
        val start = if (last == null) 0 else last.ordinal + 1
        val new = ready.filter { id(it) !in played }.groupBy(cat)
        for (i in order.indices) new[order[(start + i) % order.size]]?.let { return it.random() }
        return ready.minByOrNull { played.lastIndexOf(id(it)) }
    }
}

/** Un film est-il seulement au cinéma en France, sans sortie numérique ou en disque nulle part ? (fiche TMDB avec release_dates) */
object CinemaOnly {
    // Types TMDB : 2 sortie limitée, 3 cinéma, 4 numérique, 5 disque, 6 télévision
    fun check(d: JsonObject, today: java.time.LocalDate): Boolean {
        fun JsonObject.str(k: String) = (this[k] as? JsonPrimitive)?.content
        fun JsonObject.list(k: String) = (this[k] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
        fun day(s: String?) = runCatching { java.time.LocalDate.parse(s!!.take(10)) }.getOrNull()
        // Vieux film ressorti en salle : il est disponible ailleurs depuis longtemps, même si TMDB ne le dit pas
        val first = day(d.str("release_date")) ?: return false
        if (first < today.minusYears(1)) return false
        val all = (d["release_dates"] as? JsonObject)?.list("results").orEmpty()
            .flatMap { c -> c.list("release_dates").mapNotNull { r -> day(r.str("release_date"))?.let { Triple(c.str("iso_3166_1"), r.str("type")?.toIntOrNull(), it) } } }
        if (all.any { (_, type, at) -> type in 4..6 && at <= today }) return false
        return all.any { (country, type, at) -> country == "FR" && type in 2..3 && at <= today && at >= today.minusDays(90) }
    }
}
