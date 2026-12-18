package app.tvo.tv.data

import app.tvo.tv.ui.TvoColors
import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

object Defaults {
    val GENRES = listOf("Action", "Adventure", "Animation", "Comedy", "Crime", "Documentary", "Drama", "Family",
        "Fantasy", "History", "Horror", "Mystery", "Romance", "Sci-Fi", "Thriller", "War", "Western")

    val cinemeta = Addon(
        url = "https://v3-cinemeta.strem.io",
        manifest = AddonManifest(
            id = "com.linvo.cinemeta", name = "Cinemeta", version = "3.0",
            description = "Catalogues et fiches des films et séries",
            types = listOf("movie", "series"),
            resources = listOf(AddonResource("catalog"), AddonResource("meta")),
            catalogs = listOf(
                CatalogDef("movie", "top", "Popular", listOf(ExtraDef("genre", options = GENRES), ExtraDef("search"), ExtraDef("skip"))),
                CatalogDef("series", "top", "Popular", listOf(ExtraDef("genre", options = GENRES), ExtraDef("search"), ExtraDef("skip"))),
                CatalogDef("movie", "imdbRating", "Featured", listOf(ExtraDef("genre", options = GENRES), ExtraDef("skip"))),
                CatalogDef("series", "imdbRating", "Featured", listOf(ExtraDef("genre", options = GENRES), ExtraDef("skip"))),
            ),
            idPrefixes = listOf("tt"),
        ),
    )

    val suggested = listOf(
        "https://opensubtitles-v3.strem.io/manifest.json" to "Sous-titres OpenSubtitles (gratuit)",
    )

    val profileColors = listOf(0xFF8B5CF6, 0xFF22D3EE, 0xFFF97316, 0xFF10B981, 0xFFEC4899, 0xFFEAB308, 0xFF3B82F6, 0xFFEF4444)
}

