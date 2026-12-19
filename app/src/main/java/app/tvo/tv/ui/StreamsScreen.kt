package app.tvo.tv.ui

import androidx.compose.material.icons.filled.PlayArrow

import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.BorderStroke
import androidx.tv.material3.Border

import androidx.compose.runtime.mutableStateMapOf
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import app.tvo.tv.Tvo
import app.tvo.tv.data.AddonClient
import app.tvo.tv.data.MetaDetail
import app.tvo.tv.data.PlayRequest
import app.tvo.tv.data.StreamItem
import app.tvo.tv.player.PlayerActivity
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun StreamsScreen(type: String, metaId: String, videoId: String) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val rawA by Tvo.store.addons.collectAsState()
    val addons = remember(rawA) { Tvo.store.allowed(rawA) }
    val meta by produceState<MetaDetail?>(Tvo.client.metaCache["$type/$metaId"], metaId) {
        if (value == null) value = runCatching { Tvo.client.meta(addons, type, metaId) }.getOrNull()
    }
    val video = meta?.videos?.firstOrNull { it.id == videoId }
    val streams = remember(videoId) { mutableStateListOf<StreamItem>() }
    val total = remember(addons, videoId) { Tvo.client.streamAddonCount(addons, type, videoId) }
    val responded = remember(videoId) { mutableStateListOf<String>() } // url des add-ons qui ont déjà répondu
    var done by remember(videoId) { mutableIntStateOf(0) }
    var starting by remember { mutableStateOf(false) }
    val firstFr = remember { FocusRequester() }
    var focusedOnce by remember(videoId) { mutableStateOf(false) }

    LaunchedEffect(videoId, addons) {
        Tvo.client.streams(addons, type, videoId).collect { res ->
            streams.addAll(res.items)
            responded.add(res.addon.url)
            done++
        }
    }
    // Test rapide de chaque lien (en-têtes seulement, sans télécharger la vidéo) :
    // temps de réponse + détection des liens qui ne mènent pas à une vraie vidéo.
    data class T(val ok: Boolean, val ms: Long, val lock: String? = null)
    val tests = remember(videoId) { mutableStateMapOf<String, T>() }
    val sem = remember { kotlinx.coroutines.sync.Semaphore(6) }
    val testHttp = remember { Tvo.http.newBuilder().connectTimeout(5, java.util.concurrent.TimeUnit.SECONDS).readTimeout(5, java.util.concurrent.TimeUnit.SECONDS).followRedirects(true).build() }
    LaunchedEffect(streams.size) {
        streams.filter { it.url?.startsWith("http") == true && it.url !in tests }.forEach { st ->
            val u = st.url!!; tests[u] = T(false, -1L)
            launch(kotlinx.coroutines.Dispatchers.IO) {
                sem.acquire()
                try {
                    val t0 = System.currentTimeMillis()
                    var answered = false // le serveur a répondu (même par un refus) : cela vaut la peine de réessayer autrement ; sinon il est injoignable
                    fun probe(head: Boolean): T? = runCatching {
                        val rb = okhttp3.Request.Builder().url(u).apply { st.headers.forEach { (k, v) -> header(k, v) } }
                        // Certains add-ons (proxys, débrideurs) refusent « HEAD » alors que le fichier se lit très bien : on réessaie avec un tout petit morceau (Range)
                        val req = if (head) rb.head().build() else rb.header("Range", "bytes=0-1023").get().build()
                        testHttp.newCall(req).execute().use { r ->
                            answered = true
                            val ct = r.header("Content-Type").orEmpty().lowercase()
                            val len = (r.header("Content-Range")?.substringAfter("/", "")?.toLongOrNull()) ?: r.header("Content-Length")?.toLongOrNull()?.takeIf { head || r.code != 206 } ?: -1L
                            val ok = r.isSuccessful || (head && r.code == 405)
                            if (!ok) return@use null
                            val hls = ".m3u8" in u || "mpegurl" in ct
                            val lock = when {
                                ct.startsWith("text/html") || "json" in ct -> "Demande un service payant"
                                !hls && len in 1..60_000_000L -> "Vidéo d'attente (service payant requis)"
                                else -> null
                            }
                            T(lock == null, System.currentTimeMillis() - t0, lock)
                        }
                    }.getOrNull()
                    val res = probe(true) ?: (if (answered) probe(false) else null) ?: T(false, 0, "Hors ligne")
                    tests[u] = res
                    // Analyse en arrière-plan : on regarde les pistes audio du fichier (sans le lire) pour savoir s'il y a du français
                    if (res.ok && res.lock == null && Tvo.store.audioHasFrench(u) == null)
                        app.tvo.tv.player.SourceProbe.hasFrench(testHttp, u, st.headers)?.let { Tvo.store.recordAudio(u, it) }
                } finally { sem.release() }
            }
        }
    }
    fun langOf(s: StreamItem): String {
        val detected = Tvo.store.audioHasFrench(s.url)
        // Film ou série d'origine française : sa version originale est en français, une source sans langue indiquée compte comme VF.
        val named = srcLang(s).ifEmpty { if (meta?.extra?.get("lang") == "FR") "VF" else "" }
        // Un nom qui dit « VF », « French », « VFF »… reste en français, même si un lecteur n'a pas reconnu la piste.
        return when { detected == true -> if (named == "VF" || named == "VFQ") named else "MULTI"; detected == false && named != "VOSTFR" && named != "VF" && named != "VFQ" -> "VO"; else -> named }
    }
    /** Raison du blocage (cadenas) ou null si la source est utilisable. */
    fun lockOf(s: StreamItem): String? {
        val t = (s.name + " " + s.title).lowercase()
        if ("⬇" in t || "uncached" in t || "non en cache" in t || "[dl]" in t) return "Pas disponible tout de suite (service payant)"
        if (s.url == null) return null
        return tests[s.url]?.lock
    }
    fun score(s: StreamItem): Long { val r = s.url?.let { tests[it] }
        val alive = when { r == null -> 1; r.ms < 0 -> 1; r.ok -> 2; else -> 0 }
        val threeD = Regex("(^|[^a-z0-9])(3d|h-?sbs|half[ ._-]?sbs|f-?sbs|sbs|h-?ou|half[ ._-]?ou|over[ ._-]?under|anaglyph)([^a-z0-9]|$)", RegexOption.IGNORE_CASE).containsMatchIn("${s.name} ${s.title}")
        return (if (Tvo.store.isWrong(videoId, s.url)) -1_000_000_000_000L else 0L) + alive * 100_000_000L - (if (threeD) 150_000_000L else 0L) + langRank(langOf(s)) * 1_000_000L + s.quality * 100_000L - (if (r != null && r.ok) r.ms.coerceAtMost(99_999) else 50_000) }
    var qFilter by remember(videoId) { mutableStateOf<Int?>(null) }
    var showLocked by remember(videoId) { mutableStateOf(false) }
    var showOther by remember(videoId) { mutableStateOf(false) } // MULTI reste visible ; le lecteur vérifie ensuite les pistes audio
    var reportFor by remember { mutableStateOf<StreamItem?>(null) }
    val badMap by Tvo.store.badSources.collectAsState()
    val verifiedAudio by Tvo.store.verifiedAudio.collectAsState()
    val qprefV by Tvo.store.qpref.collectAsState()
    val usableAll = streams.filter { it.playable && !Tvo.store.isBad(it.url) }.sortedByDescending { score(it) }
    val qOk = usableAll.filter { Tvo.store.qpass(it.quality) }
    val qFallback = qprefV.v != "all" && qOk.isEmpty() && usableAll.isNotEmpty()
    val sorted = if (qFallback) usableAll else qOk
    val allLang = sorted.filter { lockOf(it) == null }
    // Aucune source française (ni VF ni MULTI) : on montre tout plutôt qu'une liste vide cachée derrière un bouton
    val hasFrench = allLang.any { val l = langOf(it); l == "VF" || l == "MULTI" || l == "VFQ" || l.isEmpty() }
    // Langue non précisée = peut être en français (le lecteur choisit la piste française tout seul) : montrée ; seules les VO / VOSTFR déclarées sont repliées
    val all = if (showOther || !hasFrench) allLang else allLang.filter { val l = langOf(it); l == "VF" || l == "MULTI" || l == "VFQ" || l.isEmpty() }
    val hiddenLang = allLang.size - all.size
    val locked = sorted.filter { lockOf(it) != null }
    var kindF by remember { mutableStateOf("all") }
    val playable = all.filter { (qFilter == null || it.quality == qFilter) && (kindF == "all" || (if (kindF == "ext") it.url == null else it.url != null)) }
    val torrents = streams.count { !it.playable }
    fun start(s: StreamItem) {
        if (starting) return
        val m = meta ?: return
        starting = true
        scope.launch { play(ctx, m, s, videoId, addons); starting = false }
    }

    Row(Modifier.fillMaxSize()) {
        Column(Modifier.width(320.dp).padding(start = 48.dp, top = 48.dp, end = 24.dp)) {
            val p = meta?.preview
            AsyncImage(p?.poster, p?.name, Modifier.width(220.dp).aspectRatio(2f / 3f).clip(SquircleShape(12.dp)).background(TvoColors.Surface), contentScale = ContentScale.Crop)
            Spacer(Modifier.height(16.dp))
            Text(p?.name ?: "", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text, maxLines = 2)
            if (video?.season == null) androidx.compose.foundation.layout.FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill(if (type == "series") "Série" else "Film", Color(0xCC111827), Color.White)
                p?.releaseInfo?.take(4)?.takeIf { it.isNotBlank() }?.let { Pill(it, Color(0xCC111827), Color.White) }
                all.maxOfOrNull { it.quality }?.takeIf { it > 0 }?.let { Pill(AddonClient.qualityLabel(it), TvoColors.Blue, Color.White) }
                if (all.any { langOf(it) == "VF" || langOf(it) == "MULTI" }) Pill("VF", Color(0xCC111827), Color.White)
                if (allLang.any { langOf(it) == "VOSTFR" }) Pill("VOSTFR", Color(0xCC111827), Color.White)
            }
            if (video?.season != null) Text("Saison ${video.season} · Épisode ${video.episode}", fontSize = 15.sp, color = TvoColors.Cyan)
            if (video != null && video.title.isNotBlank()) Text(video.title, fontSize = 15.sp, color = TvoColors.Muted, maxLines = 2)
            Text("Appui long sur une source pour la signaler si elle ne marche pas", Modifier.padding(top = 14.dp), fontSize = 12.sp, color = TvoColors.Muted)
        }
        Column(Modifier.fillMaxSize().padding(top = 48.dp, end = 48.dp)) {
            Text("Sources de lecture", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
            Text("Choisissez la meilleure source disponible", fontSize = 15.sp, color = TvoColors.Muted)
            val pendingNames = if (done < total) Tvo.client.streamAddons(addons, type, videoId).filter { it.url !in responded }.map { it.manifest.name } else emptyList()
            val status = when {
                total == 0 -> "Aucun add-on de sources installé."
                done < total -> "Recherche en cours… ($done/$total add-ons)" +
                    (if (all.isNotEmpty()) " · d'autres sources peuvent encore arriver" else if (hiddenLang > 0) " · pas encore de version française" else "") +
                    (if (pendingNames.isNotEmpty()) " · en cours : " + pendingNames.take(3).joinToString(", ") + (if (pendingNames.size > 3) "…" else "") else "")
                else -> "${all.size} source(s) utilisable(s)" + (if (locked.isNotEmpty()) " · ${locked.size} bloquée(s) 🔒" else "") + if (torrents > 0) " · $torrents torrent(s) non pris en charge" else ""
            }
            Text(status + (if (qprefV.v != "all") " · qualité : " + (mapOf("4k" to "4K", "1080" to "1080p", "720" to "720p et moins")[qprefV.v] ?: "") + (if (qFallback) " (aucune source, toutes affichées)" else "") else ""), Modifier.padding(top = 4.dp, bottom = 4.dp), fontSize = 14.sp, color = if (total > 0 && done < total) TvoColors.Cyan else TvoColors.Muted)
            // Barre d'avancement de la recherche : visible tant que des add-ons n'ont pas répondu
            if (total > 0 && done < total) Box(Modifier.padding(bottom = 8.dp).width(320.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0x33FFFFFF))) {
                Box(Modifier.fillMaxWidth(done.toFloat() / total).height(4.dp).background(TvoColors.Cyan))
            }
            if (starting) Text("Préparation de la lecture…", fontSize = 16.sp, color = TvoColors.Cyan)
            if (all.isNotEmpty()) {
                val pending = tests.values.count { it.ms < 0 }
                if (pending > 0) Text("Test des liens… ($pending en cours)", fontSize = 13.sp, color = TvoColors.Cyan, modifier = Modifier.padding(bottom = 8.dp))
                Row(Modifier.padding(bottom = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    val b0 = all.first()
                    TvoButton("Lecture rapide · ${AddonClient.qualityLabel(b0.quality)}${langOf(b0).let { if (it.isNotEmpty()) " $it" else "" }}", { start(b0) },
                        Modifier.focusRequester(firstFr), androidx.compose.material.icons.Icons.Default.PlayArrow, primary = true)
                    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        item { Chip("Toutes", kindF == "all", { kindF = "all" }) }
                        item { Chip("Streaming", kindF == "stream", { kindF = "stream" }) }
                        item { Chip("Lien externe", kindF == "ext", { kindF = "ext" }) }
                        item { Chip("Tout (${all.size})", qFilter == null, { qFilter = null }) }
                        listOf(4, 3, 2, 1, 0).forEach { q -> val n = all.count { it.quality == q }
                            if (n > 0) item { Chip("${if (q == 0) "Autres" else AddonClient.qualityLabel(q)} ($n)", qFilter == q, { qFilter = q }) } }
                    }
                }
            }
            if (playable.isEmpty() && (done >= total) && hiddenLang > 0) {
                Text("Pas encore en français : aucune version VF ou VFQ pour le moment.", fontSize = 16.sp, color = TvoColors.Text, modifier = Modifier.width(560.dp).padding(bottom = 10.dp))
            }
            if (playable.isEmpty() && (done >= total) && hiddenLang == 0) {
                Text(
                    if (total == 0) "Ajoute un add-on qui fournit des vidéos dans Réglages > Add-ons (comme dans Nuvio ou Stremio)."
                    else if (locked.isNotEmpty()) "Toutes les sources trouvées sont bloquées 🔒 : elles demandent un service payant ou ne répondent pas. Essaie un autre add-on."
                    else "Aucune source lisible pour ce titre. Essaie un autre add-on.",
                    fontSize = 16.sp, color = TvoColors.Text, modifier = Modifier.width(560.dp),
                )
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 40.dp)) {
                if (playable.isNotEmpty() && qFilter == null) item(key = "besthead") { BestHeader() }
                fun badgeOf(s: StreamItem): String { val r = s.url?.let { tests[it] }
                    return when { s.url == null -> "Lien externe"; Tvo.store.isWrong(videoId, s.url) -> "⚠ Signalée : pas le bon contenu"; r == null || r.ms < 0 -> "Test…"
                        r.ms < 1000 -> "⚡ ${r.ms} ms"; else -> "⚡ ${"%.1f".format(r.ms / 1000.0)} s" } }
                // Meilleure source en tête, puis : Version française (VF, MULTI) › VOSTFR › Autres langues, rangées par add-on (logo + nom)
                playable.firstOrNull()?.let { b -> item(key = "best|${b.url}") {
                    StreamRow(b, badgeOf(b), langOf(b), qFilter == null, Modifier, onLongClick = { if (b.url != null) reportFor = b }) { start(b) } } }
                val sections = listOf(Triple("fr", "Version française", "VF, VFQ et MULTI · français vérifié à la lecture"), Triple("unk", "Langue non précisée", "souvent en français · le lecteur choisit le français tout seul"), Triple("vost", "VOSTFR", "VO sous-titrée en français"), Triple("vo", "Autres langues", "Version originale ou langue non précisée"))
                sections.forEach { (key, title, sub) ->
                    val l = playable.drop(1).filter { x -> val lg = langOf(x); when (key) { "fr" -> lg == "VF" || lg == "MULTI" || lg == "VFQ"; "unk" -> lg.isEmpty(); "vost" -> lg == "VOSTFR"; else -> lg.isNotEmpty() && lg != "VF" && lg != "VFQ" && lg != "MULTI" && lg != "VOSTFR" } }
                    if (l.isEmpty()) return@forEach
                    item(key = "sec|$key") {
                        Row(Modifier.padding(top = 14.dp, bottom = 2.dp), verticalAlignment = Alignment.Bottom) {
                            Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
                            Text("  ${l.size} lien${if (l.size > 1) "s" else ""} · $sub", fontSize = 14.sp, color = TvoColors.Muted)
                        }
                    }
                    l.groupBy { it.addonName }.forEach { (addon, xs) ->
                        item(key = "addon|$key|$addon") { AddonHeader(addon, xs.size) }
                        itemsIndexed(xs, key = { i, x -> "$key|${x.addonName}|${x.url ?: x.externalUrl}|$i" }) { _, x ->
                            StreamRow(x, badgeOf(x), langOf(x), false, Modifier, onLongClick = { if (x.url != null) reportFor = x }) { start(x) }
                        }
                    }
                }
                if (hiddenLang > 0 || (showOther && hasFrench)) item(key = "otherlang") {
                    Chip(if (showOther) "Masquer les autres langues" else "Afficher les autres langues ($hiddenLang) · VOSTFR, VO", showOther, { showOther = !showOther })
                }
                if (locked.isNotEmpty()) item(key = "lockhead") {
                    Chip(if (showLocked) "🔒 Masquer les sources bloquées (${locked.size})" else "🔒 Sources bloquées (${locked.size}) · voir pourquoi", showLocked, { showLocked = !showLocked })
                }
                if (showLocked) itemsIndexed(locked, key = { i, s -> "L|${s.addonName}|${s.url}|$i" }) { _, s ->
                    StreamRow(s, "🔒 " + (lockOf(s) ?: "Indisponible"), langOf(s), false, Modifier, locked = true) {
                        android.widget.Toast.makeText(ctx, "Source bloquée : ${lockOf(s)}", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
    reportFor?.let { rs ->
        androidx.compose.ui.window.Dialog(onDismissRequest = { reportFor = null }) {
            Column(Modifier.width(480.dp).clip(SquircleShape(16.dp)).background(TvoColors.Surface).padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Signaler cette source ?", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text(rs.name.replace("\n", " "), fontSize = 14.sp, color = Color(0xCCFFFFFF), maxLines = 2)
                Text("Elle disparaît de la liste (sur la télé et le téléphone) jusqu'à sa mise à jour.", fontSize = 14.sp, color = Color(0xCCFFFFFF))
                val fr = remember { FocusRequester() }
                LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
                TvoButton("Signaler", { rs.url?.let { Tvo.store.reportSource(it) }
                    android.widget.Toast.makeText(ctx, "Source signalée : retirée de la liste", android.widget.Toast.LENGTH_SHORT).show(); reportFor = null },
                    Modifier.focusRequester(fr).fillMaxWidth(), primary = true, wide = true)
                TvoButton("Annuler", { reportFor = null }, Modifier.fillMaxWidth(), wide = true)
            }
        }
    }
    LaunchedEffect(all.isNotEmpty()) {
        if (all.isNotEmpty() && !focusedOnce) { focusedOnce = true; delay(60); runCatching { firstFr.requestFocus() } }
    }
}

suspend fun play(ctx: Context, meta: MetaDetail, s: StreamItem, videoId: String, addons: List<app.tvo.tv.data.Addon>) {
    val store = Tvo.store
    val p = meta.preview
    if (s.url == null && s.externalUrl != null) {
        openExternal(ctx, Uri.parse(s.externalUrl), null)
        return
    }
    val url = s.url ?: return
    store.saveLastStream(videoId, s)
    val video = meta.videos.firstOrNull { it.id == videoId }
    val prog = store.progress.value.firstOrNull { it.videoId == videoId }
    val start = if (prog != null && !prog.finished && prog.fraction > 0.02f) prog.position else 0L
    if (store.externalPlayer.value) {
        openExternal(ctx, Uri.parse(url), if (video?.season != null) "${p.name} S${video.season}E${video.episode}" else p.name)
        return
    }
    val extraSubs = runCatching { Tvo.client.subtitles(addons, p.type, videoId) }.getOrDefault(emptyList())
    val req = PlayRequest(
        profileId = store.currentProfile.value?.id ?: "default",
        url = url,
        headers = s.headers,
        subtitles = Tvo.client.mergeSubtitles(listOf(s.subtitles, extraSubs)).take(20),
        title = p.name,
        subtitle = video?.let { if (it.season != null) "S${it.season} : É${it.episode} · ${it.title}" else null },
        metaId = p.id,
        type = p.type,
        videoId = videoId,
        poster = p.poster,
        background = p.background,
        season = video?.season,
        episode = video?.episode,
        episodeTitle = video?.title,
        startPosition = start,
        bingeGroup = s.bingeGroup,
        addonName = s.addonName,
    )
    PlayerActivity.start(ctx, req)
}

/** Reprise rapide : relance directement la dernière source utilisée (pas de nouvelle recherche). Sinon, écran des sources. */
fun resumeFast(ctx: Context, scope: kotlinx.coroutines.CoroutineScope, nav: Nav, type: String, metaId: String, videoId: String) {
    val ls = Tvo.store.lastStream(videoId) ?: return nav.openStreams(type, metaId, videoId)
    scope.launch {
        val addons = Tvo.store.allowed(Tvo.store.addons.value)
        val m = Tvo.client.metaCache["$type/$metaId"] ?: runCatching { Tvo.client.meta(addons, type, metaId) }.getOrNull()
        if (m == null) { nav.openStreams(type, metaId, videoId); return@launch }
        play(ctx, m, StreamItem(ls.addon, ls.name, "", ls.url, null, null, ls.headers, emptyList(), ls.bingeGroup, 0), videoId, addons)
    }
}

fun openExternal(ctx: Context, uri: Uri, title: String?) {
    val i = Intent(Intent.ACTION_VIEW).apply {
        if (uri.scheme?.startsWith("http") == true && uri.host?.contains("youtube") != true) setDataAndType(uri, "video/*") else data = uri
        if (title != null) putExtra("title", title)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try { ctx.startActivity(Intent.createChooser(i, "Ouvrir avec").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    catch (e: ActivityNotFoundException) { Toast.makeText(ctx, "Aucune appli ne peut ouvrir cette vidéo.", Toast.LENGTH_LONG).show() }
}

/** Couronne bleue + « Meilleure source » (même en-tête que sur le téléphone) */
@Composable
private fun BestHeader() {
    Row(Modifier.padding(top = 2.dp, bottom = 2.dp).clip(RoundedCornerShape(50)).background(TvoColors.Blue).padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.Canvas(Modifier.width(24.dp).height(24.dp)) {
            val w = size.width; val h = size.height
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(w * .12f, h * .30f); lineTo(w * .31f, h * .47f); lineTo(w * .5f, h * .17f); lineTo(w * .69f, h * .47f)
                lineTo(w * .88f, h * .30f); lineTo(w * .79f, h * .75f); lineTo(w * .21f, h * .75f); close()
                addRect(androidx.compose.ui.geometry.Rect(w * .21f, h * .83f, w * .79f, h * .91f))
            }
            drawPath(path, Color.White)
        }
        Spacer(Modifier.width(10.dp))
        Text("Meilleure source", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
    }
}

private fun sizeOf(s: StreamItem): String {
    val m = Regex("""(\d+(?:[.,]\d+)?)\s?(GB|Go|MB|Mo)\b""", RegexOption.IGNORE_CASE).find(s.name + " " + s.title) ?: return ""
    return m.groupValues[1].replace(",", ".") + " " + (if (m.groupValues[2].startsWith("G", true)) "Go" else "Mo")
}

/** Image et son : Dolby Vision / HDR, codec, Atmos / TrueHD / 5.1 (comme sur le téléphone). */
private fun techOf(s: StreamItem): List<String> {
    val t = s.name + " " + s.title; val o = mutableListOf<String>()
    if (Regex("dolby vision|\\bdv\\b", RegexOption.IGNORE_CASE).containsMatchIn(t)) o += "Dolby Vision" else if (t.contains("hdr", true)) o += "HDR"
    if (Regex("hevc|x265|h\\.?265", RegexOption.IGNORE_CASE).containsMatchIn(t)) o += "HEVC" else if (Regex("x264|h\\.?264|avc", RegexOption.IGNORE_CASE).containsMatchIn(t)) o += "H.264"
    if (t.contains("atmos", true)) o += "Atmos" else if (Regex("\\b(dts-?hd|truehd)\\b", RegexOption.IGNORE_CASE).containsMatchIn(t)) o += (if (t.contains("truehd", true)) "TrueHD" else "DTS-HD")
    else if (Regex("5\\.1|ddp|eac3", RegexOption.IGNORE_CASE).containsMatchIn(t)) o += "5.1"
    return o
}

private fun detailOf(s: StreamItem): String {
    val t = s.name + " " + s.title; val tags = mutableListOf<String>()
    if (Regex("hevc|x265|h\\.?265", RegexOption.IGNORE_CASE).containsMatchIn(t)) tags += "HEVC" else if (Regex("x264|h\\.?264|avc", RegexOption.IGNORE_CASE).containsMatchIn(t)) tags += "H.264"
    if (Regex("dolby vision|\\bdv\\b", RegexOption.IGNORE_CASE).containsMatchIn(t)) tags += "Dolby Vision" else if (t.contains("hdr", true)) tags += "HDR"
    if (t.contains("atmos", true)) tags += "Atmos" else if (t.contains("5.1")) tags += "5.1"
    val line = s.title.lines().map { it.trim() }.firstOrNull { it.isNotEmpty() && !it.equals(s.name.trim(), true) }?.take(90) ?: ""
    return listOf(line, tags.joinToString(" · ")).filter { it.isNotEmpty() }.joinToString("  |  ")
}

@Composable
private fun Pill(text: String, bg: Color, fg: Color) {
    Box(Modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 12.dp, vertical = 4.dp)) {
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = fg, maxLines = 1)
    }
}

/** Langue d'une source : VF (français seul), MULTI (plusieurs langues dont le français), VOSTFR ou "" (autre / inconnue).
 *  Même règle que sur le téléphone ; VOSTFR est testé en premier (il contient « fr »). */
fun srcLang(s: StreamItem): String {
    // Le modèle StreamItem expose actuellement le nom et le titre de la source.
    val raw = "${s.name} ${s.title}"
    val t = java.text.Normalizer.normalize(raw, java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "").lowercase()
    // Une mention de sous-titres ne prouve jamais la présence d'une piste audio française.
    if (Regex("vostfr|vost-fr|sub\\s?french|subfrench|\\bstfr\\b|french subtitles?|subtitles? in french|sous[- ]titres? francais").containsMatchIn(t)) return "VOSTFR"
    val fr = Regex("\\b(vff|vfq|vfi|vf2|vf|true[ ._-]?french|french|fre|fra|francais|francaise|francophone|fr)\\b|\\bfr[-_](fr|ca|be|ch)\\b|🇫🇷|[\\[(|]\\s*fr\\s*[\\])|]").containsMatchIn(t)
    val multi = Regex("\\bmulti\\b|multi-?audio|dual[ .-]?audio").containsMatchIn(t)
    // MULTI reste candidat même si l'add-on ne décrit pas ses pistes : le lecteur vérifiera le flux réel.
    if (multi || (fr && Regex("🇬🇧|🇺🇸|\\b(eng|english)\\b").containsMatchIn(t))) return "MULTI"
    if (fr && Regex("vfq|\\bfr[-_]ca\\b|quebec|quebecois|canad").containsMatchIn(t)) return "VFQ"
    return if (fr) "VF" else ""
}
/** Sur la télé, le lecteur choisit seul la piste française d'un fichier MULTI : VF et MULTI se valent. */
fun langRank(l: String): Int = when (l) { "VF", "MULTI" -> 3; "VFQ" -> 2; "VOSTFR" -> 1; else -> 0 }

@Composable
private fun AddonHeader(name: String, count: Int) {
    val logo = remember(name) { Tvo.store.addons.value.firstOrNull { it.manifest.name == name }?.manifest?.logo }
    Row(Modifier.padding(top = 8.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(30.dp).height(30.dp).clip(SquircleShape(8.dp)).background(TvoColors.Surface2), contentAlignment = Alignment.Center) {
            Text(name.take(2).uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TvoColors.Muted)
            if (logo != null) AsyncImage(logo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Text(name, Modifier.padding(start = 10.dp), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TvoColors.Text, maxLines = 1)
        Text("  · $count lien${if (count > 1) "s" else ""}", fontSize = 13.sp, color = TvoColors.Muted)
    }
}

/** Infos lues dans la description de la source : débit, pairs, groupe de release, audio (une seule ligne discrète). */
private fun metaOf(s: StreamItem): String {
    val t = s.title; val o = ArrayList<String>()
    Regex("(\\d+(?:[.,]\\d+)?)\\s*Mb/s", RegexOption.IGNORE_CASE).find(t)?.let { o.add(it.groupValues[1].replace(",", ".") + " Mb/s") }
    Regex("\\x{1F465}\\s*(\\d+)").find(t)?.let { o.add(it.groupValues[1] + " pairs") }
    Regex("\\x{1F3F7}\\x{FE0F}?\\s*([^\\n·|]+)").find(t)?.let { g -> g.groupValues[1].trim().takeIf { it.isNotEmpty() }?.let { o.add(it) } }
    Regex("\\x{1F50A}\\s*([^\\n]+)").find(t)?.let { a ->
        val x = a.groupValues[1].replace(Regex("[\\x{1F1E6}-\\x{1F1FF}\\x{2713}\\x{2714}]"), "").replace(Regex("\\s+"), " ").trim()
        if (x.isNotEmpty()) o.add("Audio " + x.take(40))
    }
    return o.joinToString("  ·  ")
}

@Composable
private fun StreamRow(s: StreamItem, badge: String, lang: String, best: Boolean, modifier: Modifier, locked: Boolean = false, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    val shape = SquircleShape(20.dp)
    val idle = if (best) TvoColors.Blue else TvoColors.Blue.copy(alpha = 0.28f)
    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.fillMaxWidth().then(if (locked) Modifier.alpha(0.55f) else Modifier),
        shape = ClickableSurfaceDefaults.shape(shape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(if (best) 2.dp else 1.dp, idle), shape = shape),
            focusedBorder = Border(BorderStroke(3.dp, Color.White), shape = shape)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = androidx.compose.ui.graphics.lerp(TvoColors.Surface, TvoColors.Blue, if (best) 0.14f else 0.07f), contentColor = TvoColors.Text,
            focusedContainerColor = androidx.compose.ui.graphics.lerp(TvoColors.Surface, TvoColors.Blue, 0.24f), focusedContentColor = Color.White,
        ),
    ) {
        Row(Modifier.padding(start = 14.dp, end = 16.dp, top = if (best) 16.dp else 12.dp, bottom = if (best) 16.dp else 12.dp), verticalAlignment = Alignment.CenterVertically) {
            // Pastille de qualité (4K or, 1080p bleu, 720p vert) avec le poids du fichier
            val q = s.quality
            val qBg = when (q) { 4 -> listOf(Color(0xFFF5B301), Color(0xFFFF7A00)); 3 -> listOf(Color(0xFF3D7CFF), Color(0xFF6A5CFF)); 2 -> listOf(Color(0xFF1F6F43), Color(0xFF1B5E3A)); else -> listOf(TvoColors.Surface2, TvoColors.Surface2) }
            val qFg = if (q == 4) Color(0xFF1A1100) else Color.White
            Column(Modifier.width(if (best) 92.dp else 80.dp).height(if (best) 76.dp else 66.dp).clip(SquircleShape(14.dp))
                .background(androidx.compose.ui.graphics.Brush.linearGradient(qBg)), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (q > 0) AddonClient.qualityLabel(q) else "SD", fontSize = if (best) 22.sp else 19.sp, fontWeight = FontWeight.Black, color = qFg)
                sizeOf(s).takeIf { it.isNotEmpty() }?.let { Text(it, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = qFg.copy(alpha = 0.75f)) }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                val file = s.title.lines().map { it.trim() }.firstOrNull { it.isNotEmpty() && !it.equals(s.name.trim(), true) } ?: s.name.replace("\n", " ")
                Text(file.replace(Regex("(?<=\\w)[._](?=\\w)"), " "), fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    val chip = Color(0x22FFFFFF); val chipTx = Color(0xFFE6EEFF)
                    if (lang.isNotEmpty()) Pill(lang, when (lang) { "VF" -> Color(0xFF2563EB); "VFQ" -> Color(0xFF0891B2); "MULTI" -> Color(0xFF7C3AED); else -> Color(0xFFB45309) }, Color.White)
                    techOf(s).forEach { Pill(it, chip, chipTx) }
                    val bc = when { badge.startsWith("🔒") -> Color(0xFFF87171); badge.startsWith("⚡") -> Color(0xFF4ADE80); else -> chipTx }
                    Pill(badge, chip, bc)
                    if (best) Text(s.addonName, fontSize = 13.sp, maxLines = 1, color = androidx.tv.material3.LocalContentColor.current.copy(alpha = 0.6f))
                }
                metaOf(s).takeIf { it.isNotEmpty() }?.let { Text(it, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = androidx.tv.material3.LocalContentColor.current.copy(alpha = 0.62f)) }
            }
            Spacer(Modifier.width(16.dp))
            Box(Modifier.width(56.dp).height(56.dp).clip(RoundedCornerShape(50))
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF3D9BFF), TvoColors.Blue))), contentAlignment = Alignment.Center) {
                androidx.tv.material3.Icon(androidx.compose.material.icons.Icons.Default.PlayArrow, null, Modifier.width(30.dp).height(30.dp), tint = Color.White)
            }
            if (onLongClick != null) { Spacer(Modifier.width(8.dp)); Text("⚑", fontSize = 15.sp, color = Color(0x99FF9A8A)) } // appui long : signaler
        }
    }
}
