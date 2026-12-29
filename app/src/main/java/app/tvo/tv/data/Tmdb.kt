package app.tvo.tv.data

import app.tvo.tv.Tvo
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import java.util.concurrent.ConcurrentHashMap

/**
 * TMDB (themoviedb.org) with the user's own key: French titles, summaries, images and catalogs.
 * Exposed as a built-in "virtual add-on" so rows, genres and search work like any other add-on.
 * Ids stay IMDb ("tt…") wherever possible, so stream add-ons keep working.
 */
object Tmdb {
    const val URL = "tmdb://fr"
    private const val API = "https://api.themoviedb.org/3"
    private const val IMG = "https://image.tmdb.org/t/p/"

    val MOVIE_GENRES = mapOf("Action" to 28, "Adventure" to 12, "Animation" to 16, "Comedy" to 35, "Crime" to 80,
        "Documentary" to 99, "Drama" to 18, "Family" to 10751, "Fantasy" to 14, "History" to 36, "Horror" to 27,
        "Mystery" to 9648, "Romance" to 10749, "Sci-Fi" to 878, "Thriller" to 53, "War" to 10752, "Western" to 37)
    val TV_GENRES = mapOf("Action" to 10759, "Animation" to 16, "Comedy" to 35, "Crime" to 80, "Documentary" to 99,
        "Drama" to 18, "Family" to 10751, "Mystery" to 9648, "Sci-Fi" to 10765, "War" to 10768, "Western" to 37)

    private fun cat(type: String, id: String, name: String, genres: Collection<String>? = null, search: Boolean = false) =
        CatalogDef(type, id, name, buildList {
            if (genres != null) add(ExtraDef("genre", options = genres.toList()))
            if (search) add(ExtraDef("search"))
            add(ExtraDef("skip"))
        })

    val addon = Addon(URL, AddonManifest(
        id = "tmdb", name = "TMDB", version = "3", description = "Catalogues, titres et résumés en français",
        types = listOf("movie", "series"), resources = listOf(AddonResource("catalog")),
        catalogs = listOf(
            *seasonCats().toTypedArray(),
            cat("movie", "latest", "Dernières sorties"),
            cat("movie", "now_playing", "Au cinéma en ce moment"),
            cat("movie", "recent_pop", "Nouveautés du moment"),
            cat("movie", "trending", "Films tendance cette semaine"),
            cat("movie", "popular", "Films populaires", MOVIE_GENRES.keys, search = true),
            cat("movie", "prov_8", "Nouveaux films sur Netflix"),
            cat("movie", "prov_119", "Nouveaux films sur Prime Video"),
            cat("movie", "prov_337", "Nouveautés Disney+"),
            cat("series", "latest_tv", "Nouvelles séries du moment"),
            cat("series", "trending", "Séries tendance cette semaine"),
            cat("series", "on_the_air", "Séries en cours de diffusion"),
            cat("series", "popular", "Séries populaires", TV_GENRES.keys, search = true),
            cat("series", "prov_8", "Nouvelles séries sur Netflix"),
            cat("series", "prov_119", "Nouvelles séries sur Prime Video"),
            cat("series", "prov_381", "Nouveautés Canal+"),
            cat("series", "prov_350", "Nouveautés Apple TV+"),
            cat("series", "anime", "Animés et mangas"),
            // Page Kids : beaucoup de films récents, peu de séries
            cat("movie", "kids_new", "Nouveautés pour les enfants"),
            cat("movie", "kids", "Tous les films pour enfants"),
            cat("movie", "kids_anim", "Films d'animation"),
            cat("movie", "kids_fun", "Films pour rire"),
            cat("movie", "kids_adv", "Films d'aventure"),
            cat("movie", "kids_disney", "Films pour enfants sur Disney+"),
            cat("movie", "kids_netflix", "Films pour enfants sur Netflix"),
            cat("movie", "kids_prime", "Films pour enfants sur Prime Video"),
            cat("series", "kids_tv", "Dessins animés"),
            cat("series", "kids", "Toutes les séries pour enfants"),
            cat("series", "kids_tiny", "Pour les tout-petits"),
        ),
    ))

    /** Date imposée par les tests (vérifier Halloween en décembre). Nulle par défaut : les catalogues sont construits avant la fin de l'initialisation de cet objet. */
    internal var fixedDate: java.time.LocalDate? = null
    /** Fête en cours (« christmas », « halloween »…), ou nul. */
    fun currentEvent(): String? = event()?.first
    private fun event(): Pair<String, String>? {
        val d = fixedDate ?: java.time.LocalDate.now(); val m = d.monthValue; val day = d.dayOfMonth
        return when {
            (m == 12 && day <= 25) || (m == 11 && day >= 15) -> "christmas" to "Noël"
            m == 10 || (m == 11 && day <= 2) -> "halloween" to "Halloween"
            else -> null
        }
    }
    /** Catalogues d'événements selon la date : Noël (jusqu'au 25 décembre) et Halloween seulement. */
    private fun seasonCats(): List<CatalogDef> {
        val ev = event() ?: return emptyList()
        val base = listOf(cat("movie", "ev_${ev.first}_new", "Films de ${ev.second} récents"), cat("series", "ev_${ev.first}_tv", "Séries de ${ev.second}"), cat("movie", "ev_${ev.first}_old", "Classiques de ${ev.second}"))
        // Noël : catalogues plus complets (tous les films, en famille, téléfilms)
        // Noël : 3 rangées seulement (tous les films, en famille, séries), sans doublons ni rangées inutiles
        return if (ev.first == "christmas") listOf(cat("movie", "ev_christmas_all", "Films de Noël"),
            cat("movie", "ev_christmas_fam", "Noël en famille"), cat("series", "ev_christmas_tv", "Séries de Noël"))
        else base
    }
    /** Mots-clés TMDB d'un événement (plusieurs pour Noël : bien plus de films trouvés), réunis par « ou ». */
    private val EVENT_KW = mapOf("christmas" to listOf("christmas", "santa claus", "christmas eve", "christmas party", "christmas tree", "holiday season", "christmas spirit", "christmas present"))
    private suspend fun eventKeywords(ev: String): String? =
        (EVENT_KW[ev] ?: listOf(ev)).mapNotNull { keywordId(it) }.distinct().joinToString("|").ifEmpty { null }
    private val kw = ConcurrentHashMap<String, String>()
    private suspend fun keywordId(q: String): String? = kw[q] ?: runCatching {
        val r = get("/search/keyword", mapOf("query" to q)).arr("results")?.mapNotNull { it as? JsonObject } ?: emptyList()
        (r.firstOrNull { it.s("name")?.lowercase() == q } ?: r.firstOrNull())?.i("id")?.toString()
    }.getOrNull()?.also { kw[q] = it }

    private val key: String? get() = Tvo.store.tmdbKey.value?.takeIf { it.isNotBlank() }
    /** Relais TVO : la clé TMDB reste sur le serveur (jamais dans l'appli). */
    private const val PROXY = "https://vfxblubjsxwseacmslnu.supabase.co/functions/v1/tvo-tmdb"
    @Volatile var proxyOk: Boolean = false
    val enabled: Boolean get() = key != null || proxyOk

    suspend fun checkProxy(): Boolean {
        proxyOk = runCatching { Tvo.client.getJson("$PROXY?path=/configuration"); true }.getOrDefault(false)
        return proxyOk
    }
    private val cache = BoundedCache<String, JsonObject>(150) // réponses complètes, lourdes : nombre limité
    fun clearCache() { cache.clear(); kidsLists.clear(); kidsSagasReady.clear() }
    private fun today() = java.time.LocalDate.now().toString()
    private fun monthsAgo(n: Long) = java.time.LocalDate.now().minusMonths(n).toString()

