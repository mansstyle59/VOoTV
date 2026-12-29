package app.tvo.tv.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Titres mis en avant : rangées, Top 10, affiches du haut et tuiles. La recherche, Ma liste et les reprises ne sont pas concernées.
 * Écartés : contenus adultes, Noël en dehors de sa période, titres jamais traduits en français.
 * Même règle sur mobile (« Titres mis en avant » dans app.js), garder les deux identiques.
 */
object Featured {
    /** Nombre de titres dans la grande affiche du haut (décision de Denis, 29/12/2026). */
    const val HERO_MAX = 6

    private val XMAS_NAME = Regex("\\b(noel|christmas|xmas|santa claus|santa clause|pole express|polar express|grinch|krampus)\\b")
    private val XMAS_TEXT = Regex("\\b(noel|christmas)\\b")
    private val ADULT_NAME = Regex("\\b(hentai|nukitashi|redo of healer|kaifuku jutsushi|interspecies reviewers|ishuzoku reviewers|yosuga no sora)\\b")
    private val ADULT_TEXT = Regex("\\b(hentai|ecchi|erotique|erotic|pornographique)\\b")
    private val FOREIGN = Regex("[\\u3040-\\u30ff\\u3400-\\u9fff\\uac00-\\ud7af\\u0600-\\u06ff\\u0400-\\u04ff\\u0e00-\\u0e7f\\u0900-\\u097f]")
    private val MARKS = Regex("\\p{Mn}+")
    /** Animation, famille, romance, téléfilm : « Noël » dans le résumé suffit. */
    private val XMAS_GENRES = setOf(16, 10751, 10749, 10770)

    fun plain(t: String?): String = java.text.Normalizer.normalize(t.orEmpty().lowercase().replace("œ", "oe"), java.text.Normalizer.Form.NFD).replace(MARKS, "")

    private fun JsonObject.str(k: String) = (this[k] as? JsonPrimitive)?.content?.takeIf { it != "null" }
    private fun JsonObject.names() = plain(listOf("title", "name", "original_title", "original_name").joinToString(" | ") { str(it).orEmpty() })
    private fun JsonObject.genres(): List<Int> = (this["genre_ids"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content?.toIntOrNull() }
        ?: (this["genres"] as? JsonArray)?.mapNotNull { (it as? JsonObject)?.str("id")?.toIntOrNull() }.orEmpty()

    /** Période de Noël : du 15 novembre au 25 décembre (voir Tmdb.currentEvent). */
    private val xmasTime: Boolean get() = Tmdb.currentEvent() == "christmas"

    fun adult(o: JsonObject): Boolean = o.str("adult") == "true" || ADULT_NAME.containsMatchIn(o.names()) || (16 in o.genres() && ADULT_TEXT.containsMatchIn(plain(o.str("overview"))))
    private fun xmas(o: JsonObject): Boolean = XMAS_NAME.containsMatchIn(o.names()) || (o.genres().any { it in XMAS_GENRES } && XMAS_TEXT.containsMatchIn(plain(o.str("overview"))))
    /** Vrai : à retirer d'une rangée d'add-on, même si le titre est bien traduit. */
    fun banned(o: JsonObject): Boolean = adult(o) || (!xmasTime && xmas(o))

    /** Titre resté dans sa langue : écriture étrangère, fiche sans résumé français, ou titre étranger identique à l'original et peu connu ici (La casa de papel reste). */
    fun untranslated(o: JsonObject): Boolean {
        val name = o.str("title") ?: o.str("name") ?: ""; val lang = o.str("original_language") ?: "fr"
        if (FOREIGN.containsMatchIn(name)) return true
        if (lang == "fr") return false
        if (o.str("overview").isNullOrBlank()) return true
        return lang != "en" && name == (o.str("original_title") ?: o.str("original_name")) && (o.str("vote_count")?.toIntOrNull() ?: 0) < 1000
    }

    fun ok(o: JsonObject): Boolean = !banned(o) && !untranslated(o)

    /** Carte d'add-on introuvable sur TMDB : même tri, avec le peu qu'on sait d'elle. */
    fun ok(m: MetaPreview): Boolean {
        val t = plain(m.name + " | " + m.description.orEmpty())
        return !ADULT_NAME.containsMatchIn(t) && !ADULT_TEXT.containsMatchIn(t) && (xmasTime || !XMAS_NAME.containsMatchIn(plain(m.name)))
    }

    /** La série Harry Potter (HBO, 2026) porte le même nom que les films : on le précise. */
    fun showName(type: String, name: String): String = if (type == "series" && plain(name).trim() == "harry potter") "Harry Potter, la série" else name

    /** Titres déjà montrés : même identifiant, ou même nom (à un an près pour un film, quelle que soit la saison pour une série). */
    class Titles {
        private val ids = HashSet<String>()
        private val names = HashMap<String, MutableList<Int>>()
        private fun key(m: MetaPreview) = m.type + "|" + TitleMatch.words(TitleMatch.clean(m.name, null).first).joinToString("")
        private fun year(m: MetaPreview) = m.releaseInfo?.take(4)?.toIntOrNull() ?: 0
        operator fun contains(m: MetaPreview): Boolean = m.id in ids || names[key(m)].orEmpty().any { y -> m.type != "movie" || y == 0 || year(m) == 0 || kotlin.math.abs(y - year(m)) <= 1 }
        fun add(m: MetaPreview) { ids += m.id; names.getOrPut(key(m)) { mutableListOf() } += year(m) }
    }

    private val NUMBER = Regex("\\d+|i{2,3}|iv|vi{0,3}|chapitre|partie|volume|episode")
    private val LINK = setOf("de", "du", "des", "d", "en", "au", "aux", "sur", "dans", "pour", "sans", "est", "qui", "n", "s", "of", "in")
    /** Saga d'un film d'après le début de son titre (« harry potter », « toy story ») : évite dix films de la même saga sur une page. */
    fun sagaKey(m: MetaPreview): String? {
        if (m.type != "movie") return null
        val w = TitleMatch.words(TitleMatch.clean(m.name, null).first).filter { !NUMBER.matches(it) }
        return if (w.isEmpty()) null else w.take(if (w.size > 2 && w[1] in LINK) 3 else 2).joinToString(" ")
    }
}