class Store(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("tvo", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** Called after every local change so the sync engine can push it. */
    var onChange: () -> Unit = {}

    private inline fun <reified T> load(key: String): T? =
        prefs.getString(key, null)?.let { runCatching { json.decodeFromString<T>(it) }.getOrNull() }

    private inline fun <reified T> save(key: String, value: T) =
        prefs.edit().putString(key, json.encodeToString(value)).apply()

    val profiles = MutableStateFlow(load<List<Profile>>("profiles") ?: emptyList())
    val addons = MutableStateFlow(NoTv.clean(load<List<Addon>>("addons") ?: listOf(Defaults.cinemeta)))
    val currentProfile = MutableStateFlow<Profile?>(null)
    val library = MutableStateFlow<List<LibraryItem>>(emptyList())
    val progress = MutableStateFlow<List<Progress>>(emptyList())
    val externalPlayer = MutableStateFlow(prefs.getBoolean("externalPlayer", false))
    /** Moteur de lecture : "auto" (rapide + bascule VLC), "vlc" ou "mpv". */
    val engine = MutableStateFlow(prefs.getString("engine", if (prefs.getBoolean("vlcPlayer", false)) "vlc" else "auto") ?: "auto")
    fun setEngine(v: String) { engine.value = v; prefs.edit().putString("engine", v).apply() }
    /** Fréquence d'image auto : la télé passe en 24/25/50 Hz selon le film (supprime les saccades). */
    val afr = MutableStateFlow(prefs.getBoolean("afr", true))
    fun setAfr(v: Boolean) { afr.value = v; prefs.edit().putBoolean("afr", v).apply() }
    /** Son d'ouverture (logo TVO) : activé par défaut. */
    val introSound = MutableStateFlow(prefs.getBoolean("introSound", true))
    fun setIntroSound(v: Boolean) { introSound.value = v; prefs.edit().putBoolean("introSound", v).apply() }
    /** Bandes-annonces automatiques : après 3 minutes sans télécommande, TVO enchaîne des bandes-annonces au hasard (jamais en profil enfant). */
    val idleTrailers = MutableStateFlow(prefs.getBoolean("idleTrailers", true))
    fun setIdleTrailers(v: Boolean) { idleTrailers.value = v; prefs.edit().putBoolean("idleTrailers", v).apply() }
    val tmdbKey = MutableStateFlow(prefs.getString("tmdb_key", null))
    @Volatile var fanartKey: String? = prefs.getString("fanart_key", null)
    fun saveFanartKey(k: String?) { fanartKey = k?.trim()?.ifBlank { null }; prefs.edit().putString("fanart_key", fanartKey).putLong("fanart_t", now()).apply(); onChange() }

    // ---- sources signalées (masquées sur tous les appareils pendant 14 jours) et qualité souhaitée ----
    private val badTtl = 14L * 86_400_000
    val badSources = MutableStateFlow(cleanBad(load<Map<String, Long>>("badsrc") ?: emptyMap()))
    val qpref = MutableStateFlow(load<SyncQPref>("qpref") ?: SyncQPref())
    private fun cleanBad(m: Map<String, Long>) = m.filterValues { System.currentTimeMillis() - it <= badTtl }
    /** Adresse « stable » d'une source : on garde le chemin et les paramètres qui identifient le fichier (id, hash, fichier…)
     *  et on écarte seulement ceux qui changent à chaque appel (jeton, expiration, signature).
     *  Avant, tout ce qui suivait « ? » était ignoré : pour un add-on qui distingue ses sources par un paramètre,
     *  un seul verdict (« pas de français », « source mauvaise ») s'appliquait à toutes ses sources. Même règle sur le téléphone. */
    private val volatileParams = setOf("token", "expires", "expire", "expiry", "exp", "sig", "signature", "hmac", "auth", "policy", "key-pair-id", "ts", "timestamp", "nonce", "st", "e", "ttl")
    fun normUrl(url: String): String {
        val raw = url.substringBefore("#"); val base = raw.substringBefore("?")
        if (!raw.contains('?')) return base
        val kept = raw.substringAfter("?").split("&").filter { it.isNotEmpty() }
            .filter { p -> val n = p.substringBefore("=").lowercase(); n !in volatileParams && !n.startsWith("x-amz-") && !n.startsWith("x-goog-") }.sorted()
        return if (kept.isEmpty()) base else base + "?" + kept.joinToString("&")
    }
    fun srcKey(url: String): String { var h = 5381; for (c in normUrl(url)) h = (h shl 5) + h + c.code; return (h.toLong() and 0xFFFFFFFFL).toString(36) }
    fun isBad(url: String?) = url != null && srcKey(url) in badSources.value
    /** « Ce n'est pas le bon film / épisode » : mémorisé par vidéo dans la même liste que les sources signalées (même durée, même synchro).
     *  Clé « w:vidéo:source » : la source reste lançable à la main, elle est seulement rangée en bas avec un badge. */
    private fun wrongKey(videoId: String, url: String) = "w:$videoId:${srcKey(url)}"
    fun isWrong(videoId: String?, url: String?) = videoId != null && url != null && wrongKey(videoId, url) in badSources.value
    fun markWrong(videoId: String, url: String) {
        badSources.value = cleanBad(badSources.value) + (wrongKey(videoId, url) to System.currentTimeMillis()); save("badsrc", badSources.value); onChange()
    }
    fun reportSource(url: String) {
        badSources.value = cleanBad(badSources.value) + (srcKey(url) to System.currentTimeMillis()); save("badsrc", badSources.value); onChange()
    }
    /** Résultat observé par le lecteur : true = piste française, false = pistes audio présentes sans français. */
    private val audioNoFrTtl = 3L * 86_400_000
    private var audioNoFrAt: Map<String, Long> = load<Map<String, Long>>("audio_nofr_at") ?: emptyMap()
    /** « Pas de français » n'est gardé que 3 jours (un verdict faux ne bloque plus une source pour toujours) ; « français » est gardé. */
    val verifiedAudio = MutableStateFlow(load<Map<String, Boolean>>("verified_audio")
        ?.filter { (k, v) -> v || (audioNoFrAt[k] ?: 0L) > System.currentTimeMillis() - audioNoFrTtl } ?: emptyMap())
    fun audioHasFrench(url: String?): Boolean? = url?.let { verifiedAudio.value[srcKey(it)] }
    fun recordAudio(url: String, hasFrench: Boolean) {
        val k = srcKey(url); val t = System.currentTimeMillis()
        if (!hasFrench) { audioNoFrAt = audioNoFrAt.filterValues { it > t - audioNoFrTtl } + (k to t); save("audio_nofr_at", audioNoFrAt) }
        verifiedAudio.value = verifiedAudio.value + (k to hasFrench)
        save("verified_audio", verifiedAudio.value)
    }
    fun setQpref(v: String) { qpref.value = SyncQPref(v, System.currentTimeMillis()); save("qpref", qpref.value); onChange() }
    /** Qualité 0 = inconnue (toujours acceptée), 1 SD, 2 720p, 3 1080p, 4 4K. */
    fun qpass(q: Int): Boolean = when (qpref.value.v) { "4k" -> q == 0 || q == 4; "1080" -> q == 0 || q == 3; "720" -> q <= 2; else -> true }

    /** Home page layout: hidden rows and custom order (row keys). */
    val home = MutableStateFlow(load<HomeLayout>("home") ?: HomeLayout())

    fun setHome(h: HomeLayout) { val v = h.copy(t = now()); home.value = v; save("home", v); onChange() }

    fun setTmdbKey(k: String?) {
        tmdbKey.value = k?.trim()?.ifBlank { null }
        prefs.edit().putString("tmdb_key", tmdbKey.value).putLong("tmdb_t", now()).apply()
        onChange()
    }

    private fun now() = System.currentTimeMillis()

    // ---- profiles ----
    fun selectProfile(p: Profile) {
        currentProfile.value = p
        TvoColors.setAccent(p.color)
        prefs.edit().putString("last_profile", p.id).apply()
        library.value = load("library_${p.id}") ?: emptyList()
        progress.value = load("progress_${p.id}") ?: emptyList()
    }

    fun remoteCats(): String? = prefs.getString("remote_cats", null)
    fun setRemoteCats(s: String) { prefs.edit().putString("remote_cats", s).apply() }
    fun saveLastStream(videoId: String, s: StreamItem) {
        val u = s.url ?: return
        save("ls_$videoId", LastStream(u, s.headers, s.name, s.addonName, s.bingeGroup))
    }
    fun lastStream(videoId: String): LastStream? = load("ls_$videoId")
    /** Lien mort ou expiré : on l'oublie pour que « Reprendre » propose les sources au lieu de boucler dessus. */
    fun clearLastStream(videoId: String?) { if (videoId != null) prefs.edit().remove("ls_$videoId").apply() }

    /** Dernier profil ouvert, s'il peut s'ouvrir directement (pas de code, pas bloqué). */
    fun lastProfileToOpen(): Profile? {
        val id = prefs.getString("last_profile", null) ?: return null
        val p = profiles.value.firstOrNull { it.id == id } ?: return null
        if (!p.pin.isNullOrBlank() || p.disabled || (p.trialUntil != null && p.trialUntil < now())) return null
        return p
    }

    /** Administrateur : le profil marqué admin, sinon le premier. */
    fun isAdmin(p: Profile?): Boolean = p != null && (p.admin || (profiles.value.none { it.admin } && profiles.value.firstOrNull()?.id == p.id))
    /** Add-ons autorisés pour le profil en cours (choisis par l'administrateur). */
    /** Add-ons partagés par l'administrateur du compte TVO (Denis) avec ce compte de la famille. */
    val shared = MutableStateFlow(load<List<Addon>>("shared_addons") ?: emptyList())
    fun setShared(l: List<Addon>) { shared.value = l; save("shared_addons", l) }
    fun allowed(list: List<Addon>): List<Addon> {
        // Interrupteur général (Addon.off) d'abord : un add-on désactivé n'est utilisé pour personne
        val all = (list + shared.value.filter { s -> list.none { it.url == s.url } }).filter { !it.off }
        val off = currentProfile.value?.off ?: emptyList(); return if (off.isEmpty()) all else all.filter { it.manifest.id !in off } }
    /** Interrupteur général d'un add-on : activé/désactivé pour tout le monde (en plus du réglage par profil). */
    fun setAddonOff(url: String, off: Boolean) = setAddons(addons.value.map { if (it.url == url) it.copy(off = off) else it })
    fun setAddonForProfile(profileId: String, addonId: String, on: Boolean) {
        val list = profiles.value.map { p -> if (p.id != profileId) p else p.copy(off = if (on) p.off - addonId else (p.off + addonId).distinct(), t = now()) }
        profiles.value = list; save("profiles", list)
        list.firstOrNull { it.id == currentProfile.value?.id }?.let { currentProfile.value = it }
        onChange()
    }
    fun upsertProfile(id: String?, name: String, color: Long, icon: String? = null, keepIcon: Boolean = true): Profile {
        val old = profiles.value.firstOrNull { it.id == id }
        val p = (old ?: Profile(UUID.randomUUID().toString(), "", color, admin = profiles.value.isEmpty()))
            .copy(name = name.trim().ifBlank { "Profil" }, color = color, t = now(), icon = if (keepIcon && icon == null) old?.icon else icon?.ifBlank { null })
        val list = profiles.value.toMutableList()
        val idx = list.indexOfFirst { it.id == p.id }
        if (idx >= 0) list[idx] = p else list.add(p)
        profiles.value = list; save("profiles", list)
        if (currentProfile.value?.id == p.id) currentProfile.value = p
        onChange()
        return p
    }

    fun deleteProfile(id: String) {
        val list = profiles.value.filterNot { it.id == id }
        profiles.value = list; save("profiles", list)
        save("profdel", (load<Map<String, Long>>("profdel") ?: emptyMap()) + (id to now()))
        prefs.edit().remove("library_$id").remove("progress_$id").remove("libdel_$id").apply()
        if (currentProfile.value?.id == id) currentProfile.value = null
        onChange()
    }

    // ---- library ----
    fun inLibrary(id: String) = library.value.any { it.id == id }

    fun toggleLibrary(item: LibraryItem) {
        val pid = currentProfile.value?.id ?: return
        val del = (load<Map<String, Long>>("libdel_$pid") ?: emptyMap()).toMutableMap()
        val list = if (inLibrary(item.id)) {
            del[item.id] = now()
            library.value.filterNot { it.id == item.id }
        } else {
            val t = maxOf(now(), (del[item.id] ?: 0L) + 1)
            del.remove(item.id)
            listOf(item.copy(addedAt = t)) + library.value
        }
        library.value = list; save("library_$pid", list); save("libdel_$pid", del)
        onChange()
    }

    // ---- progress ----
    fun saveProgress(profileId: String, p: Progress) {
        val current = if (currentProfile.value?.id == profileId) progress.value else load("progress_$profileId") ?: emptyList()
        val list = (listOf(p) + current.filterNot { it.videoId == p.videoId }).take(400)
        if (currentProfile.value?.id == profileId) progress.value = list
        save("progress_$profileId", list)
        onChange()
    }

    fun removeFromContinue(metaId: String) {
        val pid = currentProfile.value?.id ?: return
        val t = now()
        val list = progress.value.map { if (it.metaId == metaId) it.copy(position = it.duration, updatedAt = t) else it }
        progress.value = list; save("progress_$pid", list)
        onChange()
    }

    /** One entry per title, most recent first, only unfinished. */
    fun continueWatching(list: List<Progress>): List<Progress> =
        list.sortedByDescending { it.updatedAt }.distinctBy { it.metaId }
            .filter { (it.position >= 30_000 || it.fraction >= 0.02f) && !it.finished }.take(20)

    // ---- addons ----
    fun setAddons(list: List<Addon>, userChange: Boolean = true) {
        val clean = NoTv.clean(list)
        addons.value = clean; save("addons", clean)
        if (userChange) { prefs.edit().putLong("addons_t", now()).apply(); onChange() }
    }

    fun addAddon(a: Addon) {
        val list = addons.value.toMutableList()
        val idx = list.indexOfFirst { it.manifest.id == a.manifest.id || it.url == a.url }
        if (idx >= 0) list[idx] = a else list.add(a)
        setAddons(list)
    }

    fun removeAddon(url: String) = setAddons(addons.value.filterNot { it.url == url })

    fun moveAddon(url: String, delta: Int) {
        val list = addons.value.toMutableList()
        val i = list.indexOfFirst { it.url == url }
        val j = i + delta
        if (i < 0 || j !in list.indices) return
        list.add(j, list.removeAt(i)); setAddons(list)
    }

    fun setExternalPlayer(v: Boolean) { externalPlayer.value = v; prefs.edit().putBoolean("externalPlayer", v).apply() }

    // ---- sync ----
    fun syncId(): String = prefs.getString("sync_id", null) ?: UUID.randomUUID().toString().also { prefs.edit().putString("sync_id", it).apply() }
    fun setSyncId(id: String) { prefs.edit().putString("sync_id", id).apply() }
    var lastSync: Long
        get() = prefs.getLong("last_sync", 0)
        set(v) { prefs.edit().putLong("last_sync", v).apply() }

    private fun hex(c: Long) = "#%06X".format(c and 0xFFFFFF)
    private fun color(h: String) = runCatching { 0xFF000000 or h.removePrefix("#").toLong(16) }.getOrDefault(Defaults.profileColors[0])

    @Synchronized
    fun exportDoc(): SyncDoc {
        val profs = mutableMapOf<String, SyncProfile>()
        profiles.value.forEach { profs[it.id] = SyncProfile(it.id, it.name, hex(it.color), it.t, false, it.icon, it.kids, it.pin, it.admin, it.off, it.disabled, it.trialUntil, it.trialDays, it.limit) }
        (load<Map<String, Long>>("profdel") ?: emptyMap()).forEach { (id, t) -> if (id !in profs) profs[id] = SyncProfile(id, "", "#8B5CF6", t, true) }
        val lib = mutableMapOf<String, Map<String, SyncLib>>()
        val prog = mutableMapOf<String, Map<String, Progress>>()
        profiles.value.forEach { p ->
            val m = mutableMapOf<String, SyncLib>()
            (load<List<LibraryItem>>("library_${p.id}") ?: emptyList()).forEach { m[it.id] = SyncLib(it, it.addedAt) }
            (load<Map<String, Long>>("libdel_${p.id}") ?: emptyMap()).forEach { (id, t) ->
                val cur = m[id]
                if (cur == null || cur.t < t) m[id] = SyncLib(cur?.item ?: LibraryItem(id, "movie", ""), t, true)
            }
            lib[p.id] = m
            prog[p.id] = (load<List<Progress>>("progress_${p.id}") ?: emptyList()).associateBy { it.videoId }
        }
        return SyncDoc(1, profs, addons.value, prefs.getLong("addons_t", 0), lib, prog, tmdbKey.value, prefs.getLong("tmdb_t", 0), home.value, cleanBad(badSources.value), qpref.value,
            load<List<String>>("porder"), prefs.getLong("porder_t", 0), fanartKey, prefs.getLong("fanart_t", 0))
    }

    @Synchronized
    fun importDoc(d: SyncDoc) {
        // profiles (keep local order, append new ones)
        val alive = d.profiles.values.filter { !it.del }
        // Ordre choisi sur le téléphone (admin) : s'il est plus récent que le nôtre, il s'applique aussi ici
        val newOrder = d.porder != null && d.porderT > prefs.getLong("porder_t", 0)
        val order = if (newOrder) d.porder!! else profiles.value.map { it.id }
        if (newOrder) { save("porder", d.porder!!); prefs.edit().putLong("porder_t", d.porderT).apply() }
        val list = alive.sortedBy { order.indexOf(it.id).let { i -> if (i < 0) Int.MAX_VALUE else i } }
            .map { Profile(it.id, it.name, color(it.color), it.t, it.icon, it.kids, it.pin, it.admin, it.off, it.disabled, it.trialUntil, it.trialDays, it.limit) }
        profiles.value = list; save("profiles", list)
        save("profdel", d.profiles.values.filter { it.del }.associate { it.id to it.t })
        list.forEach { p ->
            val l = d.lib[p.id] ?: emptyMap()
            save("library_${p.id}", l.values.filter { !it.del }.map { it.item }.sortedByDescending { it.addedAt })
            save("libdel_${p.id}", l.values.filter { it.del }.associate { it.item.id to it.t })
            save("progress_${p.id}", (d.prog[p.id] ?: emptyMap()).values.sortedByDescending { it.updatedAt }.take(400))
        }
        if (d.addonsT > prefs.getLong("addons_t", 0) && d.addons != null && d.addons.isNotEmpty()) {
            addons.value = NoTv.clean(d.addons); save("addons", addons.value); prefs.edit().putLong("addons_t", d.addonsT).apply()
        }
        if (d.home != null && d.home.t > home.value.t) { home.value = d.home; save("home", d.home) }
        badSources.value = cleanBad(d.bad); save("badsrc", badSources.value)
        d.qpref?.let { if (it.t > qpref.value.t) { qpref.value = it; save("qpref", it) } }
        if (d.fanartT > prefs.getLong("fanart_t", 0)) { fanartKey = d.fanartKey; prefs.edit().putString("fanart_key", d.fanartKey).putLong("fanart_t", d.fanartT).apply() }
        if (d.tmdbT > prefs.getLong("tmdb_t", 0)) {
            tmdbKey.value = d.tmdbKey; prefs.edit().putString("tmdb_key", d.tmdbKey).putLong("tmdb_t", d.tmdbT).apply()
        }
        currentProfile.value?.let { cur -> list.firstOrNull { it.id == cur.id }?.let { selectProfile(it) } ?: run { currentProfile.value = null } }
    }
}
