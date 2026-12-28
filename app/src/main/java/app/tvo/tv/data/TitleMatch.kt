package app.tvo.tv.data

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Retrouver sur TMDB le titre d'une carte d'add-on (ex. French Stream) par son nom et son année.
 * Jamais « le premier résultat » : le titre (ou le titre original) doit correspondre. Dans le doute, rien,
 * et l'affiche de l'add-on reste. Même règle sur mobile (cleanTitle, pickMatch dans app.js).
 */
object TitleMatch {
    private val YEAR = Regex("[\\[(]\\s*((?:19|20)\\d{2})[^\\])]*[\\])]")
    private val BRACKETS = Regex("\\[[^\\]]*\\]|\\((?:[^)]*(?:19|20)\\d{2}[^)]*|\\s*(?:vf|vff|vfq|vostfr|vost|vo|multi|french|truefrench|hd|4k)\\s*)\\)", RegexOption.IGNORE_CASE)
    private val SEASON = Regex("\\s*[-–:|]?\\s*\\b(?:saison\\s*\\d+|season\\s*\\d+|s\\d{1,2}(?:e\\d{1,3})?)\\b.*$", RegexOption.IGNORE_CASE)
    private val TAGS = Regex("(?:\\s*[-–|]?\\s*\\b(?:vf|vff|vfq|vostfr|vost|multi|french|truefrench|fullhd|hdrip|webrip|web-dl|bdrip|dvdrip|hdcam|1080p|720p|2160p))+\\s*$", RegexOption.IGNORE_CASE)

    /** Titre débarrassé des mentions de qualité, de langue et de saison, et l'année s'il y en a une. */
    fun clean(name: String, year: String?): Pair<String, Int?> {
        val y = year?.let { Regex("(19|20)\\d{2}").find(it)?.value } ?: YEAR.find(name)?.groupValues?.get(1)
        val t = name.replace(BRACKETS, " ").replace(SEASON, "").replace(TAGS, "").replace(Regex("\\s+"), " ").trim().trim('-', '–', '|', ':').trim()
        return t.ifEmpty { name.trim() } to y?.toIntOrNull()
    }

    private val ARTICLES = setOf("le", "la", "les", "l", "un", "une", "the", "a", "an", "et", "and")
    fun words(s: String): List<String> = java.text.Normalizer.normalize(s.lowercase().replace("œ", "oe").replace("æ", "ae"), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "").split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() && it !in ARTICLES }

    private fun str(o: JsonObject, k: String) = (o[k] as? JsonPrimitive)?.content?.takeIf { it != "null" }
    private fun year(o: JsonObject) = (str(o, "release_date") ?: str(o, "first_air_date"))?.take(4)?.toIntOrNull()
    private fun popularity(o: JsonObject) = str(o, "popularity")?.toDoubleOrNull() ?: 0.0

    /**
     * L'identifiant TMDB du bon titre parmi les [results] d'une recherche, ou nul.
     * [recent] : catalogue de nouveautés. [hasPoster] : l'add-on a déjà une affiche, on peut donc s'abstenir.
     */
    fun pick(results: List<JsonObject>, title: String, year: Int?, tv: Boolean, recent: Boolean, hasPoster: Boolean, now: Int): String? {
        val q = words(title)
        if (q.isEmpty()) return null
        val key = q.joinToString("")
        fun names(o: JsonObject) = listOfNotNull(str(o, "title"), str(o, "name"), str(o, "original_title"), str(o, "original_name")).map(::words)
        // Une série porte parfois l'année de sa saison : elle peut avoir commencé avant
        fun yearOk(o: JsonObject) = year == null || year(o)?.let { if (tv) it <= year + 1 else kotlin.math.abs(it - year) <= 1 } == true
        val usable = results.filter { str(it, "poster_path") != null && yearOk(it) }
        var found = usable.filter { o -> names(o).any { it.joinToString("") == key } }
        if (found.isEmpty() && year != null) {
            // Sous-titre en plus ou en moins, seulement avec la même année et un début de titre presque complet
            found = usable.filter { o -> year(o) == year && names(o).any { n ->
                val short = if (n.size < q.size) n else q; val long = if (n.size < q.size) q else n
                short.isNotEmpty() && long.take(short.size) == short && short.joinToString("").length * 10 >= long.joinToString("").length * 6 } }
            if (found.size > 1) return null
        }
        if (found.isEmpty()) return null
        if (year != null) return str(found.sortedWith(compareBy<JsonObject> { kotlin.math.abs((year(it) ?: 0) - year) }.thenByDescending { popularity(it) }).first(), "id")
        if (recent) found.filter { (year(it) ?: 0) >= now - 1 }.let { if (it.size == 1) return str(it[0], "id") }
        val sorted = found.sortedByDescending { popularity(it) }
        // Plusieurs titres du même nom et aucun qui domine nettement : on garde l'affiche de l'add-on
        if (sorted.size > 1 && hasPoster && popularity(sorted[0]) < 5 * popularity(sorted[1])) return null
        return str(sorted[0], "id")
    }
}
