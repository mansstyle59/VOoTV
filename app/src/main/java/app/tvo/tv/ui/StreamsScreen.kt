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
import androidx.compose.ui.focus.onFocusChanged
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

// Compilées une seule fois (le tri des sources les utilisait à chaque comparaison)
private val THREE_D = Regex("(^|[^a-z0-9])(3d|h-?sbs|half[ ._-]?sbs|f-?sbs|sbs|h-?ou|half[ ._-]?ou|over[ ._-]?under|anaglyph)([^a-z0-9]|$)", RegexOption.IGNORE_CASE)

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
    val altFr = remember { FocusRequester() }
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
                    val req = okhttp3.Request.Builder().url(u).head().apply { st.headers.forEach { (k, v) -> header(k, v) } }.build()
                    val res = runCatching { testHttp.newCall(req).execute().use { r ->
                        val ct = r.header("Content-Type").orEmpty().lowercase()
                        val len = r.header("Content-Length")?.toLongOrNull() ?: -1L
                        val ok = r.isSuccessful || r.code == 405 || r.code == 206
                        val hls = ".m3u8" in u || "mpegurl" in ct
                        val lock = when {
                            !ok -> "Hors ligne"
                            ct.startsWith("text/html") || "json" in ct -> "Demande un service payant"
                            !hls && len in 1..60_000_000L -> "Vidéo d'attente (service payant requis)"
                            else -> null
                        }
                        T(ok && lock == null, System.currentTimeMillis() - t0, lock)
                    } }.getOrDefault(T(false, 0, "Hors ligne"))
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
        val threeD = THREE_D.containsMatchIn("${s.name} ${s.title}")
        return alive * 100_000_000L - (if (threeD) 150_000_000L else 0L) + langRank(langOf(s)) * 1_000_000L + s.quality * 100_000L - (if (r != null && r.ok) r.ms.coerceAtMost(99_999) else 50_000) }
    var qFilter by remember(videoId) { mutableStateOf<Int?>(null) }
    var showLocked by remember(videoId) { mutableStateOf(false) }
    var showOther by remember(videoId) { mutableStateOf(false) } // MULTI reste visible ; le lecteur vérifie ensuite les pistes audio
    var reportFor by remember { mutableStateOf<StreamItem?>(null) }
    val badMap by Tvo.store.badSources.collectAsState()
    val verifiedAudio by Tvo.store.verifiedAudio.collectAsState()
    val qprefV by Tvo.store.qpref.collectAsState()
    val usableAll = streams.filter { it.playable && !Tvo.store.isBad(it.url) }
        .map { it to score(it) }.sortedByDescending { it.second }.map { it.first } // note calculée une seule fois par source
    val qOk = usableAll.filter { Tvo.store.qpass(it.quality) }
    val qFallback = qprefV.v != "all" && qOk.isEmpty() && usableAll.isNotEmpty()
    val sorted = if (qFallback) usableAll else qOk
    val allLang = sorted.filter { lockOf(it) == null }
    val all = if (showOther) allLang else allLang.filter { val l = langOf(it); l == "VF" || l == "MULTI" || l == "VFQ" }
    val hiddenLang = allLang.size - all.size
    val locked = sorted.filter { lockOf(it) != null }
    val playable = all.filter { qFilter == null || it.quality == qFilter }
    val torrents = streams.count { !it.playable }
    fun start(s: StreamItem) {
        if (starting) return
        val m = meta ?: return
        starting = true
        scope.launch { play(ctx, m, s, videoId, addons); starting = false }
    }

    Box(Modifier.fillMaxSize()) {
    // Fond : l'image du film (réduite pour ménager la mémoire), assombrie pour que la liste reste lisible
    meta?.preview?.let { pv -> (pv.background ?: pv.poster)?.let { bg ->
        AsyncImage(
            coil.request.ImageRequest.Builder(ctx).data(bg).size(960, 540).crossfade(false).build(), null,
            Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    } }
    Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xF205070C), Color(0xD905070C), Color(0xBF05070C)))))
    Row(Modifier.fillMaxSize()) {
        Column(Modifier.width(300.dp).padding(start = 48.dp, top = 40.dp, end = 24.dp)) {
            val p = meta?.preview
            AsyncImage(p?.poster, p?.name, Modifier.width(172.dp).aspectRatio(2f / 3f).clip(SquircleShape(14.dp)).background(TvoColors.Surface), contentScale = ContentScale.Crop)
            Text(p?.name ?: "", Modifier.padding(top = 14.dp), fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (video?.season != null) Text("Saison ${video.season} · Épisode ${video.episode}", Modifier.padding(top = 2.dp), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TvoColors.Cyan)
            if (video != null && video.title.isNotBlank()) Text(video.title, fontSize = 14.sp, color = TvoColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val facts = listOfNotNull(p?.releaseInfo?.takeIf { it.isNotBlank() }, meta?.runtime?.takeIf { it.isNotBlank() }, p?.imdbRating?.takeIf { it.isNotBlank() }?.let { "★ $it" }).joinToString("  ·  ")
            if (facts.isNotEmpty()) Text(facts, Modifier.padding(top = 4.dp), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TvoColors.Text.copy(alpha = 0.85f), maxLines = 1)
            p?.genres?.take(3)?.joinToString(", ") { genreLabel(it) }?.takeIf { it.isNotBlank() }?.let { Text(it, Modifier.padding(top = 2.dp), fontSize = 13.sp, color = TvoColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            val story = (video?.overview?.takeIf { it.isNotBlank() } ?: p?.description).orEmpty()
            if (story.isNotBlank()) Text(story, Modifier.padding(top = 8.dp), fontSize = 13.sp, lineHeight = 18.sp, color = TvoColors.Muted, maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
        Column(Modifier.fillMaxSize().padding(top = 40.dp, end = 48.dp)) {
            Text("Sources", fontSize = 28.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
            val pendingNames = if (done < total) Tvo.client.streamAddons(addons, type, videoId).filter { it.url !in responded }.map { it.manifest.name } else emptyList()
            val status = when {
                total == 0 -> "Aucun add-on de sources installé."
                done < total -> "Recherche en cours… ($done/$total add-ons)" +
                    (if (all.isNotEmpty()) " · d'autres sources peuvent encore arriver" else if (hiddenLang > 0) " · pas encore de version française" else "") +
                    (if (pendingNames.isNotEmpty()) " · en cours : " + pendingNames.take(3).joinToString(", ") + (if (pendingNames.size > 3) "…" else "") else "")
                else -> "${all.size} source${if (all.size > 1) "s" else ""} prête${if (all.size > 1) "s" else ""} à lire" + (if (locked.isNotEmpty()) " · ${locked.size} indisponible${if (locked.size > 1) "s" else ""}" else "") + (if (torrents > 0) " · $torrents torrent${if (torrents > 1) "s" else ""} non pris en charge" else "") + "  ·  appui long : signaler une source"
            }
            Text(status + (if (qprefV.v != "all") " · qualité : " + (mapOf("1080" to "1080p", "720" to "720p et moins")[qprefV.v] ?: "") + (if (qFallback) " (aucune source, toutes affichées)" else "") else ""), Modifier.padding(top = 4.dp, bottom = 4.dp), fontSize = 14.sp, color = if (total > 0 && done < total) TvoColors.Cyan else TvoColors.Muted)
            // Barre d'avancement de la recherche : visible tant que des add-ons n'ont pas répondu
            if (total > 0 && done < total) Box(Modifier.padding(bottom = 8.dp).width(320.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0x33FFFFFF))) {
                Box(Modifier.fillMaxWidth(done.toFloat() / total).height(4.dp).background(TvoColors.Cyan))
            }
            if (starting) Text("Préparation de la lecture…", fontSize = 16.sp, color = TvoColors.Cyan)
            if (all.isNotEmpty()) {
                val pending = tests.values.count { it.ms < 0 }
                if (pending > 0) Text("Test des liens… ($pending en cours)", fontSize = 13.sp, color = TvoColors.Cyan, modifier = Modifier.padding(bottom = 8.dp))
                Row(Modifier.padding(top = 8.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    val b0 = all.first()
                    TvoButton("Regarder en ${if (b0.quality > 0) AddonClient.qualityLabel(b0.quality) else langOf(b0).ifEmpty { "direct" }}", { start(b0) },
                        Modifier.focusRequester(firstFr), androidx.compose.material.icons.Icons.Default.PlayArrow, primary = true)
                    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)) {
                        item { Chip("Tout (${all.size})", qFilter == null, { qFilter = null }) }
                        listOf(3, 2, 1, 0).forEach { q -> val n = all.count { it.quality == q }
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
                    else if (Tvo.client.hadUhd(type, videoId)) "Ce titre n'existe qu'en 4K pour le moment, et TVO ne lit pas la 4K. Reviens plus tard : la version 1080p arrive souvent ensuite."
                    else "Aucune source lisible pour ce titre. Essaie un autre add-on.",
                    fontSize = 16.sp, color = TvoColors.Text, modifier = Modifier.width(560.dp),
                )
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 40.dp)) {
                if (playable.isNotEmpty()) item(key = "besthead") { SectionHead("Meilleure source", "via ${playable.first().addonName} · choisie pour sa langue, sa qualité et sa rapidité") }
                fun badgeOf(s: StreamItem): String { val r = s.url?.let { tests[it] }
                    return when { s.url == null -> "Lien externe"; r == null || r.ms < 0 -> "Test…"; r.ms < 500 -> "Très rapide"; r.ms < 1500 -> "Rapide"; else -> "Lente" } }
                // Meilleure source en tête, puis : Version française (VF, MULTI) › VOSTFR › Autres langues, rangées par add-on (logo + nom)
                playable.firstOrNull()?.let { b -> item(key = "best|${b.url}") {
                    StreamRow(b, badgeOf(b), langOf(b), qFilter == null, Modifier, onLongClick = { if (b.url != null) reportFor = b }) { start(b) } } }
                val sections = listOf(Triple("fr", "Version française", "VF, VFQ et MULTI"), Triple("vost", "VOSTFR", "VO sous-titrée en français"), Triple("vo", "Autres langues", "Version originale ou langue non précisée"))
                sections.forEach { (key, title, sub) ->
                    val l = playable.drop(1).filter { x -> val lg = langOf(x); when (key) { "fr" -> lg == "VF" || lg == "MULTI" || lg == "VFQ"; "vost" -> lg == "VOSTFR"; else -> lg.isEmpty() || lg == "VO" } }
                    if (l.isEmpty()) return@forEach
                    item(key = "sec|$key") {
                        SectionHead(title, "${l.size} lien${if (l.size > 1) "s" else ""} · $sub")
                    }
                    l.groupBy { it.addonName }.forEach { (addon, xs) ->
                        item(key = "addon|$key|$addon") { AddonHeader(addon, xs.size) }
                        itemsIndexed(xs, key = { i, x -> "$key|${x.addonName}|${x.url ?: x.externalUrl}|$i" }) { _, x ->
                            StreamRow(x, badgeOf(x), langOf(x), false, Modifier, onLongClick = { if (x.url != null) reportFor = x }) { start(x) }
                        }
                    }
                }
                if (hiddenLang > 0 || showOther) item(key = "otherlang") {
                    Chip(if (showOther) "Masquer les autres langues" else "Afficher les autres langues ($hiddenLang) · VOSTFR, VO", showOther, { showOther = !showOther }, Modifier.focusRequester(altFr))
                }
                if (locked.isNotEmpty()) item(key = "lockhead") {
                    Chip(if (showLocked) "Masquer les sources indisponibles (${locked.size})" else "Sources indisponibles (${locked.size}) · voir pourquoi", showLocked, { showLocked = !showLocked })
                }
                if (showLocked) itemsIndexed(locked, key = { i, s -> "L|${s.addonName}|${s.url}|$i" }) { _, s ->
                    StreamRow(s, lockOf(s) ?: "Indisponible", langOf(s), false, Modifier, locked = true) {
                        android.widget.Toast.makeText(ctx, "Source bloquée : ${lockOf(s)}", android.widget.Toast.LENGTH_SHORT).show()
                    }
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
    // Rien en français : la télécommande arrive directement sur « Afficher les autres langues » (avant, rien n'était sélectionné)
    LaunchedEffect(done >= total && all.isEmpty() && hiddenLang > 0) {
        if (done >= total && all.isEmpty() && hiddenLang > 0) { delay(80); runCatching { altFr.requestFocus() } }
    }
    LaunchedEffect(all.isNotEmpty()) {
        if (all.isNotEmpty() && !focusedOnce) { focusedOnce = true; delay(60); runCatching { firstFr.requestFocus() } }
    }
}

suspend fun play(ctx: Context, meta: MetaDetail, s: StreamItem, videoId: String, addons: List<app.tvo.tv.data.Addon>, auto: Boolean = false) {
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
        sourceName = s.name + s.title,
        auto = auto,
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
        play(ctx, m, StreamItem(ls.addon, ls.name, "", ls.url, null, null, ls.headers, emptyList(), ls.bingeGroup, 0), videoId, addons, auto = true)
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
private fun Pill(text: String, bg: Color, fg: Color) {
    Box(Modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 10.dp, vertical = 3.dp)) {
        Text(text, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold, color = fg, maxLines = 1)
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

/** Titre d'un groupe de sources, avec une explication courte sur la même ligne. */
@Composable
private fun SectionHead(title: String, sub: String) {
    Row(Modifier.padding(top = 10.dp, bottom = 2.dp), verticalAlignment = Alignment.Bottom) {
        Text(title, Modifier.alignByBaseline(), fontSize = 19.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
        Text(sub, Modifier.alignByBaseline().padding(start = 12.dp), fontSize = 13.sp, color = TvoColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Une source sur une ligne : qualité à gauche, ce que contient le fichier au milieu (type, langue, image, son, nom),
 * poids et rapidité à droite. Pas de bouton dans la ligne : la ligne entière se lance avec OK, et « Lire » apparaît quand elle est choisie.
 */
@Composable
internal fun StreamRow(s: StreamItem, badge: String, lang: String, best: Boolean, modifier: Modifier, locked: Boolean = false, plainNote: Boolean = false, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    val shape = SquircleShape(16.dp)
    val info = remember(s) { app.tvo.tv.data.SourceInfo.of(s) }
    var focused by remember { mutableStateOf(false) }
    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }.then(if (locked) Modifier.alpha(0.6f) else Modifier),
        shape = ClickableSurfaceDefaults.shape(shape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.01f),
        border = ClickableSurfaceDefaults.border(
            border = if (best) Border(BorderStroke(1.5.dp, TvoColors.Blue), shape = shape) else Border.None,
            focusedBorder = Border(BorderStroke(3.dp, Color.White), shape = shape)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.White.copy(alpha = if (best) 0.12f else 0.07f), contentColor = TvoColors.Text,
            focusedContainerColor = Color.White.copy(alpha = 0.18f), focusedContentColor = Color.White,
        ),
    ) {
        Row(Modifier.padding(start = 18.dp, end = 18.dp, top = 11.dp, bottom = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(82.dp)) {
                Text(if (s.quality > 0) AddonClient.qualityLabel(s.quality) else "Auto", fontSize = 21.sp, lineHeight = 24.sp, fontWeight = FontWeight.Black, maxLines = 1,
                    color = Color.White)
                Text(when (s.quality) { 3 -> "Full HD"; 2 -> "HD"; 1 -> "Basique"; else -> "Qualité" }, fontSize = 11.sp, lineHeight = 14.sp, color = TvoColors.Muted, maxLines = 1)
            }
            Box(Modifier.width(1.dp).height(46.dp).background(Color.White.copy(alpha = 0.14f)))
            Column(Modifier.weight(1f).padding(start = 18.dp, end = 12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (lang.isNotEmpty()) Pill(when (lang) { "VF" -> "Français"; "VFQ" -> "Québécois"; "MULTI" -> "Multi · français"; else -> lang },
                        when (lang) { "VF" -> Color(0xFF2563EB); "VFQ" -> Color(0xFF0E7490); "MULTI" -> Color(0xFF6D3FE0); else -> Color(0xFF92400E) }, Color.White)
                    Text(info.release.ifEmpty { info.file }, fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val tech = (info.video + info.audio).filter { it.isNotEmpty() }
                if (tech.isNotEmpty()) Text(tech.joinToString("  ·  "), fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, color = TvoColors.Text.copy(alpha = 0.88f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (info.release.isNotEmpty() && info.file.isNotEmpty()) Text(info.file, fontSize = 12.sp, lineHeight = 15.sp, color = TvoColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Column(Modifier.width(if (locked) 190.dp else 128.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                if (focused && !locked) Row(Modifier.clip(RoundedCornerShape(50)).background(Color.White).padding(start = 10.dp, end = 14.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    androidx.tv.material3.Icon(androidx.compose.material.icons.Icons.Default.PlayArrow, null, Modifier.width(18.dp).height(18.dp), tint = Color.Black)
                    Text(if (plainNote && best) "Continuer" else "Lire", Modifier.padding(start = 4.dp), fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold, color = Color.Black, maxLines = 1, softWrap = false)
                } else if (info.size.isNotEmpty()) Text(info.size, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val dot = when (badge) { "Très rapide", "Rapide" -> Color(0xFF4ADE80); "Lente" -> Color(0xFFFBBF24); "Test…", "Lien externe" -> Color(0xFF9CA3AF); else -> Color(0xFFF87171) }
                    if (!plainNote) Box(Modifier.width(7.dp).height(7.dp).clip(RoundedCornerShape(50)).background(dot))
                    Text(if (focused && !locked && info.size.isNotEmpty()) info.size else badge, Modifier.padding(start = 6.dp), fontSize = 12.sp, lineHeight = 15.sp, color = TvoColors.Muted, maxLines = if (locked) 2 else 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