    // ---- Catalogues à jour sans réinstaller : liste publiée sur GitHub (docs/catalogs.json), lue en arrière-plan ----
    private const val REMOTE_URL = "https://raw.githubusercontent.com/mansstyle59/VOoTV/main/docs/catalogs.json"
    /** Humeur (« mood ») : catalogue montré en tuile colorée, pas en rangée. */
    class MoodCat(val id: String, val label: String, val emoji: String, val color: Long)
    private class RC(val cat: CatalogDef, val path: String, val params: Map<String, String>, val mood: MoodCat?)
    fun moods(type: String): List<MoodCat> = remote.values.filter { it.cat.type == type && it.cat.id !in hidden }.mapNotNull { it.mood }
    /** Nom d'un catalogue publié en ligne (page complète ouverte depuis une tuile). */
    fun remoteName(id: String): String? = remote[id]?.cat?.name
    @Volatile private var remote: Map<String, RC> = emptyMap()
    @Volatile private var hidden: Set<String> = emptySet()
    // Ordre logique des catalogues (nouveautés, tendances, plateformes, genres, classiques) ; surchargeable par catalogs.json
    private val DEFAULT_ORDER: List<String> = listOf("ev:new", "ev:tv", "recent_pop", "latest_tv", "c_m_french", "c_s_crime", "c_m_top", "c_s_top", "c_m_psy", "c_s_french", "c_m_gems", "c_s_scifi", "c_m_true", "f_s_mini", "c_m_8090", "c_s_gems", "c_s_doc", "ev:old", "kids_new", "kids_tv", "kids_anim", "kids_tiny", "kids_disney", "kids_fun", "kids_adv", "kids_r_toprated", "c_m_box", "kids_netflix", "kids_prime", "kids")
    @Volatile private var order: List<String> = DEFAULT_ORDER
    /** Catalogues ouverts par une tuile, sans rangée à eux (ils font double emploi) ; surchargeable par catalogs.json (« norow »). */
    private val DEFAULT_NOROW = setOf("c_m_box", "kids_netflix", "kids_prime", "kids")
    @Volatile var noRow: Set<String> = DEFAULT_NOROW
        private set
    /** Rang d'un catalogue : « type:id » puis « id » ; saison : nouveautés en tête, classiques en fin ; genres en dernier. */
    fun rank(type: String, id: String, genre: Boolean): Int {
        if (genre) return 800
        var i = order.indexOf("$type:$id"); if (i < 0) i = order.indexOf(id)
        if (i < 0 && id.startsWith("ev_")) i = order.indexOf(if (id.endsWith("_old")) "ev:old" else if (id.endsWith("_tv")) "ev:tv" else "ev:new")
        return if (i < 0) 500 else i
    }
    private fun applyRemote(o: JsonObject) {
        order = o.arr("order")?.mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.content }?.takeIf { it.isNotEmpty() } ?: DEFAULT_ORDER
        hidden = o.arr("hide")?.mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.content }?.toSet() ?: emptySet()
        noRow = o.arr("norow")?.mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.content }?.toSet() ?: DEFAULT_NOROW
        fun list(k: String) = o.arr(k)?.mapNotNull { it as? JsonObject }?.mapNotNull { c ->
            val id = c.s("id") ?: return@mapNotNull null; val type = c.s("type") ?: return@mapNotNull null
            val name = c.s("name") ?: return@mapNotNull null; val path = c.s("path") ?: return@mapNotNull null
            val params = (c["params"] as? JsonObject)?.mapValues { (_, v) -> (v as? kotlinx.serialization.json.JsonPrimitive)?.content ?: "" } ?: emptyMap()
            val mood = if (k != "moods") null else MoodCat(id, name, c.s("emoji").orEmpty(), c.s("color")?.removePrefix("#")?.toLongOrNull(16)?.or(0xFF000000L) ?: 0xFF334155L)
            id to RC(cat(type, id, name), path, params, mood)
        } ?: emptyList()
        // « moods » est une liste à part : les anciennes versions de l'appli l'ignorent au lieu d'en faire des rangées
        remote = (list("catalogs") + list("moods")).toMap()
    }
    private fun expand(v: String): String = when {
        v == "{today}" -> today()
        v.startsWith("{m:") -> monthsAgo(v.substring(3, v.length - 1).toLongOrNull() ?: 12)
        else -> v
    }
    /** Dernière liste connue (au démarrage), puis mise à jour en arrière-plan pour le prochain affichage. */
    fun loadRemoteCached() { Tvo.store.remoteCats()?.let { s -> runCatching { applyRemote(kotlinx.serialization.json.Json.parseToJsonElement(s) as JsonObject) } } }
    /** Change seulement quand la liste en ligne a vraiment changé : les pages ouvertes se mettent alors à jour. */
    val remoteRev = androidx.compose.runtime.mutableIntStateOf(0)
    suspend fun refreshRemote() {
        runCatching {
            val o = Tvo.client.getJson(REMOTE_URL)
            if (o.arr("catalogs") != null) { val s = o.toString(); if (s != Tvo.store.remoteCats()) { applyRemote(o); Tvo.store.setRemoteCats(s); remoteRev.intValue++ } }
        }
    }
    internal fun live(): Addon {
        val base = addon.manifest.catalogs.filter { it.id !in hidden && it.id !in remote }
        return addon.copy(manifest = addon.manifest.copy(catalogs = base + remote.values.filter { it.mood == null }.map { it.cat }.filter { it.id !in hidden }))
    }

    /** Add-ons as seen by catalogs: TMDB first, Cinemeta catalogs hidden (Cinemeta still provides episodes). */
    fun withTmdb(addons: List<Addon>, tmdbKey: String?, kids: Boolean = false): List<Addon> {
        if (kids) return listOf(live().let { l -> l.copy(manifest = l.manifest.copy(catalogs = l.manifest.catalogs.filter { it.id.startsWith("kids") })) })
        if (tmdbKey.isNullOrBlank() && !proxyOk) return addons
        return listOf(live()) + addons.map {
            if (it.manifest.id == "com.linvo.cinemeta") it.copy(manifest = it.manifest.copy(catalogs = emptyList())) else it
        }
    }

    private suspend fun get(path: String, params: Map<String, String> = emptyMap(), k: String? = key, keep: Boolean = true): JsonObject {
        if (k == null) {
            val q = (mapOf("path" to path, "language" to "fr-FR") + params).entries.joinToString("&") { "${it.key}=${enc(it.value)}" }
            val url = "$PROXY?$q"
            cache[url]?.let { return it }
            return Tvo.client.getJson(url).also { if (keep) cache[url] = it }
        }
        val kk = k
        val bearer = kk.startsWith("eyJ")
        val q = (params + ("language" to (params["language"] ?: "fr-FR")) + (if (bearer) emptyMap() else mapOf("api_key" to kk)))
            .entries.joinToString("&") { "${it.key}=${enc(it.value)}" }
        val url = "$API$path?$q"
        cache[url]?.let { return it }
        val o = if (bearer) Tvo.client.getJson(url, mapOf("Authorization" to "Bearer $kk")) else Tvo.client.getJson(url)
        if (keep) cache[url] = o
        return o
    }

    /** Checks a key; returns null if valid, or an error message. */
    suspend fun test(k: String): String? = runCatching { get("/configuration", k = k.trim()); null }
        .getOrElse { "Clé refusée par TMDB (${it.message})." }

    private fun kind(type: String) = if (type == "series") "tv" else "movie"

    private val findCache = java.util.concurrent.ConcurrentHashMap<String, String>()
    /** Titre d'un add-on (ex. French Stream) retrouvé sur TMDB par son nom et son année (voir [TitleMatch]).
     *  Renvoie l'identifiant TMDB, ou nul si aucun titre ne correspond sûrement. */
    suspend fun findId(type: String, name: String, year: String?, recent: Boolean = false, hasPoster: Boolean = false): String? {
        if (!enabled || name.isBlank()) return null
        val (title, y) = TitleMatch.clean(name, year)
        val key = "$type|$title|$y|$recent|$hasPoster"
        findCache[key]?.let { return it.ifEmpty { null } }
        val k = kind(type)
        val now = java.time.LocalDate.now().year
        var failed = false
        suspend fun search(params: Map<String, String>) = runCatching {
            get("/search/$k", mapOf("query" to title) + params).arr("results")?.mapNotNull { it as? JsonObject }.orEmpty()
        }.getOrElse { failed = true; emptyList() }
        val yearParam = y?.let { mapOf((if (k == "tv") "first_air_date_year" else "year") to "$it") }
        // Année d'abord, puis sans l'année, puis en anglais (titre international d'un film étranger)
        var id: String? = null
        for (params in listOfNotNull(yearParam, emptyMap(), mapOf("language" to "en-US"))) {
            id = TitleMatch.pick(search(params), title, y, k == "tv", recent, hasPoster, now)
            if (id != null) break
        }
        // Une panne réseau n'est pas un « introuvable » : on réessaiera
        if (id != null || !failed) findCache[key] = id ?: ""
        return id
    }
    private val posterCache = java.util.concurrent.ConcurrentHashMap<String, String>()
    private suspend fun posterOf(type: String, tid: String): String? {
        posterCache["$type/$tid"]?.let { return it.ifEmpty { null } }
        val d = runCatching { get("/${kind(type)}/$tid") }.getOrNull() ?: return null
        val p = img(d.s("poster_path"), "w342")
        posterCache["$type/$tid"] = p ?: ""
        return p
    }
    /** Affiche TMDB d'un titre retrouvé par son nom (affiche manquante ou cassée dans l'add-on). */
    suspend fun posterFor(type: String, name: String, year: String?): String? =
        findId(type, name, year)?.let { posterOf(type, it) }

    /** Cartes d'un catalogue d'add-on. Titre retrouvé sûrement sur TMDB : l'affiche ET le nom français viennent de la même fiche,
     *  jamais l'une sans l'autre. Sinon, l'affiche et le nom de l'add-on. Contenus adultes, Noël hors saison et doublons retirés
     *  (sauf dans une recherche, [all]). Même règle sur mobile (matchCards dans app.js). */
    suspend fun matchCards(list: List<MetaPreview>, recent: Boolean, all: Boolean): List<MetaPreview> {
        val found = java.util.concurrent.ConcurrentHashMap<String, JsonObject>()
        val gate = kotlinx.coroutines.sync.Semaphore(8)
        // Au plus 8 secondes : ce qui n'est pas prêt garde le nom et l'affiche de l'add-on
        if (enabled) kotlinx.coroutines.withTimeoutOrNull(8_000) {
            coroutineScope {
                list.filter { it.type == "movie" || it.type == "series" }.forEach { m -> launch {
                    gate.acquire()
                    try {
                        val k = kind(m.type)
                        suspend fun details(id: String) = try { get("/$k/$id", keep = false) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { null }
                        val hit = when {
                            m.id.startsWith("tmdb:") -> m.id.substringAfterLast(":").takeIf { it.toIntOrNull() != null }?.let { details(it) }
                            m.id.startsWith("tt") -> runCatching { get("/find/${m.id.substringBefore(":")}", mapOf("external_source" to "imdb_id"))
                                .arr(if (k == "tv") "tv_results" else "movie_results")?.firstOrNull() as? JsonObject }.getOrNull()
                            else -> null
                        } ?: findId(m.type, m.name, m.releaseInfo, recent, m.poster != null)?.let { details(it) }
                        if (hit != null) found["${m.type}/${m.id}"] = hit
                    } finally { gate.release() }
                } }
            }
        }
        val seen = Featured.Titles()
        return list.mapNotNull { m ->
            val o = found["${m.type}/${m.id}"] ?: return@mapNotNull m.takeIf { all || Featured.ok(it) }
            if (!all && Featured.banned(o)) return@mapNotNull null
            val name = o.s("title") ?: o.s("name") ?: ""; val foreign = Featured.untranslated(o)
            val own = Featured.plain(m.name).let { it != Featured.plain(name) && it != Featured.plain(o.s("original_title") ?: o.s("original_name")) }
            // Pas de titre français sur TMDB : on garde celui de l'add-on s'il en a un à lui, sinon la carte n'est pas mise en avant
            if (foreign && !own) return@mapNotNull m.takeIf { all }
            m.copy(name = if (foreign || name.isBlank()) m.name else name, poster = img(o.s("poster_path"), "w342") ?: m.poster,
                background = m.background ?: img(o.s("backdrop_path"), "w780"), releaseInfo = m.releaseInfo ?: (o.s("release_date") ?: o.s("first_air_date"))?.take(4)?.takeIf { it.isNotBlank() })
        }.filter { m -> all || (m !in seen).also { if (it) seen.add(m) } }
    }
    private fun img(path: String?, size: String) = path?.takeIf { it.isNotBlank() }?.let { IMG + size + it }

    private fun preview(o: JsonObject, type: String): MetaPreview? {
        val id = o.i("id") ?: return null
        val genresMap = (if (type == "series") TV_GENRES else MOVIE_GENRES).entries.associate { (k, v) -> v to k }
        val ids = (o.arr("genre_ids") ?: emptyList()).mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.content?.toIntOrNull() }
        val date = o.s("release_date") ?: o.s("first_air_date")
        return MetaPreview(
            id = "tmdb:$type:$id", type = type,
            name = o.s("title") ?: o.s("name") ?: "",
            poster = img(o.s("poster_path"), "w780"),
            background = img(o.s("backdrop_path"), "w780"),
            description = o.s("overview"),
            releaseInfo = date?.take(4),
            imdbRating = o.s("vote_average")?.toDoubleOrNull()?.takeIf { it > 0 }?.let { "%.1f".format(java.util.Locale.US, it) },
            genres = ids.mapNotNull { genresMap[it] },
        )
    }

    /**
     * « Quoi regarder ? » : des films tirés au hasard qui correspondent strictement à l'envie ([Moods]),
     * sous une durée maximale (minutes, null = peu importe), avec affiche obligatoire.
     * Données TMDB en français, comme partout dans TVO. La durée n'existe pas dans les résultats « discover » :
     * elle est lue sur la fiche de chaque candidat, en parallèle (requêtes mises en cache par [get]).
     */
    suspend fun soiree(rule: Moods.Rule, maxMinutes: Int?, kids: Boolean = false): List<Pair<MetaPreview, Int?>> {
        // Kids : toujours croisé avec « Famille » (10751), sinon « Rire » propose des comédies pour adultes. Même règle dans app.js.
        val r = if (kids && 10751 !in rule.genres) Moods.Rule(rule.genres + 10751, rule.no, rule.min) else rule
        val params = buildMap {
            put("with_genres", r.genres.joinToString(","))
            if (r.no.isNotEmpty()) put("without_genres", r.no.joinToString(","))
            put("sort_by", "popularity.desc")
            put("vote_count.gte", if (kids) "50" else "300")
            if (r.min > 0) put("vote_average.gte", r.min.toString())
            put("with_runtime.gte", "40")
            if (maxMinutes != null) put("with_runtime.lte", maxMinutes.toString())
            if (!Featured.xmasTime) put("without_keywords", "207317") // pas de Noël hors saison
            if (kids) putAll(KIDS_G)
        }
<<<<<<< HEAD
        suspend fun page(p: Map<String, String>) = runCatching { get("/discover/movie", p).arr("results")?.mapNotNull { it as? JsonObject } }.getOrNull().orEmpty()
        // Kids : moins de films, la page tirée au hasard peut être vide
        val results = page(params).ifEmpty { if (kids) page(params + ("page" to "1")) else emptyList() }
        val found = results.filter { Featured.ok(it) }.mapNotNull { o -> preview(o, "movie")?.let { p -> p to (o.i("id") ?: -1) } }.filter { (p, _) -> p.poster != null }.take(20)
=======
        suspend fun page(n: Int) = runCatching { get("/discover/movie", params + ("page" to "$n")).arr("results")?.mapNotNull { it as? JsonObject } }.getOrNull().orEmpty()
        // Deux pages au hasard ; pour un choix rare, elles peuvent être vides : on reprend alors les premières
        val n = (1..(if (kids) 3 else 6)).random()
        val results = coroutineScope { listOf(n, n + 1).map { async { page(it) } }.awaitAll().flatten() }.ifEmpty { page(1) }
        val found = results.shuffled().filter { r.ok(it) && Featured.ok(it) }.mapNotNull { o -> preview(o, "movie")?.let { p -> p to (o.i("id") ?: -1) } }.filter { (p, _) -> p.poster != null }.distinctBy { it.first.id }.take(20)
>>>>>>> claude/tvo-retours
        val candidates = if (kids) filterKids(found.map { it.first }).map { it.id }.toSet().let { ok -> found.filter { it.first.id in ok } } else found
        if (candidates.isEmpty()) return emptyList()
        val withRuntime = coroutineScope {
            candidates.map { (p, tid) -> async { p to if (tid > 0) runCatching { get("/movie/$tid").i("runtime") }.getOrNull() else null } }.awaitAll()
        }
        return withRuntime.filter { (_, rt) -> maxMinutes == null || (rt != null && rt <= maxMinutes) }.take(10)
    }

    // ---- Profil Kids : 0 à 8 ans seulement (règle dans [KidsRating]) ----
    /** Films classés « G » aux États-Unis, demandés directement à TMDB ; chaque titre est quand même vérifié ensuite. */
    private val KIDS_G = mapOf("certification_country" to "US", "certification" to "G")
    val kidsNow: Boolean get() = Tvo.store.currentProfile.value?.kids == true
    private val kidsGate = kotlinx.coroutines.sync.Semaphore(10)
    private const val DAY = 86_400_000L

    /** Verdict déjà connu, sans réseau ; nul si le titre n'a jamais été vérifié. */
    fun kidsKnown(m: MetaPreview): Boolean? = Tvo.store.kidsVerdict("${m.type}/${m.id}")?.first

    /** Vrai : titre pour les 0-8 ans. Faux : refusé ou classification inconnue. Nul : pas de réponse (réseau), donc à cacher et à revérifier. */
    private suspend fun kidsCheck(m: MetaPreview): Boolean? {
        if (m.type != "movie" && m.type != "series") return false
        val key = "${m.type}/${m.id}"
        val known = Tvo.store.kidsVerdict(key)
        // Un refus est revérifié plus tôt : la classification a pu être ajoutée depuis
        if (known != null && System.currentTimeMillis() - known.second < (if (known.first) 60 else 14) * DAY) return known.first
        if (!enabled) return known?.first
        val k = kind(m.type); val tv = k == "tv"
        kidsGate.acquire()
        try {
            repeat(2) { n ->
                try {
                    val tid = when {
                        m.id.startsWith("tmdb:") -> m.id.split(":").getOrNull(2)
                        m.id.startsWith("tt") -> (get("/find/${m.id.substringBefore(":")}", mapOf("external_source" to "imdb_id"), keep = false)
                            .arr(if (tv) "tv_results" else "movie_results")?.firstOrNull() as? JsonObject)?.i("id")?.toString()
                        // Titre d'un add-on : retrouvé par son nom, sinon refusé (sans l'enregistrer, une panne donne la même réponse)
                        else -> findId(m.type, m.name, m.releaseInfo, hasPoster = true) ?: return false
                    }
                    val ok = tid != null && KidsRating.ok(get("/$k/$tid", mapOf("append_to_response" to if (tv) "content_ratings" else "release_dates"), keep = false), tv)
                    Tvo.store.setKidsVerdict(key, ok)
                    return ok
                } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { if (n == 0) kotlinx.coroutines.delay(900) }
            }
        } finally { kidsGate.release() }
        return known?.first
    }
    suspend fun kidsOk(m: MetaPreview): Boolean = kidsCheck(m) == true

    /** Les titres autorisés, dans le même ordre ; et vrai si au moins un titre n'a pas pu être vérifié. */
    private suspend fun kidsSort(list: List<MetaPreview>): Pair<List<MetaPreview>, Boolean> = coroutineScope {
        val v = list.map { m -> async { kidsCheck(m) } }.awaitAll()
        list.filterIndexed { i, _ -> v[i] == true } to v.any { it == null }
    }
    suspend fun filterKids(list: List<MetaPreview>): List<MetaPreview> = kidsSort(list).first

    private class KidsList { val lock = kotlinx.coroutines.sync.Mutex(); val items = ArrayList<MetaPreview>(); var page = 0; var done = false; val at = System.currentTimeMillis() }
    private val kidsLists = ConcurrentHashMap<String, KidsList>()

    /** Un catalogue TMDB. En Kids (profil ou page Kids), il est filtré et complété avec les pages suivantes pour rester rempli. */
    suspend fun catalog(cat: CatalogDef, extra: Map<String, String>): List<MetaPreview> {
        if (!kidsNow && !cat.id.startsWith("kids") && extra["kids"] != "1") return rawCatalog(cat, extra)
        val base = extra - "skip"; val skip = extra["skip"]?.toIntOrNull() ?: 0
        val key = "${cat.type}|${cat.id}|$base"
        val l = kidsLists[key]?.takeIf { System.currentTimeMillis() - it.at < 30 * 60_000L } ?: KidsList().also { kidsLists[key] = it }
        l.lock.lock()
        try {
            var pages = 0; var missed = false
            while (l.items.size < skip + 20 && !l.done) {
                // Six pages sans remplir la rangée : la suite n'apporterait presque rien
                if (pages++ == 6) { l.done = true; break }
                val raw = rawCatalog(cat, base + ("skip" to "${l.page * 20}"))
                if (raw.isEmpty()) { l.done = true; break }
                val (ok, miss) = kidsSort(raw)
                if (miss) missed = true
                l.items += ok.filter { n -> l.items.none { it.id == n.id } }; l.page++
            }
            if (missed) kidsLists.remove(key) // connexion hésitante : la liste sera refaite à la prochaine ouverture
            // Rien à montrer parce que les classifications n'ont pas pu être lues : c'est une panne, pas un catalogue vide
            if (missed && l.items.size <= skip) throw java.io.IOException("classifications indisponibles")
            return l.items.drop(skip).take(20)
        } finally { l.lock.unlock() }
    }

    private suspend fun rawCatalog(cat: CatalogDef, extra: Map<String, String>): List<MetaPreview> {
        val k = kind(cat.type)
        val page = ((extra["skip"]?.toIntOrNull() ?: 0) / 20 + 1).toString()
        val search = extra["search"]
        val genre = extra["genre"]?.let { (if (cat.type == "series") TV_GENRES else MOVIE_GENRES)[it] }
        val o = when {
            remote[cat.id] != null -> remote.getValue(cat.id).let { rc -> get("/${rc.path}", rc.params.mapValues { expand(it.value) } + ("page" to page)) }
            search != null -> get("/search/$k", mapOf("query" to search, "page" to page))
            // Profil enfant : le genre est croisé avec « Famille » (films) ou « Enfants » (séries), et les genres adultes sont exclus
            genre != null && extra["kids"] == "1" -> get("/discover/$k", mapOf("with_genres" to (if (genre == 10751 || genre == 10762) "$genre" else if (k == "tv") "$genre,10762" else "$genre,10751"),
                "without_genres" to "27,53,80,10749,10752", "sort_by" to "popularity.desc", "page" to page, "vote_count.gte" to "10") + (if (k == "movie") KIDS_G else emptyMap()))
            genre != null -> get("/discover/$k", mapOf("with_genres" to genre.toString(), "sort_by" to "popularity.desc", "page" to page, "vote_count.gte" to "50"))
            cat.id == "trending" -> get("/trending/$k/week", mapOf("page" to page))
            cat.id == "now_playing" -> get("/movie/now_playing", mapOf("page" to page, "region" to "FR"))
            cat.id == "upcoming" -> get("/movie/upcoming", mapOf("page" to page, "region" to "FR"))
            cat.id == "kids" -> get("/discover/$k", if (k == "tv") mapOf("page" to page, "with_genres" to "10762", "sort_by" to "popularity.desc", "vote_count.gte" to "5")
                else mapOf("page" to page, "with_genres" to "10751", "without_genres" to "27,53,80", "sort_by" to "popularity.desc", "primary_release_date.lte" to today(), "vote_count.gte" to "30") + KIDS_G)
            cat.id == "kids_new" -> get("/discover/movie", mapOf("page" to page, "with_genres" to "10751|16", "without_genres" to "27,53,80,10749", "sort_by" to "popularity.desc", "primary_release_date.gte" to monthsAgo(36), "primary_release_date.lte" to today(), "vote_count.gte" to "15") + KIDS_G)
            cat.id == "kids_anim" -> get("/discover/movie", mapOf("page" to page, "with_genres" to "16", "without_genres" to "27,53,80,10749", "sort_by" to "popularity.desc", "primary_release_date.lte" to today(), "vote_count.gte" to "30") + KIDS_G)
            cat.id == "kids_fun" -> get("/discover/movie", mapOf("page" to page, "with_genres" to "35,10751", "without_genres" to "27,53,80", "sort_by" to "popularity.desc", "primary_release_date.lte" to today(), "vote_count.gte" to "20") + KIDS_G)
            cat.id == "kids_adv" -> get("/discover/movie", mapOf("page" to page, "with_genres" to "12,10751", "without_genres" to "27,53,80,10749", "sort_by" to "popularity.desc", "primary_release_date.lte" to today(), "vote_count.gte" to "20") + KIDS_G)
            cat.id == "kids_tiny" -> get("/discover/tv", mapOf("page" to page, "with_networks" to "281|35", "without_genres" to "18,10768", "sort_by" to "popularity.desc", "first_air_date.lte" to today(), "vote_count.gte" to "3"))
            cat.id == "kids_tv" -> get("/discover/tv", mapOf("page" to page, "with_genres" to "16,10762", "without_genres" to "18,10768", "sort_by" to "popularity.desc", "first_air_date.lte" to today(), "vote_count.gte" to "10"))
            cat.id in listOf("kids_disney", "kids_netflix", "kids_prime") -> get("/discover/movie", mapOf("page" to page, "watch_region" to "FR",
                "with_watch_providers" to mapOf("kids_disney" to "337", "kids_netflix" to "8", "kids_prime" to "119").getValue(cat.id), "with_watch_monetization_types" to "flatrate",
                "with_genres" to "10751|16", "without_genres" to "27,53,80,10749", "sort_by" to "popularity.desc", "primary_release_date.lte" to today(), "vote_count.gte" to "20") + KIDS_G)
            cat.id == "recent_pop" -> get("/discover/movie", mapOf("page" to page, "region" to "FR", "sort_by" to "popularity.desc", "primary_release_date.gte" to monthsAgo(8), "primary_release_date.lte" to today(), "vote_count.gte" to "40"))
            cat.id.startsWith("tvtype_") -> get("/discover/tv", mapOf("page" to page, "with_type" to cat.id.removePrefix("tvtype_"), "sort_by" to "popularity.desc", "vote_count.gte" to "20"))
            cat.id == "anime" -> get("/discover/tv", mapOf("page" to page, "with_genres" to "16", "with_original_language" to "ja", "sort_by" to "popularity.desc", "vote_count.gte" to "50"))
            cat.id.startsWith("ev_") -> {
                val parts = cat.id.split("_"); val id = eventKeywords(parts[1]); val now = java.time.LocalDate.now().toString()
                // Rangées d'événement : 3 pages TMDB par chargement (~60 titres au lieu de 20)
                val p0 = (extra["skip"]?.toIntOrNull() ?: 0) / 60 * 3 + 1
                suspend fun get(path: String, q: Map<String, String>): JsonObject {
                    val all = (0 until 3).flatMap { i -> runCatching { this@Tmdb.get(path, q + ("page" to (p0 + i).toString())).arr("results").orEmpty() }.getOrDefault(emptyList()) }
                    return JsonObject(mapOf("results" to kotlinx.serialization.json.JsonArray(all.distinctBy { (it as? JsonObject)?.get("id")?.toString() ?: it.hashCode().toString() })))
                }
                if (id == null) JsonObject(emptyMap()) else when (parts[2]) {
                    "tv" -> get("/discover/tv", mapOf("page" to page, "with_keywords" to id, "sort_by" to "popularity.desc", "first_air_date.lte" to now, "vote_count.gte" to "3"))
                    "all" -> get("/discover/movie", mapOf("page" to page, "with_keywords" to id, "sort_by" to "popularity.desc", "primary_release_date.lte" to now, "vote_count.gte" to "5"))
                    "fam" -> get("/discover/movie", mapOf("page" to page, "with_keywords" to id, "with_genres" to "10751|16", "without_genres" to "27,53", "sort_by" to "popularity.desc", "primary_release_date.lte" to now, "vote_count.gte" to "3"))
                    "tvm" -> get("/discover/movie", mapOf("page" to page, "with_keywords" to id, "with_genres" to "10770", "sort_by" to "popularity.desc", "primary_release_date.lte" to now, "vote_count.gte" to "1"))
                    "new" -> get("/discover/movie", mapOf("page" to page, "with_keywords" to id, "sort_by" to "primary_release_date.desc", "primary_release_date.lte" to now,
                        "primary_release_date.gte" to monthsAgo(60), "vote_count.gte" to "2"))
                    else -> get("/discover/movie", mapOf("page" to page, "with_keywords" to id, "sort_by" to "vote_average.desc", "primary_release_date.lte" to now, "vote_count.gte" to "80"))
                }
            }
            cat.id == "latest" -> get("/discover/movie", mapOf("page" to page, "region" to "FR", "sort_by" to "primary_release_date.desc",
                "primary_release_date.lte" to java.time.LocalDate.now().toString(), "vote_count.gte" to "100", "with_release_type" to "3|4|6"))
            // /tv/popular est envahi de plateaux et de feuilletons quotidiens
            cat.id == "popular" && k == "tv" -> get("/discover/tv", mapOf("page" to page, "sort_by" to "popularity.desc", "without_genres" to "10763,10764,10766,10767", "vote_count.gte" to "100"))
            cat.id == "latest_tv" -> get("/discover/tv", mapOf("page" to page, "sort_by" to "popularity.desc", "without_genres" to "10763,10764,10766,10767",
                "first_air_date.gte" to monthsAgo(8), "first_air_date.lte" to today(), "vote_count.gte" to "15"))
            PAGE_ID.matches(cat.id) -> get("/discover/$k", (pageParams(cat.id, k) ?: return emptyList()) + ("page" to page))
            else -> get("/$k/${cat.id}", mapOf("page" to page))
        }
        // Une recherche ou une rangée de fête montre tout ; ailleurs, seulement les titres qui peuvent être mis en avant
        val free = search != null || cat.id.startsWith("ev_")
        return o.arr("results")?.mapNotNull { it as? JsonObject }?.filter { free || Featured.ok(it) }?.mapNotNull { r -> preview(r, cat.type) } ?: emptyList()
    }

    private val PAGE_ID = Regex("^(comp|net|prov|gen)_[^_]+(_(pop|new|top))?$")
    /** Pages Studio (comp_12), Chaîne (net_213), Plateforme (prov_8) et Catégorie (gen_Action) : même logique, mêmes tris
     *  (_pop populaires, _new récents, _top mieux notés). Null si la catégorie n'existe pas pour ce type. */
    private fun pageParams(id: String, k: String): Map<String, String>? {
        val (kind, v) = id.split("_"); val sort = id.split("_").getOrNull(2) ?: if (kind == "prov") "new" else "pop"
        val date = if (k == "tv") "first_air_date" else "primary_release_date"
        val base = mapOf("sort_by" to when (sort) { "new" -> "$date.desc"; "top" -> "vote_average.desc"; else -> "popularity.desc" }, "$date.lte" to today(),
            "vote_count.gte" to if (sort == "top") (if (kind == "gen") "500" else "150") else if (kind == "gen") "20" else if (kind == "prov") "5" else "3")
        return base + when (kind) {
            "net" -> mapOf("with_networks" to v)
            "prov" -> mapOf("watch_region" to "FR", "with_watch_providers" to v, "with_watch_monetization_types" to "flatrate")
            "gen" -> mapOf("with_genres" to ((if (k == "tv") TV_GENRES else MOVIE_GENRES)[v] ?: return null).toString())
            else -> mapOf("with_companies" to v)
        }
    }

    /** Aperçu d'une page : une image d'ambiance (un de ses titres connus) et le nombre de titres. Même requête que la page : rien n'est chargé deux fois. */
    data class PageLook(val image: String?, val count: Int)
    suspend fun pageLook(id: String, type: String): PageLook? = runCatching {
        val k = kind(type)
        val o = get("/discover/$k", (pageParams(id + "_pop", k) ?: return PageLook(null, 0)) + ("page" to "1"))
        val pics = o.arr("results")?.mapNotNull { (it as? JsonObject)?.s("backdrop_path")?.takeIf { b -> b.isNotBlank() } }.orEmpty()
        // Deux studios du même film ne montrent pas la même image
        PageLook(img(pics.getOrNull((id.substringAfter("_").toIntOrNull() ?: 0) % pics.size.coerceIn(1, 6)), "w780"), o.i("total_results") ?: 0)
    }.getOrNull()

    /** Grands studios à parcourir : numéro TMDB, nom affiché, mot attendu dans le nom officiel. */
    private val STUDIOS = listOf(
        Triple("2", "Disney", "disney"),
        Triple("3", "Pixar", "pixar"),
        Triple("420", "Marvel Studios", "marvel"),
        Triple("1", "Lucasfilm", "lucasfilm"),
        Triple("174", "Warner Bros.", "warner"),
        Triple("33", "Universal", "universal"),
        Triple("4", "Paramount", "paramount"),
        Triple("5", "Columbia", "columbia"),
        Triple("25", "20th Century Fox", "20th century"),
        Triple("127928", "20th Century Studios", "20th century"),
        Triple("521", "DreamWorks Animation", "dreamworks"),
        Triple("6704", "Illumination", "illumination"),
        Triple("10342", "Studio Ghibli", "ghibli"),
        Triple("41077", "A24", "a24"),
        Triple("12", "New Line Cinema", "new line"),
        Triple("923", "Legendary", "legendary"),
        Triple("3172", "Blumhouse", "blumhouse"),
        Triple("1632", "Lionsgate", "lionsgate"),
        Triple("9", "Gaumont", "gaumont"),
        Triple("694", "StudioCanal", "studiocanal"),
        Triple("2251", "Sony Pictures Animation", "sony"),
        Triple("21", "Metro-Goldwyn-Mayer", "metro"))
    data class StudioRef(val key: String, val name: String, val logo: String)
    private val studiosReady = java.util.concurrent.atomic.AtomicReference<List<StudioRef>>(emptyList())
    /** Studios avec leur logo officiel. Un numéro qui ne correspond pas au nom attendu est écarté : jamais un mauvais studio sous un bon nom. */
    suspend fun studios(): List<StudioRef> {
        studiosReady.get().takeIf { it.isNotEmpty() }?.let { return it }
        if (!enabled) return emptyList()
        val sem = kotlinx.coroutines.sync.Semaphore(6)
        val l = kotlinx.coroutines.coroutineScope {
            STUDIOS.map { (id, name, word) -> async {
                sem.acquire()
                try { maker("comp_$id")?.takeIf { it.logo != null && it.name?.lowercase()?.contains(word) == true }?.let { StudioRef("comp:$id", name, it.logo!!) } } finally { sem.release() }
            } }.mapNotNull { it.await() }
        }
        if (l.isNotEmpty()) studiosReady.set(l)
        return l
    }

    data class Maker(val name: String?, val logo: String?, val country: String?)
    suspend fun maker(id: String): Maker? = runCatching {
        val o = get((if (id.startsWith("net_")) "/network/" else "/company/") + id.substringAfter("_").substringBefore("_"))
        Maker(o.s("name"), img(o.s("logo_path"), "w300"), o.s("origin_country")?.takeIf { it.isNotBlank() }?.let { java.util.Locale("", it).getDisplayCountry(java.util.Locale.FRENCH) }?.takeIf { it.isNotBlank() })
    }.getOrNull()

    /** "tmdb:movie:123" → "tt…" (or null if TMDB has no IMDb id). */
    suspend fun imdbId(id: String): String? {
        val (_, type, tid) = id.split(":").takeIf { it.size == 3 } ?: return null
        return runCatching { get("/${kind(type)}/$tid/external_ids").s("imdb_id") }.getOrNull()
    }

    private const val FANART = "https://vfxblubjsxwseacmslnu.supabase.co/functions/v1/tvo-fanart"
    /** Logo HD de Fanart.tv (via le relais Supabase, clé côté serveur). Null si absent ou indisponible. */
    private suspend fun fanartLogo(type: String, id: String): String? = runCatching {
        val rid = if (id.startsWith("tmdb:")) id.split(":").getOrNull(2) else id.substringBefore(":")
        if (rid.isNullOrBlank()) return@runCatching null
        // séries : Fanart.tv les range par identifiant TheTVDB, retrouvé avec la clé TMDB de l'appareil
        val tvdb = if (type == "series") {
            val tid = if (id.startsWith("tmdb:")) rid else (get("/find/$rid", mapOf("external_source" to "imdb_id")).arr("tv_results")?.firstOrNull() as? JsonObject)?.i("id")?.toString()
            tid?.let { get("/tv/$it/external_ids").i("tvdb_id")?.toString() }
        } else null
        Tvo.client.getJson("$FANART?type=$type&id=$rid" + (Tvo.store.fanartKey?.let { "&key=$it" } ?: "") + (tvdb?.let { "&tvdb=$it" } ?: "")).s("logo")?.takeIf { it.isNotBlank() }
    }.getOrNull()

    private val logos = ConcurrentHashMap<String, String>()
    /** Logo officiel du titre (français de préférence, sinon anglais), mis en cache. "" = aucun logo. */
    suspend fun logo(type: String, id: String): String? {
        logos[id]?.let { return it.ifEmpty { null } }
        fanartLogo(type, id)?.let { logos[id] = it; return it }
        val r = runCatching {
            val k = kind(type)
            val tid = when {
                id.startsWith("tmdb:") -> id.split(":").getOrNull(2)
                id.startsWith("tt") -> (get("/find/${id.substringBefore(":")}", mapOf("external_source" to "imdb_id"))
                    .arr(if (k == "tv") "tv_results" else "movie_results")?.firstOrNull() as? JsonObject)?.i("id")?.toString()
                else -> null
            } ?: return@runCatching ""
            val l = get("/$k/$tid/images", mapOf("include_image_language" to "fr,en,null")).arr("logos")?.mapNotNull { it as? JsonObject } ?: emptyList()
            ((l.firstOrNull { it.s("iso_639_1") == "fr" } ?: l.firstOrNull { it.s("iso_639_1") == "en" } ?: l.firstOrNull())?.s("file_path"))?.let { img(it, "w500") } ?: ""
        }.getOrDefault("")
        logos[id] = r
        return r.ifEmpty { null }
    }

    /** Recherche d'acteurs et d'actrices (avec photo). */
    suspend fun searchPeople(q: String): List<Person> = runCatching {
        get("/search/person", mapOf("query" to q)).arr("results")?.mapNotNull { it as? JsonObject }
            ?.filter { !it.s("profile_path").isNullOrBlank() }?.take(15)
            ?.mapNotNull { o -> o.i("id")?.let { id ->
                val kf = (o.arr("known_for")?.firstOrNull() as? JsonObject)?.let { it.s("title") ?: it.s("name") }
                Person(id.toString(), o.s("name") ?: "", img(o.s("profile_path"), "w185"), kf) } } ?: emptyList()
    }.getOrDefault(emptyList())

    /** Titres similaires : voir [Similar]. [kids] : profil enfant, titres pour enfants seulement. */
    suspend fun similar(type: String, id: String, kids: Boolean = false): List<MetaPreview> = runCatching {
        val k = kind(type)
        val tid = when {
            id.startsWith("tmdb:") -> id.split(":").getOrNull(2)
            id.startsWith("tt") -> (get("/find/${id.substringBefore(":")}", mapOf("external_source" to "imdb_id"))
                .arr(if (k == "tv") "tv_results" else "movie_results")?.firstOrNull() as? JsonObject)?.i("id")?.toString()
            else -> null
        } ?: return@runCatching emptyList()
        suspend fun list(path: String) = (1..2).flatMap { n -> runCatching { get("/$k/$tid/$path", mapOf("page" to "$n")).arr("results")?.mapNotNull { it as? JsonObject } }.getOrNull().orEmpty() }
        suspend fun themes(n: String) = runCatching { Similar.themes(get("/$k/$n/keywords")) }.getOrNull()
        val origin = get("/$k/$tid"); val own = themes(tid).orEmpty()
        val scored = Similar.rank(k, origin, list("recommendations"), list("similar"), kids)
        val all = if (own.size > 1) coroutineScope { scored.map { c -> async { c.o.i("id")?.let { themes("$it") } } }.awaitAll() } else emptyList()
        Similar.byThemes(k, origin, scored, own, all, kids).mapNotNull { preview(it, type) }.let { if (kids) filterKids(it).take(20) else it }
    }.getOrDefault(emptyList())

    data class Saga(val id: String, val name: String, val poster: String?, val backdrop: String?)
    private val SAGA_IDS = listOf(1241, 10, 86311, 645, 9485, 119, 328, 10194, 87359, 295, 2344, 131635, 2150, 404609, 8091, 748, 263, 87096, 86055)

    private fun saga(o: JsonObject, id: String) = Saga(id, o.s("name") ?: "", img(o.s("poster_path"), "w342"), img(o.s("backdrop_path"), "w1280"))

    /** Top 10 de la semaine : films, séries, ou les deux mélangés (accueil). */
    suspend fun top10(type: String?, limit: Int = 10): List<MetaPreview> = runCatching {
        // Vrai classement TMDB de la semaine ; accueil = films et séries mélangés selon leur popularité réelle
        val path = when (type) { "movie" -> "/trending/movie/week"; "series" -> "/trending/tv/week"; else -> "/trending/all/week" }
        val seen = Featured.Titles()
        get(path).arr("results").orEmpty().mapNotNull { it as? JsonObject }.filter { Featured.ok(it) }.mapNotNull { o ->
            val t = when { type != null -> type; o.s("media_type") == "tv" -> "series"; o.s("media_type") == "movie" -> "movie"; else -> null } ?: return@mapNotNull null
            preview(o, t)
        }.filter { it.poster != null }.filter { m -> (m !in seen).also { if (it) seen.add(m) } }.take(limit)
    }.getOrDefault(emptyList())

    /** Recherche pour profil enfant : films et séries pour les 0 à 8 ans seulement (voir [KidsRating]). */
    suspend fun searchKids(q: String): List<MetaPreview> = coroutineScope {
        val ok = setOf(16, 10751, 10762); val no = setOf(27, 53, 80, 10749, 10752, 10768)
        listOf("movie", "series").map { t -> async { runCatching {
            get("/search/${kind(t)}", mapOf("query" to q, "include_adult" to "false")).arr("results").orEmpty().mapNotNull { it as? JsonObject }
                .filter { o -> val g = o.arr("genre_ids").orEmpty().mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.content?.toIntOrNull() }
                    g.any { it in ok } && g.none { it in no } }
                .mapNotNull { preview(it, t) }.let { filterKids(it) }
        }.getOrDefault(emptyList()) } }.awaitAll().flatten()
    }

    /** Grandes sagas du cinéma (Harry Potter, Star Wars, James Bond…). */
    suspend fun sagas(): List<Saga> = coroutineScope {
        SAGA_IDS.take(14).map { cid -> async { runCatching {
            val o = get("/collection/$cid")
            // Image d'un film au hasard de la saga : elle change à chaque lancement
            val bd = o.arr("parts")?.mapNotNull { (it as? JsonObject)?.s("backdrop_path")?.takeIf { b -> b.isNotBlank() } }?.randomOrNull() ?: o.s("backdrop_path")
            saga(o, cid.toString()).copy(backdrop = img(bd, "w1280")).takeIf { it.name.isNotBlank() } }.getOrNull() } }
            .awaitAll().filterNotNull()
    }

    // Sagas où au moins un film est classé « G » ; les films au-dessus de 8 ans en sont retirés (même liste dans app.js)
    private val KIDS_SAGAS = listOf("Toy Story", "Cars", "Le Roi lion", "Le Monde de Nemo", "Monstres et Cie", "Le Livre de la jungle", "Aladdin", "La Petite Sirène", "La Belle et la Bête",
        "Les 101 Dalmatiens", "Winnie l'ourson", "La Fée Clochette", "Rio", "Mulan", "Bambi", "Cendrillon", "Peter Pan", "La Belle et le Clochard", "Rox et Rouky", "Les Aventures de Bernard et Bianca",
        "Pocahontas", "Tarzan", "Frère des ours", "Kuzco", "Dingo et Max", "Chicken Run", "Wallace et Gromit", "Pat' Patrouille", "Pokémon", "Astérix", "Babe", "Les Muppets", "Le Petit Dinosaure", "Belle et Sébastien")

    private val kidsSagasReady = ConcurrentHashMap<Int, List<Saga>>()
    /** Sagas du profil Kids : seulement celles qui gardent au moins un film pour les 0-8 ans. */
    suspend fun kidsSagas(max: Int = 16): List<Saga> = kidsSagasReady[max] ?: coroutineScope {
        KIDS_SAGAS.take(max).map { q -> async { runCatching {
            val o = get("/search/collection", mapOf("query" to q)).arr("results")?.mapNotNull { it as? JsonObject }
                ?.firstOrNull { !it.s("poster_path").isNullOrBlank() && !it.s("backdrop_path").isNullOrBlank() }
            val sg = o?.let { r -> r.i("id")?.let { saga(r, it.toString()) } } ?: return@runCatching null
            sg.takeIf { filterKids(films(get("/collection/${sg.id}"))).isNotEmpty() } }.getOrNull() } }
            .awaitAll().filterNotNull().distinctBy { it.id }.also { if (it.isNotEmpty()) kidsSagasReady[max] = it }
    }

    private val sagaCache = ConcurrentHashMap<String, List<Saga>>()
    private val SAGA_STOP = setOf("les", "le", "la", "de", "des", "du", "et", "the", "of", "un", "une", "en", "au", "aux", "pour", "chez", "qui", "est", "ce", "on")
    private fun normSaga(t: String) = java.text.Normalizer.normalize(t.lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

    /** Les sagas TMDB qui correspondent à un nom (avec image), gardées en mémoire pour la session. */
    suspend fun sagaByName(q: String): List<Saga> {
        sagaCache[q]?.let { return it }
        val key = normSaga(q).split(Regex("[^a-z0-9]+")).filter { it.length >= 2 && it !in SAGA_STOP }.maxByOrNull { it.length } ?: normSaga(q)
        val res = runCatching {
            get("/search/collection", mapOf("query" to q)).arr("results")?.mapNotNull { it as? JsonObject }
                ?.filter { !it.s("backdrop_path").isNullOrBlank() && normSaga(it.s("name") ?: "").contains(key) }?.take(3)
                ?.mapNotNull { o -> o.i("id")?.let { saga(o, it.toString()) } } ?: emptyList()
        }.getOrNull() ?: return emptyList() // échec réseau : on n'enregistre rien, on réessaiera
        sagaCache[q] = res
        return res
    }

    suspend fun searchSagas(q: String): List<Saga> = runCatching {
        get("/search/collection", mapOf("query" to q)).arr("results")?.mapNotNull { it as? JsonObject }
            ?.filter { !it.s("poster_path").isNullOrBlank() }?.take(10)
            ?.mapNotNull { o -> o.i("id")?.let { saga(o, it.toString()) } } ?: emptyList()
    }.getOrDefault(emptyList())

    private fun films(o: JsonObject): List<MetaPreview> = o.arr("parts")?.mapNotNull { it as? JsonObject }?.sortedBy { it.s("release_date") ?: "9999" }
        ?.mapNotNull { preview(it, "movie") }?.filter { it.poster != null } ?: emptyList()

    /** Une saga et ses films, dans l'ordre de sortie (profil Kids : seulement les films pour les 0-8 ans). */
    suspend fun collection(cid: String): Pair<Saga, List<MetaPreview>>? = runCatching {
        val o = get("/collection/$cid")
        saga(o, cid) to films(o).let { if (kidsNow) filterKids(it) else it }
    }.getOrNull()

    /** La saga à laquelle appartient un film (s'il y en a une avec au moins 2 films). */
    suspend fun sagaOf(type: String, id: String): Pair<Saga, List<MetaPreview>>? = runCatching {
        if (type != "movie") return@runCatching null
        val tid = when {
            id.startsWith("tmdb:") -> id.split(":").getOrNull(2)
            id.startsWith("tt") -> (get("/find/${id.substringBefore(":")}", mapOf("external_source" to "imdb_id"))
                .arr("movie_results")?.firstOrNull() as? JsonObject)?.i("id")?.toString()
            else -> null
        } ?: return@runCatching null
        val cid = (get("/movie/$tid")["belongs_to_collection"] as? JsonObject)?.i("id")?.toString() ?: return@runCatching null
        collection(cid)?.takeIf { it.second.size >= 2 }
    }.getOrNull()

    /** Acteurs et actrices du moment (avec photo). */
    suspend fun popularPeople(): List<Person> = runCatching {
        (get("/person/popular", mapOf("page" to "1")).arr("results").orEmpty() + get("/person/popular", mapOf("page" to "2")).arr("results").orEmpty())
            .mapNotNull { it as? JsonObject }.filter { !it.s("profile_path").isNullOrBlank() }
            .mapNotNull { o -> o.i("id")?.let { id ->
                val kf = (o.arr("known_for")?.firstOrNull() as? JsonObject)?.let { it.s("title") ?: it.s("name") }
                Person(id.toString(), o.s("name") ?: "", img(o.s("profile_path"), "w185"), kf) } }.distinctBy { it.id }
    }.getOrDefault(emptyList())

    /** Image fraîche de chaque catégorie : un film très populaire du genre, au hasard parmi les premiers. */
    suspend fun genreBackdrops(names: List<String>): Map<String, String> = coroutineScope {
        names.map { g -> async { runCatching {
            val gid = MOVIE_GENRES[g] ?: return@runCatching null
            val r = get("/discover/movie", mapOf("with_genres" to gid.toString(), "sort_by" to "popularity.desc", "vote_count.gte" to "200"))
                .arr("results")?.mapNotNull { it as? JsonObject }?.filter { !it.s("backdrop_path").isNullOrBlank() }?.take(10).orEmpty()
            r.randomOrNull()?.s("backdrop_path")?.let { g to it }
        }.getOrNull() } }.awaitAll().filterNotNull().toMap()
    }

    private var provCache: List<Triple<String, String, String>>? = null

    /** Toutes les plateformes proposées en France (identifiant, nom officiel, logo), lues chez TMDB et gardées en mémoire. */
    suspend fun allProviders(): List<Triple<String, String, String>> {
        provCache?.let { return it }
        val out = LinkedHashMap<String, Triple<String, String, String>>()
        for (k in listOf("movie", "tv")) runCatching {
            get("/watch/providers/$k", mapOf("watch_region" to "FR")).arr("results")?.mapNotNull { it as? JsonObject }?.forEach { o ->
                val id = o.i("provider_id")?.toString() ?: return@forEach
                val name = o.s("provider_name") ?: return@forEach
                val logo = o.s("logo_path") ?: return@forEach
                out.putIfAbsent(id, Triple(id, name, logo))
            }
        }
        return out.values.toList().also { if (it.isNotEmpty()) provCache = it }
    }

    /**
     * Visuel de chaque plateforme en France.
     * Cherche dans les films ET les séries, et accepte abonnement, gratuit, publicité,
     * location ou achat. Privilégie un backdrop panoramique ; à défaut utilise une affiche.
     * Le premier résultat populaire est conservé pour éviter les changements aléatoires.
     */
    suspend fun providerBackdrops(ids: List<String>): Map<String, String> = coroutineScope {
        ids.distinct().map { pid -> async {
            runCatching {
                val params = mapOf(
                    "watch_region" to "FR",
                    "with_watch_providers" to pid,
                    "with_watch_monetization_types" to "flatrate|free|ads|rent|buy",
                    "sort_by" to "popularity.desc",
                    "page" to "1",
                )
                val movieResults = get("/discover/movie", params).arr("results")
                    ?.mapNotNull { it as? JsonObject }.orEmpty()
                val tvResults = get("/discover/tv", params).arr("results")
                    ?.mapNotNull { it as? JsonObject }.orEmpty()
                val candidates = movieResults + tvResults
                val backdrop = candidates.firstNotNullOfOrNull { it.s("backdrop_path")?.takeIf { it.isNotBlank() } }
                val poster = candidates.firstNotNullOfOrNull { it.s("poster_path")?.takeIf { it.isNotBlank() } }
                (backdrop ?: poster)?.let { pid to it }
            }.getOrNull()
        } }.awaitAll().filterNotNull().toMap()
    }

    suspend fun trending(type: String): List<MetaPreview> = runCatching {
        get("/trending/${kind(type)}/week").arr("results")?.mapNotNull { it as? JsonObject }?.filter { Featured.ok(it) }?.mapNotNull { o -> preview(o, type) }
            ?.filter { it.poster != null } ?: emptyList()
    }.getOrDefault(emptyList())

    /** Clé YouTube de la meilleure bande-annonce : française, sinon québécoise, sinon version originale. */
    suspend fun trailerVF(type: String, id: String): String? = runCatching {
        val k = kind(type)
        val tid = when {
            id.startsWith("tmdb:") -> id.split(":").getOrNull(2)
            id.startsWith("tt") -> {
                val f = get("/find/${id.substringBefore(":")}", mapOf("external_source" to "imdb_id"))
                (f.arr(if (k == "tv") "tv_results" else "movie_results")?.firstOrNull() as? JsonObject)?.i("id")?.toString()
            }
            else -> null
        } ?: return@runCatching null
        val vids = ytVideos(k, tid)
        // Français d'abord, puis québécois, puis version originale (anglais…) : le lecteur YouTube propose les sous-titres français
        fun best(t: String): JsonObject? { val l = vids.filter { it.s("type") == t }; val r = l.firstOrNull()?.let { vidRank(it) } ?: return null
            return l.firstOrNull { vidRank(it) == r && it.s("official") == "true" && (it.i("size") ?: 0) >= 720 } ?: l.firstOrNull { vidRank(it) == r } }
        (best("Trailer") ?: best("Teaser"))?.s("key")
    }.getOrNull()

    /** Début des « nouveautés » : le 1er janvier, ou il y a six mois tant que l'année vient de commencer (sinon plus rien en janvier). */
    fun freshSince(now: java.time.LocalDate = java.time.LocalDate.now()): java.time.LocalDate = if (now.monthValue <= 3) now.minusMonths(6) else now.withDayOfYear(1)
    /**
     * Nouveautés de l'année déjà sorties en VOD (numérique ou disque, en France puis ailleurs), les plus populaires d'abord ; 2 films pour 1 série.
     * Les genres refusés par l'écran de veille (horreur, thriller, crime, guerre…) sont écartés dès la demande.
     */
    suspend fun freshVod(kidsOnly: Boolean = false): List<MetaPreview> {
        // Kids : les films « G » les plus récents (trop peu de sorties dans l'année pour s'y limiter)
        if (kidsOnly) return listOf(0, 20).flatMap { n -> runCatching { catalog(CatalogDef("movie", "kids_new", ""), mapOf("skip" to "$n")) }.getOrDefault(emptyList()) }
        val from = freshSince().toString(); val to = today()
        suspend fun page(k: String, p: Map<String, String>) = runCatching { get("/discover/$k", p + mapOf("sort_by" to "popularity.desc", "vote_count.gte" to "5")).arr("results")?.mapNotNull { (it as? JsonObject)?.let { o -> preview(o, if (k == "tv") "series" else "movie") } } ?: emptyList() }.getOrDefault(emptyList())
        val films = listOf("FR", "US").flatMap { r -> (1..3).flatMap { n -> page("movie", mapOf("page" to "$n", "region" to r, "with_release_type" to "4|5", "release_date.gte" to from, "release_date.lte" to to,
            "primary_release_date.gte" to from, "without_genres" to "27,53,80,10752,9648,37")) } }.distinctBy { it.id }
        val shows = (1..2).flatMap { n -> page("tv", mapOf("page" to "$n", "first_air_date.gte" to from, "first_air_date.lte" to to, "without_genres" to "80,9648,10768,37")) }.distinctBy { it.id }
        return buildList { var i = 0; var j = 0; while (i < films.size || j < shows.size) { repeat(2) { if (i < films.size) add(films[i++]) }; if (j < shows.size) add(shows[j++]) } }
    }

    /** Écran de veille : tendances du jour (« day ») ou de la semaine (« week »), films et séries mélangés, dans l'ordre du classement TMDB. */
    suspend fun idleTrends(window: String, kidsOnly: Boolean = false): List<MetaPreview> = idleList("/trending/all/$window", emptyMap(), kidsOnly)
    /** Écran de veille : films à l'affiche en France. */
    suspend fun idleCinema(kidsOnly: Boolean = false): List<MetaPreview> = idleList("/movie/now_playing", mapOf("region" to "FR"), kidsOnly)
    private suspend fun idleList(path: String, params: Map<String, String>, kidsOnly: Boolean): List<MetaPreview> =
        (1..4).flatMap { n -> runCatching { get(path, params + ("page" to "$n")).arr("results").orEmpty() }.getOrDefault(emptyList()) }
            .mapNotNull { it as? JsonObject }.mapNotNull { o ->
                val type = when (o.s("media_type")) { null, "movie" -> "movie"; "tv" -> "series"; else -> return@mapNotNull null } // pas les acteurs
                val genres = o.arr("genre_ids").orEmpty().mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.content?.toIntOrNull() }.toSet()
                if (FamilySafe.genresOk(genres, kidsOnly) && Featured.ok(o)) preview(o, type) else null
            }.filter { it.poster != null }.distinctBy { it.id }

    /** Film à l'affiche en France et pas encore sorti en VOD ni en disque : rien à lire pour l'instant (voir CinemaOnly). */
    suspend fun cinemaOnly(id: String): Boolean = runCatching {
        // Même demande que trailerFamilyFr : la fiche est déjà en mémoire
        val d = get("/movie/${id.split(":").getOrNull(2)}", mapOf("language" to "fr-FR", "append_to_response" to "release_dates,keywords"))
        CinemaOnly.check(d, java.time.LocalDate.now())
    }.getOrDefault(false)

    /** Films de la fête en cours pour l'écran de veille : les plus récents d'abord à Noël, les plus populaires à Halloween. Vide le reste de l'année. */
    suspend fun seasonFilms(ev: String, kidsOnly: Boolean = false): List<MetaPreview> {
        val kw = eventKeywords(ev) ?: return emptyList()
        val q = mapOf("with_keywords" to kw, "primary_release_date.lte" to today(), "sort_by" to "popularity.desc") +
            (if (ev == "christmas") mapOf("primary_release_date.gte" to monthsAgo(36), "vote_count.gte" to "5", "without_genres" to "27,53,80,10752,9648,37") else mapOf("vote_count.gte" to "100")) + (if (kidsOnly) mapOf("with_genres" to "10751|16") else emptyMap())
        return (1..3).flatMap { n -> runCatching { get("/discover/movie", q + ("page" to "$n")).arr("results")?.mapNotNull { (it as? JsonObject)?.let { o -> preview(o, "movie") } } ?: emptyList() }.getOrDefault(emptyList()) }
            .filter { it.poster != null }.distinctBy { it.id }.let { l -> if (ev == "christmas") l.sortedByDescending { it.releaseInfo?.take(4)?.toIntOrNull() ?: 0 } else l }
    }
    /** Affiche montrable devant des enfants (voir FamilySafe). */
    suspend fun posterOk(id: String, kidsOnly: Boolean = false): Boolean = runCatching {
        val d = get("/movie/${id.split(":").getOrNull(2)}", mapOf("language" to "fr-FR", "append_to_response" to "release_dates,keywords"))
        FamilySafe.ok(d, tv = false, kidsOnly = kidsOnly, poster = true) && (!kidsOnly || KidsRating.ok(d, tv = false))
    }.getOrDefault(false)

    /**
     * Bande-annonce pour l'écran de veille : TOUT PUBLIC et en FRANÇAIS seulement (des enfants passent devant la télé).
     * Le tri (genres, classements français et étrangers, mots-clés) est dans FamilySafe. [kidsOnly] : profil enfant.
     * Null = on saute ce titre (pas de repli en anglais, pas de bande-annonce « red band »).
     */
    suspend fun trailerFamilyFr(type: String, id: String, kidsOnly: Boolean = false): String? = runCatching {
        val k = kind(type)
        val tid = when {
            id.startsWith("tmdb:") -> id.split(":").getOrNull(2)
            id.startsWith("tt") -> {
                val f = get("/find/${id.substringBefore(":")}", mapOf("external_source" to "imdb_id"))
                (f.arr(if (k == "tv") "tv_results" else "movie_results")?.firstOrNull() as? JsonObject)?.i("id")?.toString()
            }
            else -> null
        } ?: return@runCatching null
        val d = get("/$k/$tid", mapOf("language" to "fr-FR", "append_to_response" to if (k == "tv") "content_ratings,keywords" else "release_dates,keywords"))
        if (!FamilySafe.ok(d, tv = k == "tv", kidsOnly = kidsOnly) || (kidsOnly && !KidsRating.ok(d, tv = k == "tv"))) return@runCatching null
        val vids = ytVideos(k, tid).filter { it.s("iso_639_1") == "fr" }
            .filter { v -> val n = (v.s("name") ?: "").lowercase(); "red band" !in n && "restricted" !in n && "-16" !in n && "-18" !in n && "interdit" !in n }
            .filter { (it.i("size") ?: 0) >= 1080 } // plein écran sur une télé : Full HD minimum
        val l = vids.filter { it.s("type") == "Trailer" }.ifEmpty { vids.filter { it.s("type") == "Teaser" } }
        (l.firstOrNull { it.s("official") == "true" } ?: l.firstOrNull())?.s("key")
    }.getOrNull()

    /** Rang d'une vidéo : français de France, québécois, anglais, autres langues (toutes acceptées). */
    private fun vidRank(o: JsonObject): Int = when (o.s("iso_639_1")) { "fr" -> if (o.s("iso_3166_1") == "CA") 1 else 0; "en" -> 2; else -> 3 }
    /** Score fin : VF annoncée dans le titre, officielle, haute définition d'abord ; red band en retrait. */
    private fun vidScore(o: JsonObject): Int {
        val n = (o.s("name") ?: "").lowercase()
        var sc = vidRank(o) * 100
        if (Regex("\\bvf\\b|version française|doublage|doublée").containsMatchIn(n)) sc -= 40
        if ("vostfr" in n || "sous-titr" in n) sc -= 15
        if (o.s("official") == "true") sc -= 20
        val size = o.i("size") ?: 0
        if (size >= 1080) sc -= 8 else if (size >= 720) sc -= 4 else sc += 40 // image floue : seulement s'il n'y a rien de mieux dans cette langue
        if ("red band" in n || "restricted" in n) sc += 25
        return sc
    }
    private suspend fun ytVideos(k: String, tid: String): List<JsonObject> {
        suspend fun fetch(params: Map<String, String>) =
            (get("/$k/$tid/videos", params).arr("results")?.mapNotNull { it as? JsonObject } ?: emptyList())
                .filter { it.s("site") == "YouTube" && !it.s("key").isNullOrBlank() }
        var vids = fetch(mapOf("language" to "fr-FR", "include_video_language" to "fr,en,null"))
        if (vids.isEmpty()) vids = fetch(mapOf("language" to "fr-FR")) // repli toutes langues
        return vids.distinctBy { it.s("key") }
            .withIndex().sortedWith(compareBy<IndexedValue<JsonObject>> { vidScore(it.value) }.thenByDescending { it.value.s("published_at") ?: "" }.thenBy { it.index }).map { it.value }
    }

    data class TVideo(val key: String, val name: String, val type: String, val year: String?)
    /** Toutes les vidéos YouTube (bandes-annonces, teasers, extraits…), françaises d'abord, puis québécoises, puis les autres langues. */
    suspend fun videosFr(type: String, id: String): List<TVideo> = runCatching {
        val k = kind(type)
        val tid = when {
            id.startsWith("tmdb:") -> id.split(":").getOrNull(2)
            id.startsWith("tt") -> (get("/find/${id.substringBefore(":")}", mapOf("external_source" to "imdb_id"))
                .arr(if (k == "tv") "tv_results" else "movie_results")?.firstOrNull() as? JsonObject)?.i("id")?.toString()
            else -> null
        } ?: return@runCatching emptyList()
        ytVideos(k, tid).map { TVideo(it.s("key")!!, it.s("name") ?: "Vidéo", it.s("type") ?: "Trailer", it.s("published_at")?.take(4)) }
    }.getOrDefault(emptyList())

    /** French details on top of an add-on's meta (or a TMDB-only meta when [base] is null). */
    suspend fun enrich(type: String, imdb: String?, tmdbId: String?, base: MetaDetail?): MetaDetail? = runCatching {
        val k = kind(type)
        val tid = tmdbId ?: imdb?.let { tt ->
            val f = get("/find/$tt", mapOf("external_source" to "imdb_id"))
            (f.arr(if (k == "tv") "tv_results" else "movie_results")?.firstOrNull() as? JsonObject)?.i("id")?.toString()
        } ?: return@runCatching base
        val d = get("/$k/$tid", mapOf("append_to_response" to "credits,images," + (if (k == "tv") "content_ratings" else "release_dates"), "include_image_language" to "fr,en,null"))
        val logos = d.obj("images")?.arr("logos")?.mapNotNull { it as? JsonObject } ?: emptyList()
        val logo = (logos.firstOrNull { it.s("iso_639_1") == "fr" } ?: logos.firstOrNull { it.s("iso_639_1") == "en" })?.s("file_path")
        val frGenres = d.arr("genres")?.mapNotNull { (it as? JsonObject)?.s("name") } ?: emptyList()
        val castObjs = d.obj("credits")?.arr("cast")?.mapNotNull { it as? JsonObject }?.take(15) ?: emptyList()
        val cast = castObjs.mapNotNull { it.s("name") }.take(6)
        val crewObjs = d.obj("credits")?.arr("crew")?.mapNotNull { it as? JsonObject } ?: emptyList()
        val dirObj = crewObjs.firstOrNull { it.s("job") == "Director" }
        val dirPerson = dirObj?.i("id")?.let { Person(it.toString(), dirObj.s("name") ?: "", img(dirObj.s("profile_path"), "w185"), if (dirObj.i("gender") == 1) "Réalisatrice" else "Réalisateur") }
        val people = listOfNotNull(dirPerson) + castObjs.mapNotNull { c -> c.i("id")?.let { Person(it.toString(), c.s("name") ?: "", img(c.s("profile_path"), "w185"), c.s("character")) } }
        val runtime = d.i("runtime") ?: (d.arr("episode_run_time")?.firstOrNull() as? kotlinx.serialization.json.JsonPrimitive)?.content?.toIntOrNull()
        val date = d.s("release_date") ?: d.s("first_air_date")
        val p0 = base?.preview
        val id = imdb ?: p0?.id ?: "tmdb:$type:$tid"
        val preview = MetaPreview(
            id = id, type = type,
            name = d.s("title") ?: d.s("name") ?: p0?.name ?: "",
            poster = img(d.s("poster_path"), "w500") ?: p0?.poster,
            background = img((d.obj("images")?.arr("backdrops")?.mapNotNull { it as? JsonObject }?.firstOrNull { it.s("iso_639_1") == null })?.s("file_path") ?: d.s("backdrop_path"), "w1280") ?: p0?.background,
            logo = img(logo, "w500") ?: p0?.logo,
            description = d.s("overview"), // français uniquement
            releaseInfo = p0?.releaseInfo ?: date?.take(4),
            imdbRating = p0?.imdbRating ?: d.s("vote_average")?.toDoubleOrNull()?.takeIf { it > 0 }?.let { "%.1f".format(java.util.Locale.US, it) },
            genres = frGenres.ifEmpty { p0?.genres ?: emptyList() },
        )
        var videos = base?.videos ?: emptyList()
        if (k == "tv") {
            val seasons = (d.arr("seasons")?.mapNotNull { (it as? JsonObject)?.i("season_number") } ?: emptyList()).filter { it > 0 }
            val eps = coroutineScope {
                seasons.map { s -> async { runCatching { get("/tv/$tid/season/$s") }.getOrNull() } }.awaitAll()
            }.filterNotNull().flatMap { so -> so.arr("episodes")?.mapNotNull { it as? JsonObject } ?: emptyList() }
            val byKey = eps.associateBy { "${it.i("season_number")}:${it.i("episode_number")}" }
            if (videos.isEmpty() && imdb != null) {
                videos = eps.map { e ->
                    Video("$imdb:${e.i("season_number")}:${e.i("episode_number")}", "", e.i("season_number"), e.i("episode_number"), e.s("air_date"), null, null)
                }
            }
            videos = videos.map { v ->
                val e = byKey["${v.season}:${v.episode}"] ?: return@map v
                val name = e.s("name")?.takeUnless { Regex("^[ÉE]pisode \\d+$").matches(it) }
                v.copy(title = name ?: "Épisode ${v.episode ?: ""}", overview = e.s("overview"),
                    thumbnail = img(e.s("still_path"), "w300") ?: v.thumbnail, released = v.released ?: e.s("air_date"))
            }
        }
        val cert = if (k == "tv") d.obj("content_ratings")?.arr("results")?.mapNotNull { it as? JsonObject }?.firstOrNull { it.s("iso_3166_1") == "FR" }?.s("rating")
            else d.obj("release_dates")?.arr("results")?.mapNotNull { it as? JsonObject }?.firstOrNull { it.s("iso_3166_1") == "FR" }
                ?.arr("release_dates")?.mapNotNull { (it as? JsonObject)?.s("certification") }?.firstOrNull { it.isNotBlank() }
        val status = when (d.s("status")) { "Released" -> "SORTI"; "Returning Series" -> "EN COURS"; "Ended" -> "TERMINÉE"; "Canceled" -> "ANNULÉE"; "Planned", "In Production", "Post Production", "Rumored" -> "À VENIR"; else -> null }
        val ex = buildMap<String, String> {
            cert?.let { put("cert", if (it == "U" || it == "TP") "TP" else it) }
            status?.let { put("status", it) }
            (d.arr("production_countries")?.firstOrNull() as? JsonObject)?.s("name")?.let { put("country", it) }
            d.s("original_language")?.let { put("lang", it.uppercase()) }
            frDate(date)?.let { put("date", it) }
            date?.takeIf { it.length >= 10 }?.let { put("released", it.take(10)) }
            d.s("vote_average")?.toDoubleOrNull()?.takeIf { it > 0 }?.let { put("tmdb", "%.1f".format(java.util.Locale.FRANCE, it * 10)) }
            // Fiche complète (comme le téléphone) : scénaristes, sociétés, pays et langue en toutes lettres, statut en français
            val writers = crewObjs.filter { it.s("job") in setOf("Screenplay", "Writer", "Story", "Novel", "Author", "Teleplay", "Characters") }.mapNotNull { it.s("name") }.distinct().take(3)
            if (writers.isNotEmpty()) put("writers", writers.joinToString(", "))
            // Productions (et chaînes pour une série) : « identifiant|nom|logo », celles qui ont un logo d'abord
            fun makers(field: String, kind: String) = d.arr(field)?.mapNotNull { it as? JsonObject }.orEmpty().filter { it.i("id") != null && !it.s("name").isNullOrBlank() }
                .distinctBy { it.i("id") }.sortedBy { it.s("logo_path").isNullOrBlank() }.map { "$kind:${it.i("id")}|${it.s("name")!!.replace("|", " ").replace(";;", " ")}|${img(it.s("logo_path"), "w300") ?: ""}" }
            val comps = (if (k == "tv") makers("networks", "net").take(3) else emptyList()) + makers("production_companies", "comp").take(8)
            if (comps.isNotEmpty()) put("companies", comps.joinToString(";;"))
            val iso = (d.arr("production_countries")?.firstOrNull() as? JsonObject)?.s("iso_3166_1") ?: d.arr("origin_country")?.firstOrNull()?.let { (it as? kotlinx.serialization.json.JsonPrimitive)?.content }
            iso?.let { java.util.Locale("", it).getDisplayCountry(java.util.Locale.FRENCH).takeIf { n -> n.isNotBlank() }?.let { n -> put("countryName", n) } }
            d.s("original_language")?.let { java.util.Locale(it).getDisplayLanguage(java.util.Locale.FRENCH).takeIf { n -> n.isNotBlank() }?.let { n -> put("langName", n.replaceFirstChar { c -> c.uppercase() }) } }
            when (d.s("status")) { "Released" -> "Sorti"; "Returning Series" -> "En cours"; "Ended" -> "Terminée"; "Canceled" -> "Annulée"; "Planned" -> "À venir"
                "In Production" -> "En production"; "Post Production" -> "En post-production"; "Rumored" -> "Annoncé"; else -> null }?.let { put("statusFr", it) }
            if (k == "tv") { d.i("number_of_seasons")?.let { put("seasons", it.toString()) }; d.i("number_of_episodes")?.let { put("episodes", it.toString()) } }
        }
        MetaDetail(preview, runtime?.let { "$it min" } ?: base?.runtime, videos, cast.ifEmpty { base?.cast ?: emptyList() },
            base?.director?.takeIf { it.isNotEmpty() } ?: listOfNotNull(dirObj?.s("name")), base?.defaultVideoId, people, ex)
    }.getOrElse { base }

    /**
     * Page d'un acteur ou d'une actrice. [works] : déjà sortis ; [soon] : à venir (date de sortie dans [MetaPreview.releaseInfo]) ;
     * [roles] : personnage joué, par identifiant de titre.
     */
    data class PersonPage(val id: String, val name: String, val photo: String?, val bio: String?, val job: String?, val facts: List<String>, val works: List<MetaPreview>,
        val soon: List<MetaPreview> = emptyList(), val knownFor: List<MetaPreview> = emptyList(), val directed: Set<String> = emptySet(),
        val roles: Map<String, String> = emptyMap(), val backdrop: String? = null)

    private val MONTHS = listOf("janvier", "février", "mars", "avril", "mai", "juin", "juillet", "août", "septembre", "octobre", "novembre", "décembre")
    private fun frDate(d: String?): String? {
        val p = d?.split("-")?.mapNotNull { it.toIntOrNull() } ?: return null
        if (p.size < 3 || p[1] !in 1..12) return null
        return "${if (p[2] == 1) "1er" else p[2].toString()} ${MONTHS[p[1] - 1]} ${p[0]}"
    }

    /** Page acteur fictive : uniquement dans la version de test (debug), pour les captures automatiques sans clé TMDB. */
    private fun demoPerson(): PersonPage {
        fun mp(i: Int, n: String, t: String, y: String, r: String) = MetaPreview(id = "demo$i", type = t, name = n, poster = "https://placehold.co/300x450/1f2a5c/ffffff/png?text=${n.replace(' ', '+')}", releaseInfo = y, imdbRating = r)
        val names = listOf("Film A" to "movie", "Série B" to "series", "Film C" to "movie", "Film D" to "movie", "Série E" to "series", "Film F" to "movie", "Film G" to "movie", "Film H" to "movie",
            "Film I" to "movie", "Série J" to "series", "Film K" to "movie", "Film L" to "movie", "Film M" to "movie", "Film N" to "movie", "Série O" to "series", "Film P" to "movie")
        val works = names.mapIndexed { i, (n, t) -> mp(i, n, t, (2026 - i).toString(), "${8 - i % 4}.${i % 9}") }
        return PersonPage("demo", "Alan Démo", "https://placehold.co/342x513/444/fff/png?text=Alan", "Acteur, producteur et scénariste américain, connu pour ses rôles dans de nombreux films d'action et séries à succès. Texte fictif pour les captures de test.",
            "Acteur et réalisateur", listOf("44 ans", "Né le 28 novembre 1982", "Grand Forks"), works, works.take(2).map { it.copy(id = it.id + "s", releaseInfo = "12 mars 2027") }, works.take(6), setOf("demo2", "demo5"), works.associate { it.id to "Personnage" })
    }

    /** Résumé Wikipédia en français pour une personne, ou null. Jamais de texte anglais. */
    private suspend fun wikiBioFr(name: String?): String? {
        val n = name?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return runCatching {
            val arr = Tvo.client.getJsonArray("https://fr.wikipedia.org/w/api.php?action=opensearch&limit=1&namespace=0&format=json&search=" + enc(n))
            val titles = arr.getOrNull(1) as? kotlinx.serialization.json.JsonArray ?: return null
            val title = (titles.firstOrNull() as? kotlinx.serialization.json.JsonPrimitive)?.content ?: return null
            val norm = { x: String -> x.lowercase().replace(Regex("[^a-zà-ÿ ]"), "").split(" ").filter { it.length > 2 }.toSet() }
            if (norm(title).intersect(norm(n)).isEmpty()) return null
            val sum = Tvo.client.getJson("https://fr.wikipedia.org/api/rest_v1/page/summary/" + enc(title.replace(" ", "_")))
            if (sum.s("type") == "disambiguation") return null
            sum.s("extract")?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    // Présence en tant que soi-même (plateaux télé, cérémonies) ou images d'archives : pas un rôle
    private val NOT_A_ROLE = Regex("\\b(self|himself|herself|themselves|archive|lui-même|elle-même)\\b", RegexOption.IGNORE_CASE)
    private val KIDS_GENRES = setOf(16, 10751, 10762)

    /** @param kids profil enfant : seulement les titres pour enfants et familles. */
    suspend fun person(id: String, kids: Boolean = false): PersonPage? = if (id == "demo" && app.tvo.tv.BuildConfig.DEBUG) demoPerson() else runCatching {
        val d = get("/person/$id", mapOf("append_to_response" to "combined_credits"))
        val cc = d.obj("combined_credits")
        // Dates comparées en texte (AAAA-MM-JJ) : java.time n'existe pas avant Android 8, la page y restait bloquée
        val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        class Credit(val o: JsonObject, val m: MetaPreview) {
            val date = (o.s("release_date") ?: o.s("first_air_date")).orEmpty()
            val votes = o.i("vote_count") ?: 0
            val job = o.s("job")
            /** Titres marquants : très vus, et où la personne compte (haut du générique, plusieurs épisodes). */
            val weight = if (m.type == "series") votes * 2.0 * ((o.i("episode_count") ?: 10).coerceAtMost(10) / 10.0) else votes / (1.0 + (o.i("order") ?: 0) * 0.25)
        }
        fun conv(o: JsonObject): Credit? {
            val t = when (o.s("media_type")) { "tv" -> "series"; "movie" -> "movie"; else -> null } ?: return null
            if (NOT_A_ROLE.containsMatchIn(o.s("character").orEmpty()) || o.s("job") == "Thanks") return null
            val g = (o.arr("genre_ids") ?: emptyList()).mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.content?.toIntOrNull() }
            if (10767 in g || 10763 in g) return null // talk-shows et journaux
            if (kids && (g.none { it in KIDS_GENRES } || 27 in g)) return null
            if (t == "series" && o.i("episode_count")?.let { it < 2 } == true) return null
            return preview(o, t)?.takeIf { it.poster != null }?.let { Credit(o, it) }
        }
        val cast0 = (cc?.arr("cast") ?: emptyList()).mapNotNull { (it as? JsonObject)?.let(::conv) }
        val crew0 = (cc?.arr("crew") ?: emptyList()).mapNotNull { (it as? JsonObject)?.let(::conv) }
        val okIds = if (kids) filterKids((cast0 + crew0).map { it.m }.distinctBy { it.id }).map { it.id }.toSet() else null
        val cast = if (okIds == null) cast0 else cast0.filter { it.m.id in okIds }
        val crew = if (okIds == null) crew0 else crew0.filter { it.m.id in okIds }
        val made = crew.filter { it.job in setOf("Director", "Writer", "Screenplay", "Creator") }
        val all = (cast + crew).distinctBy { it.m.id }.sortedByDescending { it.o.s("popularity")?.toDoubleOrNull() ?: 0.0 }
        val (later, out) = all.partition { it.date > today }
        val dept = d.s("known_for_department")
        val knownFor = (if (dept == "Directing" || dept == "Writing") made + cast else cast).filter { it.date.isNotEmpty() && it.date <= today && it.votes > 0 }
            .sortedByDescending { it.weight }.distinctBy { it.m.id }.take(12).map { it.m }
        val roles = cast.groupBy { it.m.id }.mapNotNull { (k, l) -> l.firstNotNullOfOrNull { c -> c.o.s("character")?.let(::roleFr)?.takeIf { it.isNotBlank() } }?.let { k to it } }.toMap()
        // Biographie en français uniquement : TMDB sinon Wikipédia FR, pas de repli en anglais
        val bio = d.s("biography")?.takeIf { it.isNotBlank() } ?: wikiBioFr(d.s("name"))
        val f = d.i("gender") == 1; val e = when (d.i("gender")) { 1 -> "e"; 2 -> ""; else -> "(e)" }
        val job = when (dept) {
            "Acting" -> (if (f) "Actrice" else "Acteur") + if (crew.count { it.job == "Director" } > 0) (if (f) " et réalisatrice" else " et réalisateur") else ""
            "Directing" -> if (f) "Réalisatrice" else "Réalisateur"
            "Writing" -> "Scénariste"
            "Production" -> if (f) "Productrice" else "Producteur"
            else -> null
        }
        val dead = d.s("deathday")?.takeIf { it.length == 10 }
        val age = d.s("birthday")?.takeIf { it.length == 10 }?.let { b -> val e2 = dead ?: today; (e2.take(4).toInt() - b.take(4).toInt()) - (if (e2.drop(5) < b.drop(5)) 1 else 0) }
        val facts = listOfNotNull(age?.takeIf { dead == null }?.let { "$it ans" }, frDate(d.s("birthday"))?.let { "Né$e le $it" },
            frDate(d.s("deathday"))?.let { "Décédé$e le $it" + (age?.let { a -> " à $a ans" } ?: "") }, d.s("place_of_birth")?.takeIf { it.isNotBlank() })
        PersonPage(id, d.s("name") ?: "", img(d.s("profile_path"), "h632"), bio, job, facts, out.map { it.m },
            later.sortedBy { it.date }.map { it.m.copy(releaseInfo = frDate(it.date) ?: it.m.releaseInfo, imdbRating = null) }, knownFor, made.map { it.m.id }.toSet(), roles,
            (knownFor + out.map { it.m }).firstNotNullOfOrNull { it.background }?.replace("/w780/", "/w1280/"))
    }.getOrNull()

    private fun roleFr(c: String) = c.replace(Regex("\\((uncredited|credit only)\\)", RegexOption.IGNORE_CASE), "").replace("(voice)", "(voix)").trim()

    /** Partenaires de jeu les plus fréquents, lus dans le générique des titres les plus connus. */
    suspend fun partners(p: PersonPage): List<Person> = kotlinx.coroutines.coroutineScope {
        val casts = p.knownFor.take(8).map { m -> async { m to runCatching { get("/${kind(m.type)}/${m.id.substringAfterLast(":")}/credits").arr("cast") }.getOrNull().orEmpty().mapNotNull { it as? JsonObject }.take(10) } }.map { it.await() }
        casts.flatMap { (m, l) -> l.mapIndexed { i, o -> Triple(o, m, i) } }.filter { (o, _, _) -> o.i("id") != null && o.i("id").toString() != p.id && o.s("profile_path") != null }
            .groupBy { it.first.i("id")!! }.entries.sortedWith(compareByDescending<Map.Entry<Int, List<Triple<JsonObject, MetaPreview, Int>>>> { it.value.size }.thenBy { it.value.minOf { t -> t.third } })
            .take(14).map { (id, l) -> Person(id.toString(), l[0].first.s("name") ?: "", img(l[0].first.s("profile_path"), "w185"), if (l.size > 1) "${l.size} en commun" else l[0].second.name) }
    }
}
