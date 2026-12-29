package app.tvo.tv.ui

import androidx.tv.material3.ClickableSurfaceDefaults

import androidx.tv.material3.Surface

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxHeight

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import coil.compose.SubcomposeAsyncImageContent
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.activity.compose.BackHandler
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import androidx.tv.material3.Icon
import app.tvo.tv.BuildConfig
import app.tvo.tv.Tvo
import app.tvo.tv.data.Addon
import app.tvo.tv.data.CatalogDef
import app.tvo.tv.data.Defaults
import app.tvo.tv.data.MetaPreview
import app.tvo.tv.data.RemoteInputServer
import app.tvo.tv.data.Updater
import app.tvo.tv.data.category
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ---------------------------------------------------------------- Ma liste

/** « Ajouté aujourd'hui », « Ajouté il y a 3 jours »… */
internal fun addedAgo(t: Long, now: Long = System.currentTimeMillis()): String? {
    if (t <= 0) return null
    val zone = java.time.ZoneId.systemDefault()
    fun day(ms: Long) = java.time.Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
    val d = java.time.temporal.ChronoUnit.DAYS.between(day(t), day(now))
    return when { d <= 0 -> "Ajouté aujourd'hui"; d == 1L -> "Ajouté hier"; d < 30 -> "Ajouté il y a $d jours"; d < 365 -> "Ajouté il y a ${d / 30} mois"; else -> "Ajouté il y a plus d'un an" }
}
private fun leftLabel(p: app.tvo.tv.data.Progress): String {
    if (app.tvo.tv.data.Started.isNext(p)) return (if (p.season != null) "S${p.season} · É${p.episode}  ·  " else "") + "Épisode suivant"
    val m = ((p.duration - p.position) / 60000).coerceAtLeast(1)
    return (if (p.season != null) "S${p.season} · É${p.episode}  ·  reste " else "Reste ") + if (m >= 60) "${m / 60} h ${"%02d".format(m % 60)}" else "$m min"
}

/**
 * Ma liste : titres ajoutés à la main et titres commencés (jusqu'à ce qu'ils soient terminés). Cartes paysage, trois par ligne. Chaque carte dit où on en est (temps restant, vu, date d'ajout).
 * OK ouvre la fiche ; OK maintenu : reprendre, marquer vu, retirer.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun LibrarySection(nav: Nav) {
    val saved by Tvo.store.library.collectAsState()
    val prog by Tvo.store.progress.collectAsState()
    val cont = remember(prog) { Tvo.store.continueWatching(prog) }
    val library = kidsOnlyList(remember(saved, cont) { app.tvo.tv.data.Started.myList(saved, cont) }) { it.toPreview() }
    if (library.isEmpty()) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            androidx.tv.material3.Icon(Icons.Default.Favorite, null, Modifier.size(54.dp), tint = TvoColors.Blue)
            Text("Ta liste est vide", Modifier.padding(top = 16.dp), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Text("Ouvre un film ou une série et appuie sur « Ma liste » pour le retrouver ici.", Modifier.padding(top = 6.dp, bottom = 22.dp), fontSize = 17.sp, color = Color.White.copy(alpha = 0.75f))
            if (Tvo.store.currentProfile.value?.kids != true) TvoButton("Voir les tendances", { nav.openGenre("movie", "cat:trending") }, primary = true)
        }
        return
    }
    // Filtres, puis un bouton de tri (ajout récent ou A → Z)
    var f by rememberSaveable { mutableStateOf("all") }
    var az by rememberSaveable { mutableStateOf(false) }
    val seen = remember(prog) { prog.filter { it.type == "movie" && it.finished }.map { it.metaId }.toSet() }
    // Film ou épisode à reprendre (pas fini)
    val started = remember(library, cont) { library.mapNotNull { x -> app.tvo.tv.data.Started.of(x, cont)?.let { x.id to it } }.toMap() }
    fun match(k: String, x: app.tvo.tv.data.LibraryItem) = when (k) { "movie", "series" -> x.type == k; "todo" -> x.id !in seen && x.id !in started; "seen" -> x.id in seen; "started" -> x.id in started; else -> true }
    fun count(k: String) = library.count { match(k, it) }
    val chips = listOf("all" to "Tout", "started" to "En cours", "todo" to "À voir", "movie" to "Films", "series" to "Séries", "seen" to "Vus")
        .filter { it.first == "all" || count(it.first) > 0 }
    if (chips.none { it.first == f }) f = "all"
    val list = library.filter { match(f, it) }.let { l -> if (az) l.sortedBy { norm(it.name) } else if (f == "started") l.sortedByDescending { started[it.id]?.updatedAt ?: 0 } else l }
    val nm = count("movie"); val ns = count("series"); val nv = count("seen"); val nc = count("started")
    val summary = listOfNotNull(nbTitles(nm, "film", "films"), nbTitles(ns, "série", "séries"), if (nc > 0) "$nc en cours" else null, if (nv > 0) "$nv vu" + (if (nv > 1) "s" else "") else null).joinToString("  •  ")

    val chipFr = remember { FocusRequester() }
    val target = remember { FocusRequester() }
    var at by remember { mutableStateOf(0) } // carte qui reçoit la sélection : la première à l'arrivée, la voisine après un retrait
    var focused by remember { mutableStateOf(0) }
    var pageFocus by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(120)
        repeat(8) { if (FocusMemory.pending) delay(150) }
        delay(60)
        if (!pageFocus) runCatching { target.requestFocus() }
    }
    // Titre retiré : la sélection passe à la carte voisine au lieu de disparaître
    var size by remember { mutableStateOf(library.size) }
    LaunchedEffect(library.size) {
        if (library.size < size && list.isNotEmpty()) { at = focused.coerceAtMost(list.lastIndex); delay(120); runCatching { target.requestFocus() } }
        size = library.size
    }
    Column(Modifier.fillMaxSize().onFocusChanged { pageFocus = it.hasFocus }) {
        Row(Modifier.fillMaxWidth().padding(start = 48.dp, end = 48.dp, top = 8.dp).height(72.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Ma liste", fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                Text(summary, Modifier.padding(top = 2.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.82f), maxLines = 1)
            }
            Text("OK : ouvrir\nOK maintenu : reprendre, retirer…", fontSize = 13.sp, lineHeight = 18.sp, color = Color.White.copy(alpha = 0.7f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
        }
        androidx.compose.foundation.lazy.LazyRow(Modifier.padding(top = 10.dp), contentPadding = PaddingValues(horizontal = 48.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            items(chips.size) { i -> val (k, t) = chips[i]; Chip("$t (${count(k)})", f == k, { f = k; at = 0 }, if (i == 0) Modifier.focusRequester(chipFr) else Modifier, big = true) }
            item { Box(Modifier.padding(horizontal = 6.dp).width(1.dp).height(24.dp).background(Color.White.copy(alpha = 0.25f))) }
            item { Chip(if (az) "Tri : A → Z" else "Tri : récents", false, { az = !az; at = 0 }, big = true) }
        }
        androidx.compose.runtime.key(f, az) {
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.gestures.LocalBringIntoViewSpec provides GridCenterSpec) {
                val gs = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
                val deep by remember { androidx.compose.runtime.derivedStateOf { gs.firstVisibleItemIndex > 5 } }
                BackToTop(deep) { at = 0; gs.scrollToItem(0); androidx.compose.runtime.withFrameNanos { }; androidx.compose.runtime.withFrameNanos { }; runCatching { target.requestFocus() } }
                LazyVerticalGrid(state = gs, columns = GridCells.Fixed(3), modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 48.dp, end = 48.dp, top = 12.dp, bottom = 40.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    itemsIndexed(list, key = { _, it -> it.id }) { i, x ->
                        ListCard(x, started[x.id], x.id in seen, nav, (if (i == at) Modifier.focusRequester(target) else Modifier).onFocusChanged { if (it.hasFocus) focused = i })
                    }
                }
            }
        }
    }
}

@Composable
private fun ListCard(x: app.tvo.tv.data.LibraryItem, p: app.tvo.tv.data.Progress?, seen: Boolean, nav: Nav, modifier: Modifier) {
    val item = remember(x) { x.toPreview() }
    val shape = SquircleShape(14.dp)
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    if (menu) ListMenu(x, p, seen, nav, ctx, scope) { menu = false }
    androidx.tv.material3.Card(
        onClick = { nav.openMeta(item) }, onLongClick = { menu = true },
        modifier = modifier.fillMaxWidth().aspectRatio(16f / 9f).restoreFocus(item),
        shape = androidx.tv.material3.CardDefaults.shape(shape),
        scale = androidx.tv.material3.CardDefaults.scale(focusedScale = 1.03f),
        border = androidx.tv.material3.CardDefaults.border(
            border = androidx.tv.material3.Border(androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)), shape = shape),
            focusedBorder = androidx.tv.material3.Border(androidx.compose.foundation.BorderStroke(3.dp, Color.White), shape = shape)),
        colors = androidx.tv.material3.CardDefaults.colors(containerColor = TvoColors.Surface),
    ) {
        Box(Modifier.fillMaxSize()) {
            FbImage(x.background ?: x.poster, x.id, false, x.name, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color(0xF2000000))))
            if (seen) Text("✓ Vu", Modifier.align(Alignment.TopStart).padding(8.dp).clip(RoundedCornerShape(50)).background(TvoColors.Success).padding(horizontal = 9.dp, vertical = 2.dp), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            Column(Modifier.align(Alignment.BottomStart).padding(start = 14.dp, end = 14.dp, bottom = if (p != null) 18.dp else 12.dp)) {
                Text(x.name, fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (p != null) leftLabel(p) else listOfNotNull(if (x.type == "series") "Série" else "Film", addedAgo(x.addedAt)).joinToString("  ·  "),
                    fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (p != null) Box(Modifier.align(Alignment.BottomCenter).padding(start = 14.dp, end = 14.dp, bottom = 9.dp).fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = .3f))) {
                if (!app.tvo.tv.data.Started.isNext(p)) Box(Modifier.fillMaxWidth(p.fraction.coerceIn(.04f, 1f)).height(4.dp).clip(RoundedCornerShape(50)).background(TvoColors.Blue))
            }
        }
    }
}

/** OK maintenu sur une carte de Ma liste. */
@Composable
private fun ListMenu(x: app.tvo.tv.data.LibraryItem, p: app.tvo.tv.data.Progress?, seen: Boolean, nav: Nav, ctx: android.content.Context, scope: kotlinx.coroutines.CoroutineScope, onDismiss: () -> Unit) {
    val ic = Icons.Default
    NvMenu(x.background ?: x.poster, x.background != null, x.name, p?.let { leftLabel(it) } ?: listOfNotNull(if (x.type == "series") "Série" else "Film", addedAgo(x.addedAt)).joinToString("  ·  "), buildList {
        if (p != null) add(NvItem("Reprendre", ic.PlayArrow) { resumeFast(ctx, scope, nav, p.type, p.metaId, p.videoId) })
        add(NvItem("Voir la fiche", ic.Info) { nav.openMeta(x.toPreview()) })
        if (x.type == "movie") add(NvItem(if (seen) "Marquer comme non vu" else "Marquer comme vu", ic.CheckCircle) {
            Tvo.store.currentProfile.value?.id?.let { pid -> Tvo.store.saveProgress(pid, app.tvo.tv.data.Progress(x.id, x.id, x.type, x.name, x.poster, x.background, position = if (seen) 0 else 1, duration = 1, updatedAt = System.currentTimeMillis())) }
        })
        add(NvItem("Retirer de Ma liste", ic.Delete, danger = true) {
            Tvo.store.removeFromList(x)
            android.widget.Toast.makeText(ctx, "« ${x.name} » retiré de Ma liste", android.widget.Toast.LENGTH_SHORT).show()
        })
    }, onDismiss, progress = p?.takeIf { !app.tvo.tv.data.Started.isNext(it) }?.fraction)
}

// ---------------------------------------------------------------- Genre

/** Plateformes : logos officiels (images TMDB, affichés même sans clé). */
val PLATFORMS = listOf(
    Triple("8", "Netflix", 0xFFE50914) to "/rK1KljqmbvO9HQa1PBFLILWah72.png",
    Triple("337", "Disney+", 0xFF113CCF) to "/5eZ872CghnHFLB1j8grszbrx0dx.png",
    Triple("119", "Prime Video", 0xFF00A8E1) to "/gMZdpavHmxFNnLpMHwVxfqeux2g.png",
    Triple("381", "Canal+", 0xFF222222) to "/gliWKhLJVdm7QwL1braBCRko5dx.png",
    Triple("350", "Apple TV+", 0xFF555555) to "/v9SnyvYt0U3KGgBH3Sbh3z4yODe.png",
    Triple("531", "Paramount+", 0xFF0064FF) to "/pkx3klJlwW5JdtaulvDx6hDNtch.png",
    Triple("1899", "Max", 0xFF002BE7) to "/skypuy7SXuugIQeYg0IglmzoKaS.png",
)

/** Plateformes ajoutées en plus des principales (seules celles que TMDB propose en France sont affichées). */
val PROV_EXTRA = listOf("283", "56", "234", "415", "513", "1754", "1968", "2", "10", "1870", "35")

/** Plateformes utiles en France (nom normalisé) : écarte les doublons « Amazon Channel », « with ads », les boutiques d'achat et les offres étrangères. */
private val USEFUL_PLATFORMS = setOf("netflix", "amazonprimevideo", "primevideo", "disney+", "disneyplus", "canal+", "appletv+", "appletvplus", "paramount+", "paramountplus", "max", "hbomax",
    "crunchyroll", "animationdigitalnetwork", "arte", "francetv", "tf1+", "tf1plus", "m6+", "m6plus", "6play", "ocs", "mubi", "plutotv", "rakutentv", "filmo", "shadowz", "shudder", "universcine", "youtube", "tubi", "tubitv", "plex")

private fun isUsefulPlatform(name: String): Boolean {
    val n = java.text.Normalizer.normalize(name, java.text.Normalizer.Form.NFD).lowercase().replace(Regex("[^a-z0-9+]"), "")
    return n in USEFUL_PLATFORMS
}

/** Plateformes principales + celles proposées par TMDB en France, avec leur nom officiel. */
@Composable
fun rememberAllPlatforms(onlyExtra: Boolean): List<Pair<Triple<String, String, Long>, String>> {
    val tmdb by produceState<List<Triple<String, String, String>>>(emptyList()) {
        value = if (app.tvo.tv.data.Tmdb.enabled) app.tvo.tv.data.Tmdb.allProviders() else emptyList()
    }
    val known = PLATFORMS.map { it.first.first }.toSet()
    val extra = tmdb.filter { it.first !in known && isUsefulPlatform(it.second) && (!onlyExtra || it.first in PROV_EXTRA) }
        .map { Triple(it.first, it.second, 0xFF2F5BFFL) to it.third }
        .let { l -> if (onlyExtra) PROV_EXTRA.mapNotNull { id -> l.firstOrNull { it.first.first == id } } else l }
    return PLATFORMS + extra
}

/** Un groupe de boutons d'une page (Films / Séries, tri, filtres…). */
class ChipGroup(val options: List<Pair<String, String>>, val selected: String, val onSelect: (String) -> Unit)

val PAGE_SORTS = listOf("pop" to "Populaires", "new" to "Récents", "top" to "Mieux notés")

/** Titres déjà chargés d'une page : au retour d'une fiche, on retrouve la même liste au même endroit, sans rien recharger. */
private object PageCache {
    class Entry(val items: List<MetaPreview>, val end: Boolean, val at: Long)
    private val map = object : LinkedHashMap<String, Entry>(8, 0.75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<String, Entry>) = size > 8 }
    fun get(k: String) = map[k]?.takeIf { System.currentTimeMillis() - it.at < 15 * 60_000L }
    fun put(k: String, items: List<MetaPreview>, end: Boolean) { map[k] = Entry(items, end, System.currentTimeMillis()) }
}
private class Pager(val key: String, private val scope: kotlinx.coroutines.CoroutineScope, private val load: suspend (Int) -> List<MetaPreview>) {
    val items = mutableStateListOf<MetaPreview>()
    var loading by mutableStateOf(false); var end by mutableStateOf(false)
    init { PageCache.get(key)?.let { items.addAll(it.items); end = it.end } }
    fun more() {
        if (loading || end) return
        loading = true
        scope.launch {
            val got = runCatching { load(items.size) }.getOrDefault(emptyList())
            val fresh = got.filter { n -> n.poster != null && items.none { it.id == n.id } }
            if (fresh.isEmpty()) end = true
            items.addAll(fresh); loading = false
            if (items.isNotEmpty()) PageCache.put(key, items.toList(), end)
        }
    }
}
@Composable
private fun rememberPager(key: String, load: suspend (Int) -> List<MetaPreview>): Pager {
    val scope = rememberCoroutineScope()
    val p = remember(key) { Pager(key, scope, load).also { if (it.items.isEmpty()) it.loading = false } }
    LaunchedEffect(p) { if (p.items.isEmpty()) p.more() }
    return p
}

/**
 * Page de titres, la même partout (studio, chaîne, plateforme, catégorie, saga, sélection) :
 * en haut le logo, la nature de la page, son nom et ses chiffres ; puis les boutons ; puis les affiches.
 * L'image de fond et le titre à droite suivent l'affiche choisie. OK sur un bouton change la liste.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun TitlesPage(
    eyebrow: String?, title: String, meta: String, logo: (@Composable () -> Unit)?, groups: List<ChipGroup>,
    items: List<MetaPreview>, loading: Boolean, nav: Nav, listKey: String, embedded: Boolean = false, fallbackBg: String? = null,
    empty: String = "Aucun titre dans cette sélection.", onNearEnd: () -> Unit,
) {
    val side = if (embedded) 48.dp else 46.dp // 46 : sept affiches tiennent pile sur la largeur
    var chosen by remember(listKey) { mutableStateOf<MetaPreview?>(null) }
    val shown = chosen ?: items.firstOrNull()
    // L'image de fond suit l'affiche choisie, avec un petit délai pour ne pas charger en défilant vite
    var bg by remember { mutableStateOf<String?>(null) }
    if (!embedded) LaunchedEffect(shown?.id, fallbackBg) { if (bg != null) delay(260); (shown?.background?.let { heroImage(it) } ?: if (bg == null) fallbackBg else null)?.let { bg = it } }
    val chipFr = remember { FocusRequester() }
    val gFirst = remember { FocusRequester() }
    var pageFocus by remember { mutableStateOf(false) }
    var arrived by remember { mutableStateOf(false) }
    // À l'arrivée : la première affiche. Au retour d'une fiche : l'affiche quittée. Rien à afficher : les boutons.
    LaunchedEffect(items.isNotEmpty(), loading) {
        if (arrived || (items.isEmpty() && loading)) return@LaunchedEffect
        delay(120)
        repeat(8) { if (FocusMemory.pending) delay(150) }
        delay(60)
        arrived = true
        if (!pageFocus) runCatching { (if (items.isNotEmpty()) gFirst else chipFr).requestFocus() }
    }
    val chips: @Composable () -> Unit = {
        groups.filter { it.options.size > 1 }.forEachIndexed { gi, g ->
            if (gi > 0) Box(Modifier.padding(horizontal = 6.dp).width(1.dp).height(24.dp).background(Color.White.copy(alpha = 0.25f)))
            g.options.forEachIndexed { i, (k, t) -> Chip(t, g.selected == k, { if (g.selected != k) g.onSelect(k) }, if (gi == 0 && i == 0) Modifier.focusRequester(chipFr) else Modifier, big = true) }
        }
    }
    Box(Modifier.fillMaxSize().then(if (embedded) Modifier else Modifier.background(TvoColors.Bg)).onFocusChanged { pageFocus = it.hasFocus }) {
        if (!embedded) Backdrop(bg)
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.padding(start = side, top = if (embedded) 8.dp else 30.dp, end = side).height(if (embedded) 72.dp else 104.dp), verticalAlignment = Alignment.CenterVertically) {
                if (logo != null) { logo(); Spacer(Modifier.width(22.dp)) }
                Column {
                    if (eyebrow != null) Text(eyebrow.uppercase(), fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, color = TvoColors.Cyan)
                    Text(title, Modifier.fillMaxWidth(), fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(meta, Modifier.padding(top = 2.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.82f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            val hasChips = groups.any { it.options.size > 1 }
            if (embedded) androidx.compose.foundation.lazy.LazyRow(Modifier.padding(top = 10.dp), contentPadding = PaddingValues(horizontal = side, vertical = 4.dp)) {
                item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) { chips() } } }
            else Row(Modifier.fillMaxWidth().padding(start = side, end = side, top = if (hasChips) 14.dp else 4.dp, bottom = 2.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                chips()
                Text(shown?.let { listOfNotNull(it.name, it.releaseInfo, it.imdbRating?.let { r -> "★ $r" }).joinToString("  •  ") } ?: "", Modifier.weight(1f).padding(start = if (hasChips) 14.dp else 0.dp),
                    fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.9f), textAlign = if (hasChips) androidx.compose.ui.text.style.TextAlign.End else androidx.compose.ui.text.style.TextAlign.Start, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (items.isEmpty()) Text(if (loading) "Chargement…" else empty, Modifier.padding(start = side, top = 24.dp), fontSize = 17.sp, color = Color.White.copy(alpha = 0.7f))
                else androidx.compose.runtime.key(listKey) {
                    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.gestures.LocalBringIntoViewSpec provides GridCenterSpec) {
                    val gs = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
                    val deep by remember { androidx.compose.runtime.derivedStateOf { gs.firstVisibleItemIndex > 6 } }
                    BackToTop(deep) { gs.scrollToItem(0); androidx.compose.runtime.withFrameNanos { }; androidx.compose.runtime.withFrameNanos { }; runCatching { gFirst.requestFocus() } }
                    LazyVerticalGrid(state = gs, columns = GridCells.FixedSize(GridCardWidth), contentPadding = PaddingValues(start = side, end = side, top = 14.dp, bottom = 40.dp),
                        horizontalArrangement = Arrangement.spacedBy(GridGap), verticalArrangement = Arrangement.spacedBy(GridRowGap)) {
                        itemsIndexed(items, key = { ki, it -> "${it.id}#$ki" }) { i, item ->
                            PosterCard(item, { nav.openMeta(item) }, if (i == 0) Modifier.focusRequester(gFirst) else Modifier, width = GridCardWidth,
                                onFocus = { chosen = item; if (i >= items.size - 14) onNearEnd() })
                        }
                    }
                    }
                }
            }
        }
    }
}

private fun nbTitles(n: Int?, one: String, many: String) = n?.takeIf { it > 0 }?.let { "%,d ".format(java.util.Locale.FRANCE, it) + if (it > 1) many else one }

/** Studio, chaîne, plateforme ou catégorie : Films / Séries + Populaires / Récents / Mieux notés. [id] = comp_12, net_213, prov_8 ou gen_Action. */
@Composable
private fun UniversePage(id: String, eyebrow: String, title: String, place: String?, initial: String, nav: Nav, fallbackBg: String? = null, logo: (@Composable () -> Unit)?) {
    val tmdb = app.tvo.tv.data.Tmdb
    val net = id.startsWith("net_")
    var type by rememberSaveable { mutableStateOf(if (net || initial == "series") "series" else "movie") }
    var sort by rememberSaveable { mutableStateOf("pop") }
    val films by produceState<Int?>(if (net) 0 else null, id) { if (!net) value = tmdb.pageLook(id, "movie")?.count }
    val series by produceState<Int?>(null, id) { value = tmdb.pageLook(id, "series")?.count }
    // Rien d'un côté (studio sans séries, catégorie sans films…) : on ouvre directement le bon, sans bouton vide
    LaunchedEffect(films, series) { if (type == "movie" && films == 0 && (series ?: 0) > 0) type = "series" else if (type == "series" && series == 0 && (films ?: 0) > 0) type = "movie" }
    val t = type; val so = sort
    val pager = rememberPager("$id|$t|$so") { skip -> tmdb.catalog(app.tvo.tv.data.CatalogDef(t, "${id}_$so", title), mapOf("skip" to skip.toString())) }
    TitlesPage(eyebrow, title, listOfNotNull(place, nbTitles(films, "film", "films"), nbTitles(series, "série", "séries")).joinToString("  •  ").ifEmpty { if (net) "Séries" else "Films et séries" }, logo,
        listOf(ChipGroup(if (films != 0 && series != 0) listOf("movie" to "Films", "series" to "Séries") else emptyList(), type) { type = it }, ChipGroup(PAGE_SORTS, sort) { sort = it }),
        pager.items, pager.loading || (pager.items.isEmpty() && !pager.end), nav, listKey = pager.key, fallbackBg = fallbackBg) { pager.more() }
}

@Composable
private fun ProviderGrid(id: String, nav: Nav, initial: String = "movie") {
    val providerArtwork by produceState<String?>(null, id) {
        value = if (app.tvo.tv.data.Tmdb.enabled) app.tvo.tv.data.Tmdb.providerBackdrops(listOf(id))[id] else null
    }
    val known = PLATFORMS.firstOrNull { it.first.first == id }
    val online by produceState<Triple<String, String, String>?>(null, id) {
        value = if (known == null && app.tvo.tv.data.Tmdb.enabled) app.tvo.tv.data.Tmdb.allProviders().firstOrNull { it.first == id } else null
    }
    val p = known ?: online?.let { Triple(it.first, it.second, 0xFF2F5BFFL) to it.third }
    val name = p?.first?.second ?: "Plateforme"
    UniversePage("prov_$id", "Plateforme", name, "En France", initial, nav, (providerArtwork ?: PROV_BG[id])?.let { TMDB_IMG + "w1280" + it }, p?.second?.let { lg -> {
        coil.compose.AsyncImage(TMDB_IMG + "w300" + lg, name, Modifier.size(100.dp).clip(SquircleShape(24.dp)).background(Color.Black).border(1.dp, Color.White.copy(alpha = 0.22f), SquircleShape(24.dp))) } })
}

/** Page d'un studio ou d'une chaîne, ouverte depuis « Productions » sur une fiche. [key] = « comp:id:nom » ou « net:id:nom ». */
@Composable
private fun StudioGrid(key: String, nav: Nav, initial: String) {
    val (kind, num) = key.split(":"); val name = key.split(":", limit = 3).getOrElse(2) { "Studio" }
    val info by produceState<app.tvo.tv.data.Tmdb.Maker?>(null, key) { value = app.tvo.tv.data.Tmdb.maker("${kind}_$num") }
    UniversePage("${kind}_$num", if (kind == "net") "Chaîne" else "Studio", info?.name ?: name, info?.country, initial, nav,
        logo = info?.logo?.let { lg -> { LogoPlaque(lg, name, Modifier.width(168.dp).height(100.dp), radius = 20.dp, pad = 18.dp) } })
}

@Composable
private fun CollectionScreen(id: String, nav: Nav) {
    // Si la saga ne charge pas, on le dit et on propose « Réessayer » (sinon aucune touche n'était sélectionnable)
    var retry by remember { mutableStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    val data by produceState<Pair<app.tvo.tv.data.Tmdb.Saga, List<MetaPreview>>?>(null, id, retry) {
        failed = false
        value = null
        value = app.tvo.tv.data.Tmdb.collection(id)
        if (value == null) failed = true
    }
    var sort by rememberSaveable { mutableStateOf("asc") }
    val films = data?.second.orEmpty()
    val list = remember(films, sort) { when (sort) { "desc" -> films.reversed(); "top" -> films.sortedByDescending { it.imdbRating?.replace(',', '.')?.toDoubleOrNull() ?: 0.0 }; else -> films } }
    val years = films.mapNotNull { it.releaseInfo?.take(4)?.toIntOrNull() }
    val retryFr = remember { FocusRequester() }
    Box(Modifier.fillMaxSize()) {
        TitlesPage("Saga", data?.first?.name?.replace(Regex("\\s*[-–]\\s*(Saga|Collection)$", RegexOption.IGNORE_CASE), "") ?: "Saga",
            listOfNotNull(nbTitles(films.size, "film", "films"), if (years.isEmpty()) null else if (years.min() == years.max()) "${years.min()}" else "${years.min()} – ${years.max()}").joinToString("  •  ").ifEmpty { "Tous les films de la saga" },
            null, listOf(ChipGroup(if (films.size > 1) listOf("asc" to "Ordre de sortie", "desc" to "Récents", "top" to "Mieux notés") else emptyList(), sort) { sort = it }),
            list, data == null, nav, listKey = "$id|$sort", fallbackBg = data?.first?.backdrop) {}
        if (failed) {
            Column(Modifier.align(Alignment.TopStart).padding(start = 46.dp, top = 230.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Impossible de charger cette saga pour le moment.", fontSize = 17.sp, color = Color.White.copy(alpha = 0.8f))
                TvoButton("Réessayer", { retry++ }, Modifier.focusRequester(retryFr), primary = true)
            }
            LaunchedEffect(Unit) { delay(150); runCatching { retryFr.requestFocus() } }
        }
    }
}

/** Page complète d'un raccourci (Au cinéma, Tendances, Selon ton humeur…) : se remplit en descendant. */
@Composable
private fun CatalogGrid(type: String, id: String, nav: Nav) {
    val label = CAT_LABELS["$type|$id"] ?: CAT_LABELS[id] ?: app.tvo.tv.data.Tmdb.remoteName(id) ?: "Sélection"
    var page by remember { mutableStateOf(0) }
    val pager = rememberPager("cat|$type|$id|${app.tvo.tv.data.Tmdb.kidsNow}") { skip ->
        // Des titres sans affiche sont écartés : on avance par page et non par nombre de titres affichés
        if (page == 0 && skip > 0) page = (skip + 19) / 20
        if (page >= 15) emptyList() else app.tvo.tv.data.Tmdb.catalog(app.tvo.tv.data.CatalogDef(type, id, label), mapOf("skip" to "${page * 20}")).also { page++ }
    }
    TitlesPage("Sélection", label, if (type == "series") "Séries" else "Films", null, emptyList(), pager.items, pager.loading || (pager.items.isEmpty() && !pager.end), nav, listKey = pager.key) { pager.more() }
}
private val CAT_LABELS = mapOf("now_playing" to "Au cinéma", "trending" to "Tendances", "recent_pop" to "Nouveautés", "top_rated" to "Les mieux notés", "series|top_rated" to "Les mieux notées",
    "upcoming" to "Bientôt", "latest_tv" to "Nouvelles séries", "on_the_air" to "En cours", "anime" to "Animés")

@Composable
fun GenreScreen(type: String, genre: String, nav: Nav) {
    if (genre == "platforms") return PlatformsGrid(type, nav)
    if (genre == "studios") return StudiosGrid(type, nav)
    if (genre.startsWith("prov:")) return ProviderGrid(genre.removePrefix("prov:"), nav, type)
    if (genre.startsWith("comp:") || genre.startsWith("net:")) return StudioGrid(genre, nav, type)
    if (genre == "sagas") return SagasScreen(nav)
    if (genre.startsWith("col:")) return CollectionScreen(genre.removePrefix("col:"), nav)
    if (genre.startsWith("cat:")) return CatalogGrid(type, genre.removePrefix("cat:"), nav)
    val kidsProfile = Tvo.store.currentProfile.value?.kids == true
    if (!kidsProfile && app.tvo.tv.data.Tmdb.enabled && (genre in app.tvo.tv.data.Tmdb.MOVIE_GENRES || genre in app.tvo.tv.data.Tmdb.TV_GENRES))
        return UniversePage("gen_$genre", "Catégorie", genreLabel(genre), null, type, nav, GENRE_IMG[genre]?.let { TMDB_IMG + "w1280" + it }, null)
    val rawAddons by Tvo.store.addons.collectAsState()
    val tmdbKey by Tvo.store.tmdbKey.collectAsState()
    val kids = Tvo.store.currentProfile.value?.kids == true
    // Profil enfant : catalogue par genre de TMDB, filtré pour les enfants (les catalogues enfants n'ont pas de genres)
    val addons = remember(rawAddons, tmdbKey) { if (kids) listOf(app.tvo.tv.data.Tmdb.live()) else app.tvo.tv.data.Tmdb.withTmdb(Tvo.store.allowed(rawAddons), tmdbKey, false) }
    // Profil enfant (titres filtrés) ou catalogue d'un add-on : même page, sans tri
    var t by rememberSaveable { mutableStateOf(if (type == "series") "series" else "movie") }
    val src = remember(addons, t) {
        addons.firstNotNullOfOrNull { a -> a.manifest.catalogs.firstOrNull { it.type == t && it.supports("genre") && it.onlyRequires("genre") }?.let { a to it } }
    }
    val pager = rememberPager("genre|$genre|$t|$kids|${src?.first?.url}") { skip ->
        if (src == null || (skip > 0 && !src.second.supports("skip"))) emptyList()
        else Tvo.client.catalog(src.first, src.second, buildMap { put("genre", genre); if (kids) put("kids", "1"); if (skip > 0) put("skip", skip.toString()) })
    }
    TitlesPage("Catégorie", genreLabel(genre), "Films et séries", null, listOf(ChipGroup(listOf("movie" to "Films", "series" to "Séries"), t) { t = it }),
        pager.items, pager.loading || (pager.items.isEmpty() && !pager.end), nav, listKey = pager.key, fallbackBg = GENRE_IMG[genre]?.let { TMDB_IMG + "w1280" + it }) { pager.more() }
}

// ---------------------------------------------------------------- Recherche

private fun androidx.compose.foundation.lazy.grid.LazyGridScope.gridItems(list: List<MetaPreview>, key: (MetaPreview) -> Any, content: @Composable (MetaPreview) -> Unit) =
    items(list.size, key = { key(list[it]) }) { content(list[it]) }

/** Minuscules sans accents : « Amélie » et « amelie » se valent. */
private fun norm(t: String) = java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase().trim()

/** Pertinence d'un titre pour la recherche : exact, début du titre, début d'un mot, contenu, puis le reste (0 = meilleur). */
private fun relevance(title: String, q: String): Int {
    val t = norm(title)
    return when {
        t == q -> 0
        t.startsWith(q) -> 1
        t.split(' ', ':', '-', '\'').any { it.startsWith(q) } -> 2
        t.contains(q) -> 3
        else -> 4
    }
}

/**
 * Recherche (refonte) : à gauche le champ et le clavier, FIXES (ils ne bougent jamais quand on tape) ;
 * à droite les résultats, classés par pertinence, filtrables (Tout / Films / Séries / Acteurs / Sagas).
 * Les résultats arrivent au fil de l'eau, sans attendre le catalogue le plus lent.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun SearchSection(nav: Nav) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("all") }
    val rawAddons by Tvo.store.addons.collectAsState()
    val tmdbKey by Tvo.store.tmdbKey.collectAsState()
    val addons = remember(rawAddons, tmdbKey) { app.tvo.tv.data.Tmdb.withTmdb(Tvo.store.allowed(rawAddons), tmdbKey, Tvo.store.currentProfile.value?.kids == true) }
    val firstKey = remember { FocusRequester() }
    val firstResult = remember { FocusRequester() }
    val searchCtx = LocalContext.current
    val searchScope = rememberCoroutineScope()
    val searchFm = androidx.compose.ui.platform.LocalFocusManager.current
    // Recherches récentes (les 8 dernières), gardées sur la télé
    val recentPrefs = remember { searchCtx.getSharedPreferences("tvo_ui", android.content.Context.MODE_PRIVATE) }
    var recents by remember { mutableStateOf(recentPrefs.getString("recent_search", "")!!.split('\n').filter { it.isNotBlank() }) }
    fun saveRecents(l: List<String>) { recents = l; recentPrefs.edit().putString("recent_search", l.joinToString("\n")).apply() }
    fun remember1(t: String) { val x = t.trim(); if (x.length >= 2) saveRecents((listOf(x) + recents.filter { !it.equals(x, true) }).take(8)) }
    val q = norm(query)
    val active = q.length >= 2
    var searching by remember { mutableStateOf(false) }
    // Films et séries : tous les catalogues interrogés en parallèle, classés par pertinence, sans doublons
    val kidsProf = Tvo.store.currentProfile.value?.kids == true
    val titles by produceState<List<MetaPreview>>(emptyList(), q, addons) {
        if (!active) { value = emptyList(); searching = false; return@produceState }
        delay(300)
        searching = true
        // Profil enfant : seulement des films et séries pour enfants
        if (kidsProf) { value = app.tvo.tv.data.Tmdb.searchKids(query.trim()).sortedBy { relevance(it.name, q) }; searching = false; return@produceState }
        val acc = mutableListOf<MetaPreview>()
        kotlinx.coroutines.coroutineScope {
            addons.forEach { a ->
                a.manifest.catalogs.filter { it.supports("search") && it.onlyRequires("search") }.forEach { c ->
                    launch {
                        val list = runCatching { Tvo.client.catalog(a, c, mapOf("search" to query.trim())) }.getOrDefault(emptyList())
                        acc += list
                        value = acc.distinctBy { it.type + it.id }.withIndex().sortedWith(compareBy({ relevance(it.value.name, q) }, { it.index })).map { it.value }
                    }
                }
            }
        }
        searching = false
    }
    val people by produceState<List<app.tvo.tv.data.Person>>(emptyList(), q) {
        value = if (!active || kidsProf || !app.tvo.tv.data.Tmdb.enabled) emptyList() else { delay(300); app.tvo.tv.data.Tmdb.searchPeople(query.trim()).sortedBy { relevance(it.name, q) } }
    }
    val sagas by produceState<List<app.tvo.tv.data.Tmdb.Saga>>(emptyList(), q) {
        value = if (!active || kidsProf || !app.tvo.tv.data.Tmdb.enabled) emptyList() else { delay(300); app.tvo.tv.data.Tmdb.searchSagas(query.trim()).sortedBy { relevance(it.name, q) } }
    }
    // Suggestions avant de taper : pour un profil enfant, des films et dessins animés pour enfants (jamais de tendances adultes)
    val trendMovies by produceState<List<MetaPreview>>(emptyList()) { value = if (!app.tvo.tv.data.Tmdb.enabled) emptyList()
        else if (kidsProf) runCatching { app.tvo.tv.data.Tmdb.catalog(CatalogDef("movie", "kids_anim", ""), emptyMap()) }.getOrDefault(emptyList()) else app.tvo.tv.data.Tmdb.trending("movie") }
    val popPeople by produceState<List<app.tvo.tv.data.Person>>(emptyList()) { value = if (app.tvo.tv.data.Tmdb.enabled && !kidsProf) app.tvo.tv.data.Tmdb.popularPeople().take(20) else emptyList() }
    val trendSeries by produceState<List<MetaPreview>>(emptyList()) { value = if (!app.tvo.tv.data.Tmdb.enabled) emptyList()
        else if (kidsProf) runCatching { app.tvo.tv.data.Tmdb.catalog(CatalogDef("series", "kids_tv", ""), emptyMap()) }.getOrDefault(emptyList()) else app.tvo.tv.data.Tmdb.trending("series") }

    val movies = titles.filter { it.type == "movie" }
    val series = titles.filter { it.type == "series" }
    val others = titles.filter { it.type != "movie" && it.type != "series" }
    // Si le filtre choisi n'a plus de résultat, on revient sur « Tout »
    val tabs = listOf("all" to "Tout", "movie" to "Films (${movies.size})", "series" to "Séries (${series.size})", "people" to "Acteurs (${people.size})", "saga" to "Sagas (${sagas.size})")
        .filter { (k, _) -> k == "all" || when (k) { "movie" -> movies.isNotEmpty(); "series" -> series.isNotEmpty(); "people" -> people.isNotEmpty(); else -> sagas.isNotEmpty() } }
    val f = if (tabs.any { it.first == filter }) filter else "all"
    val shown = when (f) { "movie" -> movies; "series" -> series; "people", "saga" -> emptyList(); else -> titles }
    val total = titles.size + people.size + sagas.size

    // Retour en deux temps (comme Nuvio) : depuis les résultats on remonte d'abord sur le champ, puis seulement on quitte la page
    var inSearch by remember { mutableStateOf(false) }
    var barFocus by remember { mutableStateOf(false) }
    val searchKb = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    BackHandler(enabled = inSearch && !barFocus) { searchKb?.hide(); runCatching { firstKey.requestFocus() } }
    Column(Modifier.fillMaxSize().padding(start = 48.dp, end = 48.dp, top = 24.dp, bottom = 16.dp).onFocusChanged { inSearch = it.hasFocus }, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // ── Barre de recherche (comme Nuvio) : OK ouvre le clavier de la télé, avec son micro
        Box(Modifier.onFocusChanged { barFocus = it.hasFocus }) { TvSearchBar(query, { query = it }, firstKey, status = when {
            !active -> null
            searching && total == 0 -> "Recherche…"
            total == 0 -> "Aucun résultat"
            else -> "$total résultat${if (total > 1) "s" else ""}${if (searching) " · recherche…" else ""}"
        }, onSubmit = {
            remember1(query)
            // Après validation : la sélection va directement sur le premier résultat (sinon sur la suite des éléments)
            searchScope.launch {
                delay(150)
                if (!runCatching { firstResult.requestFocus() }.isSuccess) searchFm.moveFocus(androidx.compose.ui.focus.FocusDirection.Down)
            }
        }) }
        Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (active && tabs.size > 1) androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tabs.forEach { (k, label) -> Chip(label, f == k, { filter = k }, big = true) }
            }
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.gestures.LocalBringIntoViewSpec provides GridCenterSpec) {
            // De retour sur le champ : la page remonte en haut (le titre restait à moitié caché)
            val searchGrid = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
            LaunchedEffect(barFocus) { if (barFocus) { delay(16); runCatching { searchGrid.animateScrollToItem(0) } } }
            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                state = searchGrid,
                columns = androidx.compose.foundation.lazy.grid.GridCells.Adaptive(128.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 6.dp, bottom = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                val full: androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope.() -> androidx.compose.foundation.lazy.grid.GridItemSpan = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }
                if (!active) {
                    item(span = full, key = "ask") {
                        Column(Modifier.padding(start = 4.dp)) {
                            Text("Que veux-tu regarder ?", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
                            Text(if (kidsProf) "Tape le nom d'un dessin animé ou d'un film." else "Tape un titre, un acteur ou une saga, ou choisis dans les tendances.", Modifier.padding(top = 4.dp), fontSize = 16.sp, color = TvoColors.Muted)
                        }
                    }
                    if (recents.isNotEmpty()) item(span = full, key = "recents") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionTitle("Recherches récentes")
                            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                recents.forEach { r ->
                                    Chip(r, false, { query = r }, big = true)
                                    Chip("✕", false, { saveRecents(recents.filter { it != r }) }, big = true)
                                }
                                Chip("Effacer l'historique", false, { saveRecents(emptyList()); runCatching { firstKey.requestFocus() } }, big = true)
                            }
                        }
                    }
                    if (popPeople.isNotEmpty()) item(span = full, key = "popPeople") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionTitle("Acteurs et actrices du moment")
                            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(18.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                                items(popPeople.distinctBy { it.id }, key = { it.id }) { pp -> PersonBubble(pp) { nav.openPerson(pp.id) } }
                            }
                        }
                    }
                    if (trendMovies.isNotEmpty()) item(span = full, key = "tm") { PosterRow(if (kidsProf) "Films d'animation" else "Films tendance", trendMovies, nav.openMeta, {}) }
                    if (trendSeries.isNotEmpty()) item(span = full, key = "ts") { PosterRow(if (kidsProf) "Dessins animés" else "Séries tendance", trendSeries, nav.openMeta, {}) }
                } else {
                    if (total == 0 && !searching) item(span = full, key = "none") {
                        Column { Text("Aucun résultat pour « $query »", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
                            Text("Vérifie l'orthographe, ou essaie le titre en anglais ou en français.", fontSize = 16.sp, color = TvoColors.Muted) }
                    }
                    if ((f == "all" || f == "people") && people.isNotEmpty()) item(span = full, key = "people") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionTitle("Acteurs et actrices")
                            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(18.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                                items(people.distinctBy { it.id }, key = { it.id }) { pp -> PersonBubble(pp) { nav.openPerson(pp.id) } }
                            }
                        }
                    }
                    if ((f == "all" || f == "saga") && sagas.isNotEmpty()) item(span = full, key = "sagas") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionTitle("Sagas et collections")
                            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                                items(sagas.distinctBy { it.id }, key = { it.id }) { sg -> SagaTile(sg) { nav.openGenre("movie", "col:${sg.id}") } }
                            }
                        }
                    }
                    if (shown.isNotEmpty()) item(span = full, key = "titres") { SectionTitle(when (f) { "movie" -> "Films"; "series" -> "Séries"; else -> "Films et séries" }) }
                    gridItems(shown, key = { it.type + it.id }) { m -> PortraitCard(m, { remember1(query); nav.openMeta(m) }, if (m === shown.first()) Modifier.focusRequester(firstResult) else Modifier, width = 128.dp) }
                }
            }
            }
        }
    }
    // Retour d'une fiche : la sélection revient sur l'affiche quittée, pas sur le champ de recherche
    LaunchedEffect(Unit) {
        if (query.isNotEmpty()) return@LaunchedEffect
        delay(160)
        if (inSearch) return@LaunchedEffect
        repeat(12) { if (FocusMemory.pending) delay(150) } // l'affiche quittée revient avec sa rangée : on lui laisse le temps
        delay(60)
        if (inSearch) return@LaunchedEffect
        runCatching { firstKey.requestFocus() }
    }
}

// ---------------------------------------------------------------- Réglages

private data class SetPage(val key: String, val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val sub: String)

/**
 * Réglages TV (refonte) : rubriques à gauche (icône, nom, résumé), réglages à droite sous forme de lignes
 * « nom + explication + valeur ». OK passe à la valeur suivante. Même logique sur chaque rubrique.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun SettingsSection(nav: Nav) {
    val store = Tvo.store
    val addons by store.addons.collectAsState()
    val external by store.externalPlayer.collectAsState()
    val profile by store.currentProfile.collectAsState()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var updateMsg by remember { mutableStateOf<String?>(null) }
    var release by remember { mutableStateOf<Updater.Release?>(null) }
    val pages = listOf(
        SetPage("profil", "Profil", Icons.Default.Person, profile?.name ?: "Profil en cours"),
        SetPage("compte", "Compte", Icons.Default.AccountCircle, "Synchronisation"),
        SetPage("lecture", "Lecture", Icons.Default.PlayArrow, "Lecteur, qualité"),
        SetPage("apparence", "Apparence", Icons.Default.Star, "Fond, son"),
        SetPage("soustitres", "Sous-titres", Icons.Default.Info, "Taille, couleur, fond"),
        SetPage("addons", "Add-ons", Icons.Default.Build, "${addons.size} installé${if (addons.size > 1) "s" else ""}"),
        SetPage("rangees", "Rangées", Icons.Default.List, "Sur téléphone ou ordinateur"),
        SetPage("app", "Application", Icons.Default.Info, "Version ${BuildConfig.VERSION_NAME}"),
    )
    var page by rememberSaveable { mutableStateOf("profil") }
    if (pages.none { it.key == page }) page = "profil"

    Row(Modifier.fillMaxSize().padding(start = 48.dp, end = 40.dp, top = 28.dp, bottom = 20.dp)) {
        // Rubriques : on revient toujours sur la rubrique ouverte en revenant du contenu avec ◀
        val menuFr = remember { FocusRequester() }
        val panelFr = remember { FocusRequester() }
        var contentHasFocus by remember { mutableStateOf(false) }
        val settingsScope = rememberCoroutineScope()
        // Retour depuis le contenu : remonte d'un niveau (menu), jamais sortie directe des réglages
        BackHandler(enabled = contentHasFocus) { settingsScope.launch { runCatching { menuFr.requestFocus() } } }
        LazyColumn(Modifier.width(250.dp).fillMaxHeight().focusProperties { enter = { menuFr } }
            // ▶ : toujours le premier réglage de la rubrique (avant : celui à la même hauteur, donc souvent le 2e ou le dernier)
            .onPreviewKeyEvent { e ->
                if (e.key != androidx.compose.ui.input.key.Key.DirectionRight || e.type != androidx.compose.ui.input.key.KeyEventType.KeyDown) false
                else { runCatching { panelFr.requestFocus() }; true }
            }, contentPadding = PaddingValues(bottom = 24.dp)) {
            item { Text("Réglages", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text, modifier = Modifier.padding(start = 8.dp, bottom = 12.dp)) }
            items(pages, key = { it.key }) { pg ->
                val on = pg.key == page
                Surface(
                    onClick = { page = pg.key },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp).let { if (on) it.focusRequester(menuFr) else it }.onFocused { page = pg.key },
                    shape = ClickableSurfaceDefaults.shape(SquircleShape(14.dp)),
                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = if (on) Color.White.copy(alpha = 0.08f) else Color.Transparent, contentColor = TvoColors.Text,
                        focusedContainerColor = Color.White, focusedContentColor = Color.Black),
                ) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(34.dp).clip(SquircleShape(10.dp)).background(if (on) TvoColors.Blue else Color.White.copy(alpha = 0.08f)), contentAlignment = Alignment.Center) {
                            Icon(pg.icon, null, Modifier.size(19.dp), tint = Color.White)
                        }
                        Column(Modifier.padding(start = 12.dp)) {
                            Text(pg.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text(pg.sub, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = androidx.tv.material3.LocalContentColor.current.copy(alpha = 0.6f))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.width(28.dp))
        // Contenu de la rubrique : panneau sombre, titres sobres, une ligne par réglage
        // Depuis le contenu, ◀ ramène toujours sur la rubrique (sans passer par Retour, qui fermait les réglages)
        androidx.compose.runtime.CompositionLocalProvider(LocalSettingsMenu provides menuFr) {
        LazyColumn(Modifier.weight(1f).fillMaxHeight().focusRequester(panelFr).clip(SquircleShape(24.dp)).background(Brush.verticalGradient(listOf(Color(0xB8141418), Color(0xD1090A0D))))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.06f))), SquircleShape(24.dp)).padding(horizontal = 24.dp)
            // Le focus suit l'élément (clé stable) après une action ; ◀ seulement ramène au menu
            .onFocusChanged { contentHasFocus = it.hasFocus }
            .focusProperties { exit = { dir -> if (dir == androidx.compose.ui.focus.FocusDirection.Left) menuFr else FocusRequester.Default } },
            contentPadding = PaddingValues(top = 22.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val cur = pages.first { it.key == page }
            item(key = "title-$page") {
                Row(Modifier.padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                  Box(Modifier.size(52.dp).clip(SquircleShape(16.dp)).background(Brush.linearGradient(listOf(TvoColors.Blue, TvoColors.Blue.copy(alpha = 0.55f)))), contentAlignment = Alignment.Center) { Icon(cur.icon, null, Modifier.size(28.dp), tint = Color.White) }
                  Spacer(Modifier.width(14.dp))
                  Column {
                    Text(cur.title, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
                    Text(when (page) {
                        "profil" -> "Le profil utilisé sur cette télé."
                        "compte" -> "Retrouve ta liste et ta progression sur tous tes appareils."
                        "lecture" -> "Comment les films et les séries sont lus."
                        "apparence" -> "L'interface et l'ambiance de TVO sur ta télé."
                        "soustitres" -> "Comment s'affichent les sous-titres pendant un film."
                        "addons" -> "Les sources de tes films et séries. Le premier de la liste est prioritaire."
                        "rangees" -> "Les rangées des pages Films et Séries."
                        else -> "Version, mises à jour et titres en français."
                    }, fontSize = 14.sp, color = TvoColors.Muted)
                  }
                }
            }
            when (page) {
                "profil" -> {
                    item {
                        Column(Modifier.fillMaxWidth().clip(SquircleShape(18.dp)).background(Color.White.copy(alpha = 0.05f)).padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                profile?.let { Avatar(it.name, it.color, 72.dp, icon = it.icon) }
                                Column(Modifier.weight(1f).padding(start = 18.dp)) {
                                    Text(profile?.name ?: "Aucun profil", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = TvoColors.Text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(if (profile?.kids == true) "Profil enfant" else "Profil", fontSize = 14.sp, color = TvoColors.Muted)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                TvoButton("Changer de profil", nav.switchProfile, icon = Icons.Default.Person, primary = true)
                                profile?.let { p -> TvoButton("Modifier", { nav.editProfile(p.id) }) }
                            }
                        }
                    }
                }
                "compte" -> { item { SyncBlock() } }
                "lecture" -> {
                    item {
                        val engine by store.engine.collectAsState()
                        val opts = listOfNotNull("auto" to "Automatique", "vlc" to "VLC", if (android.os.Build.VERSION.SDK_INT >= 26) "mpv" to "MPV" else null, "ext" to "Appli externe")
                        val curK = if (external) "ext" else engine
                        SettingRow("Lecteur vidéo", "Automatique convient à presque tout. VLC ou MPV si un film pose problème.", opts, curK) { k ->
                            if (k == "ext") store.setExternalPlayer(true) else { store.setExternalPlayer(false); store.setEngine(k) }
                        }
                    }
                    item {
                        val qp by store.qpref.collectAsState()
                        SettingRow("Qualité des films", "Les sources proposées en premier.", listOf("all" to "Toutes", "1080" to "1080p", "720" to "720p et moins"), qp.v) { store.setQpref(it) }
                    }
                    item {
                        val afr by store.afr.collectAsState()
                        SettingRow("Fréquence d'image auto", "Adapte la télé à la cadence du film (l'écran peut noircir une seconde).", listOf("1" to "Activée", "0" to "Désactivée"), if (afr) "1" else "0") { store.setAfr(it == "1") }
                    }
                }
                "apparence" -> {
                    item {
                        SettingRow("Interface", "Classique : menu à gauche. Grille : barre en haut, grande affiche et tuiles.",
                            listOf("classic" to "Classique", "grid" to "Grille violette"), if (UiStyle.grid) "grid" else "classic") { k ->
                            UiStyle.grid = k == "grid"; ctx.getSharedPreferences("tvo_ui", android.content.Context.MODE_PRIVATE).edit().putString("ui_style", k).apply()
                        }
                    }
                    item {
                        SettingRow("Fond de l'appli", "Couleur du profil : le fond suit la couleur de chaque profil, comme sur le téléphone.",
                            listOf("profil" to "Couleur du profil", "nuit" to "Bleu nuit", "aurore" to "Aurore", "oled" to "Noir OLED"), TvoColors.amb) { k ->
                            TvoColors.amb = k; ctx.getSharedPreferences("tvo_ui", android.content.Context.MODE_PRIVATE).edit().putString("amb", k).apply()
                        }
                    }
                    item {
                        val snd by store.introSound.collectAsState()
                        SettingRow("Son à l'ouverture", "Le petit son quand TVO démarre.", listOf("1" to "Activé", "0" to "Désactivé"), if (snd) "1" else "0") { store.setIntroSound(it == "1") }
                    }
                    item {
                        val idleTr by store.idleTrailers.collectAsState()
                        SettingRow("Bandes-annonces automatiques", "Après 3 minutes sans toucher la télécommande, TVO enchaîne des bandes-annonces variées : films au cinéma, tendances du jour, top 10 et tendances de la semaine, nouveautés, avec les films de Noël en fin d'année et les affiches des films d'Halloween en octobre. Flèches : changer de bande-annonce. OK : les boutons. Retour : quitter. Rien qui fait peur ni pour adultes ; en profil enfant, seulement des titres pour enfants.", listOf("1" to "Activées", "0" to "Désactivées"), if (idleTr) "1" else "0") { store.setIdleTrailers(it == "1") }
                    }
                }
                "soustitres" -> {
                    item {
                        val sp = remember { ctx.getSharedPreferences("tvo_ui", android.content.Context.MODE_PRIVATE) }
                        var size by remember { mutableStateOf(sp.getFloat("sub_size", 1f)) }
                        var box by remember { mutableStateOf(sp.getBoolean("sub_box", false)) }
                        var color by remember { mutableStateOf(sp.getInt("sub_color", android.graphics.Color.WHITE)) }
                        val sizes = listOf("0.8" to "Petite", "1.0" to "Normale", "1.3" to "Grande", "1.6" to "Très grande")
                        val colors = listOf(android.graphics.Color.WHITE to "Blanc", 0xFFFFE000.toInt() to "Jaune", 0xFF00E5FF.toInt() to "Cyan", 0xFF7CFF6B.toInt() to "Vert")
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.fillMaxWidth().height(110.dp).clip(SquircleShape(18.dp))
                                .background(Brush.verticalGradient(listOf(Color(0xFF2A3350), Color(0xFF0E1426)))), contentAlignment = Alignment.BottomCenter) {
                                Text("Voici l'aspect de tes sous-titres", Modifier.padding(bottom = 14.dp).clip(RoundedCornerShape(6.dp))
                                    .background(if (box) Color(0xB3000000) else Color.Transparent).padding(horizontal = 10.dp, vertical = 3.dp),
                                    fontSize = (17 * size).sp, fontWeight = FontWeight.SemiBold, color = Color(color),
                                    style = androidx.compose.ui.text.TextStyle(shadow = if (box) null else androidx.compose.ui.graphics.Shadow(Color.Black, androidx.compose.ui.geometry.Offset(2f, 2f), 4f)))
                            }
                            SettingRow("Taille", "Plus grand si tu es loin de l'écran.", sizes, "%.1f".format(java.util.Locale.US, size)) { k -> size = k.toFloat(); sp.edit().putFloat("sub_size", size).apply() }
                            SettingRow("Couleur du texte", "Le jaune est souvent plus facile à lire.", colors.map { it.first.toString() to it.second }, color.toString()) { k -> color = k.toInt(); sp.edit().putInt("sub_color", color).apply() }
                            SettingRow("Fond noir derrière le texte", "Aide à lire sur les scènes très claires.", listOf("0" to "Sans fond", "1" to "Avec fond"), if (box) "1" else "0") { k -> box = k == "1"; sp.edit().putBoolean("sub_box", box).apply() }
                            var edge by remember { mutableStateOf(sp.getInt("sub_edge", 0)) }
                            var pos by remember { mutableStateOf(sp.getInt("sub_pos", 1)) }
                            var lang by remember { mutableStateOf(sp.getString("sub_lang", "fr") ?: "fr") }
                            SettingRow("Contour du texte", "Ombre douce, contour net ou rien.", listOf("0" to "Ombre", "1" to "Contour", "2" to "Aucun"), edge.toString()) { k -> edge = k.toInt(); sp.edit().putInt("sub_edge", edge).apply() }
                            SettingRow("Position", "Remonte les sous-titres s'ils sont coupés par le bas de l'écran.", listOf("0" to "Tout en bas", "1" to "Normale", "2" to "Plus haut", "3" to "Haute"), pos.toString()) { k -> pos = k.toInt(); sp.edit().putInt("sub_pos", pos).apply() }
                            SubHeading("Langue")
                            SettingRow("Langue préférée", "Choisie automatiquement quand le film la propose (fichier ou add-on de sous-titres).",
                                listOf("fr" to "Français", "en" to "Anglais", "es" to "Espagnol", "de" to "Allemand", "it" to "Italien", "off" to "Aucun"), lang) { k -> lang = k; sp.edit().putString("sub_lang", k).apply() }
                            val subAddons = addons.filter { ad -> ad.manifest.resources.any { it.name == "subtitles" } }
                            SubHeading("Sources de sous-titres (add-ons)")
                            Text(if (subAddons.isEmpty()) "Aucun add-on de sous-titres. Ajoutes-en un dans Add-ons (OpenSubtitles est gratuit)."
                                else if (subAddons.size == 1) "Une seule source : ${subAddons[0].manifest.name}."
                                else "Le n° 1 est proposé en premier dans le lecteur. Monte celui que tu préfères.", fontSize = 13.sp, color = TvoColors.Muted)
                            subAddons.forEachIndexed { i, a ->
                                Row(Modifier.fillMaxWidth().clip(SquircleShape(14.dp)).background(Color.White.copy(alpha = if (i == 0) 0.09f else 0.05f))
                                    .padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text("${i + 1}", Modifier.size(30.dp).clip(SquircleShape(9.dp)).background(if (i == 0) TvoColors.Blue else Color.White.copy(alpha = 0.10f)).padding(top = 5.dp),
                                        fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                    Column(Modifier.weight(1f)) {
                                        Text(a.manifest.name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TvoColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(if (i == 0) "Prioritaire" else "Ensuite", fontSize = 12.sp, color = if (i == 0) TvoColors.Cyan else TvoColors.Muted)
                                    }
                                    // On échange sa place avec la source de sous-titres voisine
                                    if (i > 0) AddonAction("Monter", Icons.Default.KeyboardArrowUp, {
                                        store.moveAddon(a.url, addons.indexOf(subAddons[i - 1]) - addons.indexOf(a)) }, iconOnly = true)
                                    if (i < subAddons.size - 1) AddonAction("Descendre", Icons.Default.KeyboardArrowDown, {
                                        store.moveAddon(a.url, addons.indexOf(subAddons[i + 1]) - addons.indexOf(a)) }, iconOnly = true)
                                }
                            }
                        }
                    }
                }
                "rangees" -> { item {
                    Column(Modifier.fillMaxWidth().clip(SquircleShape(18.dp)).background(Color.White.copy(alpha = 0.05f)).padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Se règle sur le téléphone ou l'ordinateur", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
                        Text("Dans TVO sur ton téléphone ou ton ordinateur : Réglages › Rangées des pages. Tu choisis les rangées des pages Films et Séries, tu en ajoutes, tu en retires et tu changes leur ordre. La télé se met à jour toute seule.",
                            fontSize = 15.sp, lineHeight = 21.sp, color = TvoColors.Muted)
                    }
                } }
                "addons" -> {
                    item { TvoButton("Ajouter un add-on", nav.addAddon, icon = Icons.Default.Add, primary = true) }
                    // Liste à plat, sans titres de catégories : streaming d'abord, puis sous-titres, chaînes, catalogues
                    listOf("Streaming", "Sous-titres", "Chaînes TV", "Catalogues", "Autres").forEach { cat ->
                        addons.filter { it.category() == cat }.forEach { a -> item(key = "ad-${a.url}") { AddonRow(a, addons.indexOf(a)) } }
                    }
                }
                else -> {
                    item {
                        Row(Modifier.fillMaxWidth().clip(SquircleShape(18.dp)).background(Color.White.copy(alpha = 0.05f)).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("TVO ${BuildConfig.VERSION_NAME}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
                                Text(updateMsg ?: "Vérifie s'il existe une nouvelle version.", fontSize = 13.sp, color = if (updateMsg != null) TvoColors.Cyan else TvoColors.Muted)
                            }
                            release?.let { r -> TvoButton("Installer ${r.versionName}", {
                                scope.launch {
                                    updateMsg = "Téléchargement…"
                                    updateMsg = runCatching {
                                        val f = Updater.download(ctx, r.apkUrl) { p -> updateMsg = "Téléchargement ${(p * 100).toInt()} %" }
                                        Updater.install(ctx, f) ?: "Installation lancée."
                                    }.getOrElse { "Échec du téléchargement : ${it.message}" }
                                }
                            }, primary = true) } ?: TvoButton("Rechercher", {
                                updateMsg = "Recherche…"
                                scope.launch {
                                    release = Updater.check()
                                    updateMsg = if (release == null) "TVO est à jour." else "Version ${release!!.versionName} disponible."
                                }
                            }, icon = Icons.Default.Refresh)
                        }
                    }
                    item { SubHeading("Titres et résumés en français (TMDB)") }
                    item { TmdbBlock(nav) }
                    item { Text("TVO réunit tes catalogues et tes add-ons dans une seule appli. Elle n'héberge aucun contenu.", Modifier.padding(top = 8.dp), fontSize = 13.sp, color = TvoColors.Muted) }
                }
            }
        }
        }
    }
}

/** Petit titre de groupe dans un panneau de réglages (sobre, en capitales). */
@Composable
private fun SubHeading(t: String) = Text(t.uppercase(), Modifier.padding(top = 12.dp, bottom = 2.dp), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, color = Color.White.copy(alpha = 0.5f))

/** Ligne de réglage : nom + explication à gauche, valeur à droite (‹ valeur ›). OK passe à la valeur suivante. */
@Composable
private fun SettingRow(title: String, desc: String, options: List<Pair<String, String>>, current: String, onPick: (String) -> Unit) {
    val i = options.indexOfFirst { it.first == current }.coerceAtLeast(0)
    Surface(
        onClick = { onPick(options[(i + 1) % options.size].first) },
        modifier = Modifier.fillMaxWidth(),
        shape = ClickableSurfaceDefaults.shape(SquircleShape(16.dp)),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.01f),
        border = ClickableSurfaceDefaults.border(border = androidx.tv.material3.Border(androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.07f)), shape = SquircleShape(16.dp))),
        colors = ClickableSurfaceDefaults.colors(containerColor = Color.White.copy(alpha = 0.06f), contentColor = TvoColors.Text,
            focusedContainerColor = Color.White, focusedContentColor = Color.Black),
    ) {
        Row(Modifier.padding(horizontal = 22.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(desc, Modifier.padding(top = 2.dp), fontSize = 13.sp, lineHeight = 17.sp, maxLines = 4, color = androidx.tv.material3.LocalContentColor.current.copy(alpha = 0.62f))
            }
            Spacer(Modifier.width(18.dp))
            // Valeur actuelle dans une pastille, et un point par choix possible (OK passe au suivant).
            // Zone de valeur à largeur fixe (170 dp) : les pastilles forment une vraie colonne d'une ligne à l'autre.
            val onLight = androidx.tv.material3.LocalContentColor.current == Color.Black
            Column(Modifier.width(170.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(options[i].second, Modifier.clip(RoundedCornerShape(50)).background(if (onLight) TvoColors.Blue else Color.White.copy(alpha = 0.12f))
                    .padding(horizontal = 14.dp, vertical = 6.dp), fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color.White)
                if (options.size > 1) Row(Modifier.padding(top = 7.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    options.indices.forEach { k ->
                        Box(Modifier.size(width = if (k == i) 14.dp else 5.dp, height = 5.dp).clip(RoundedCornerShape(50))
                            .background(if (k == i) TvoColors.Blue else androidx.tv.material3.LocalContentColor.current.copy(alpha = 0.25f)))
                    }
                }
            }
        }
    }
}

@Composable
private fun Heading(t: String) = Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(width = 4.dp, height = 18.dp).clip(RoundedCornerShape(2.dp)).background(TvoColors.Blue))
    Spacer(Modifier.width(10.dp))
    Text(t.uppercase(), fontSize = 14.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.Bold, color = TvoColors.Muted)
}

/** Petit bouton d'action des add-ons : pilule compacte, toutes de la même hauteur, rouge pour « Retirer ». */
@Composable
private fun AddonAction(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit, danger: Boolean = false, iconOnly: Boolean = false) {
    Surface(
        onClick = onClick,
        modifier = if (iconOnly) Modifier.size(46.dp) else Modifier.height(46.dp),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (danger) Color(0x33FF4D5E) else Color.White.copy(alpha = 0.10f),
            contentColor = if (danger) Color(0xFFFF8A94) else TvoColors.Text,
            focusedContainerColor = Color.White, focusedContentColor = if (danger) Color(0xFFC62839) else Color.Black),
    ) {
        Row((if (iconOnly) Modifier.fillMaxSize() else Modifier.fillMaxHeight()).padding(horizontal = if (iconOnly) 0.dp else 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(if (iconOnly) 26.dp else 22.dp))
            if (!iconOnly) Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
        }
    }
}

/** Interrupteur « Activé / Désactivé » : pastille verte allumée ou grise éteinte. */
@Composable
private fun AddonSwitch(on: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.height(46.dp),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (on) Color(0x3322C55E) else Color.White.copy(alpha = 0.08f),
            contentColor = if (on) Color(0xFF6EE79A) else TvoColors.Muted,
            focusedContainerColor = Color.White, focusedContentColor = Color.Black),
    ) {
        // Largeur du texte seulement : il prenait toute la ligne et cachait Monter, Descendre, Actualiser et Retirer
        Row(Modifier.fillMaxHeight().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(11.dp).clip(RoundedCornerShape(50)).background(if (on) Color(0xFF22C55E) else Color(0xFF8A93AB)))
            Text(if (on) "Activé" else "Désactivé", fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
        }
    }
}

/** Icône d'un add-on : son logo sur fond clair, sinon l'icône du site de l'add-on, sinon une initiale sur dégradé sobre. */
@Composable
private fun AddonIcon(a: Addon) {
    val m = a.manifest
    val host = remember(a.url) { runCatching { java.net.URI(a.url).host }.getOrNull() }
    val hue = (m.name.hashCode().toLong().and(0xFFFF) % 360).toFloat()
    val ini = m.name.trim().take(1).uppercase().ifBlank { "?" }
    val monogram: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color.hsv(hue, 0.45f, 0.62f), Color.hsv((hue + 35f) % 360f, 0.55f, 0.38f)))), contentAlignment = Alignment.Center) {
            Text(ini, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
    val favicon = host?.let { "https://www.google.com/s2/favicons?domain=$it&sz=128" }
    Box(Modifier.size(44.dp).clip(SquircleShape(12.dp)).border(1.dp, Color.White.copy(alpha = 0.16f), SquircleShape(12.dp))) {
        val url = if (!m.logo.isNullOrBlank()) m.logo else favicon
        if (url == null) monogram() else coil.compose.SubcomposeAsyncImage(
            model = url, contentDescription = m.name, modifier = Modifier.fillMaxSize().background(Color(0xFF1B2238)).padding(5.dp),
            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
            loading = { monogram() }, error = {
                // Logo de l'add-on introuvable : icône officielle du site, sinon l'initiale
                if (favicon != null && url != favicon) coil.compose.SubcomposeAsyncImage(model = favicon, contentDescription = m.name, modifier = Modifier.fillMaxSize(),
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit, loading = { monogram() }, error = { monogram() })
                else monogram()
            })
    }
}

private val LocalSettingsMenu = androidx.compose.runtime.compositionLocalOf<FocusRequester> { FocusRequester.Default }

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun AddonRow(a: Addon, index: Int) {
    val store = Tvo.store
    val m = a.manifest
    val kinds = m.resources.map { it.name }.mapNotNull {
        when (it) { "catalog" -> "catalogues"; "meta" -> "fiches"; "stream" -> "vidéos"; "subtitles" -> "sous-titres"; else -> null }
    }.distinct()
    val prof by store.currentProfile.collectAsState()
    val enabled = prof?.off?.contains(m.id) != true
    val active = enabled && !a.off // interrupteur général + réglage du profil
    val shape = SquircleShape(20.dp)
    val menu = LocalSettingsMenu.current
    var open by rememberSaveable(a.url) { mutableStateOf(false) }
    // Une ligne par add-on ; OK l'ouvre pour voir ses réglages. ◀ : retour à la rubrique (partait sur « Ajouter un add-on »)
    Column(Modifier.fillMaxWidth().focusProperties { exit = { d -> if (d == androidx.compose.ui.focus.FocusDirection.Left) menu else FocusRequester.Default } }.then(Modifier.focusGroup())
        .clip(shape).background(Color(0xFF12172A)).border(1.dp, Color.White.copy(alpha = 0.12f), shape)) {
        Surface(
            onClick = { open = !open }, modifier = Modifier.fillMaxWidth(),
            shape = ClickableSurfaceDefaults.shape(shape), scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
            colors = ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, contentColor = TvoColors.Text, focusedContainerColor = Color.White, focusedContentColor = Color.Black),
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.alpha(if (active) 1f else 0.55f)) { AddonIcon(a) }
                Column(Modifier.weight(1f)) {
                    Text(m.name, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(kinds.joinToString(", ").ifEmpty { "Add-on" }, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = androidx.tv.material3.LocalContentColor.current.copy(alpha = 0.65f))
                }
                // État : vert = activé pour ce profil, gris = désactivé
                Box(Modifier.size(11.dp).clip(RoundedCornerShape(50)).background(if (active) Color(0xFF22C55E) else Color(0xFF8A93AB)))
                Text(if (active) "Activé" else "Désactivé", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                Icon(if (open) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, if (open) "Fermer" else "Ouvrir", Modifier.size(24.dp))
            }
        }
        if (open) Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (m.version.isNotBlank()) Text("Version ${m.version.removePrefix("v")}", fontSize = 13.sp, color = TvoColors.Muted)
            if (m.description.isNotBlank()) Text(m.description, fontSize = 15.sp, color = TvoColors.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (m.configurable && a.url.startsWith("http")) Text("Configurer depuis le téléphone : ${a.url}/configure", fontSize = 13.sp, color = Color(0xFF8FA2FF), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.08f)))
            // ◀ au bout d'une ligne : retour à la rubrique (la recherche automatique sautait sur la ligne d'à côté)
            val line = Modifier.fillMaxWidth().focusProperties { exit = { d -> if (d == androidx.compose.ui.focus.FocusDirection.Left) menu else FocusRequester.Default } }.then(Modifier.focusGroup())
            // Interrupteur général : désactivé = l'add-on n'est utilisé pour aucun profil (en plus du réglage par profil ci-dessous)
            Row(line, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("État général", Modifier.width(120.dp), fontSize = 14.sp, color = TvoColors.Muted) // même largeur que la ligne suivante : ◀ ne saute plus d'un interrupteur à l'autre
                AddonSwitch(!a.off) { store.setAddonOff(a.url, !a.off); Tvo.client.clearCaches() }
                if (a.off) Text("Désactivé pour tout le monde : il n'est pas utilisé.", fontSize = 13.sp, color = TvoColors.Muted)
            }
            Row(line, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                prof?.let { pr -> Text("Pour ${pr.name}", Modifier.width(120.dp), fontSize = 14.sp, color = TvoColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis); AddonSwitch(enabled) { store.setAddonForProfile(pr.id, m.id, !enabled); Tvo.client.clearCaches() } }
            }
            Row(line, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (index > 0) AddonAction("Monter", Icons.Default.KeyboardArrowUp, { store.moveAddon(a.url, -1) }, iconOnly = true)
                if (index < store.addons.value.size - 1) AddonAction("Descendre", Icons.Default.KeyboardArrowDown, { store.moveAddon(a.url, 1) }, iconOnly = true)
                if (a.url.startsWith("http")) {
                    val scope = rememberCoroutineScope()
                    AddonAction("Actualiser", Icons.Default.Refresh, iconOnly = true, onClick = { scope.launch { runCatching { Tvo.client.install(a.url) }.onSuccess { store.addAddon(it.copy(off = a.off)); Tvo.client.clearCaches() } } }) // garder l'interrupteur général après actualisation
                }
                // Deux appuis pour retirer : un seul OK de trop effaçait l'add-on
                var sure by remember(a.url) { mutableStateOf(false) }
                LaunchedEffect(sure) { if (sure) { delay(4000); sure = false } }
                AddonAction(if (sure) "Confirmer ?" else "Retirer", Icons.Default.Delete, { if (sure) store.removeAddon(a.url) else sure = true }, danger = true)
            }
        }
    }
}

// ---------------------------------------------------------------- Ajout d'add-on

@Composable
fun AddonAddScreen(onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    var text by rememberSaveable { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val firstKey = remember { FocusRequester() }
    val server = remember { RemoteInputServer { v -> text = v } }
    var port by remember { mutableStateOf<Int?>(null) }
    val ip = remember { RemoteInputServer.localIp() }
    DisposableEffect(Unit) { port = server.start(); onDispose { server.stop() } }
    val phoneUrl = if (ip != null && port != null) "http://$ip:$port" else null
    val qr = remember(phoneUrl) { phoneUrl?.let { RemoteInputServer.qr(it).asImageBitmap() } }

    fun install(url: String) {
        if (busy || url.isBlank()) return
        busy = true; msg = "Installation…"
        scope.launch {
            msg = runCatching { Tvo.client.install(url) }.fold(
                { a -> Tvo.store.addAddon(a); onDone(); null },
                { "Impossible d'installer : vérifie l'adresse (${it.message})." },
            )
            busy = false
        }
    }

    Column(Modifier.fillMaxSize().imageBackdrop(TvoColors.Blue).padding(horizontal = 48.dp, vertical = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // En haut : titre, adresse saisie et boutons
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Ajouter un add-on", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
            Box(Modifier.weight(1f).clip(SquircleShape(14.dp)).background(TvoColors.Surface).border(1.dp, Color.White.copy(alpha = 0.12f), SquircleShape(14.dp)).padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(text.ifEmpty { "https://…/manifest.json" }, fontSize = 18.sp, color = if (text.isEmpty()) TvoColors.Muted else TvoColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            TvoButton("Installer", { install(text) }, primary = true, icon = Icons.Default.Add)
            TvoButton("Annuler", onDone)
        }
        msg?.let { Text(it, fontSize = 15.sp, color = TvoColors.Cyan) }
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(36.dp)) {
            // À gauche : le clavier, large
            TvKeyboard(onKey = { text += it }, onBackspace = { text = text.dropLast(1) }, onClear = { text = "" }, url = true, firstKey = firstKey, fill = true, modifier = Modifier.weight(1f))
            // À droite, en bas : téléphone (QR code) et suggestions compatibles
            Column(Modifier.width(360.dp).fillMaxHeight()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (qr != null && phoneUrl != null) {
                        Image(qr, "QR code", Modifier.size(120.dp).clip(SquircleShape(10.dp)))
                        Column {
                            Text("Plus simple : depuis ton téléphone", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TvoColors.Text)
                            Text("Scanne le code (même Wi-Fi), colle l'adresse.", fontSize = 12.sp, color = TvoColors.Muted, modifier = Modifier.padding(top = 2.dp))
                            Text(phoneUrl, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TvoColors.Cyan, modifier = Modifier.padding(top = 4.dp))
                        }
                    } else {
                        Text("Connecte la TV au Wi-Fi pour utiliser le téléphone.", fontSize = 14.sp, color = TvoColors.Muted)
                    }
                }
                Text("Suggestions compatibles", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TvoColors.Text, modifier = Modifier.padding(top = 14.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(top = 8.dp, bottom = 12.dp)) {
                    app.tvo.tv.data.Suggestions.groups.forEach { (cat, why) ->
                        val list = app.tvo.tv.data.Suggestions.all.filter { it.category == cat }
                        if (list.isEmpty()) return@forEach
                        item { Column(Modifier.padding(top = 6.dp)) { Text(cat, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TvoColors.Cyan); Text(why, fontSize = 11.sp, color = TvoColors.Muted) } }
                        items(list, key = { it.url }) { sug ->
                            val installed = Tvo.store.addons.value.any { a -> a.url == sug.url.substringBefore("/manifest.json") || a.url == sug.url }
                            TvoButton(if (installed) "✓ ${sug.name}" else sug.name, { if (!installed) install(sug.url) }, Modifier.fillMaxWidth(), wide = true)
                        }
                    }
                }
            }
        }
    }
    LaunchedEffect(Unit) { delay(80); runCatching { firstKey.requestFocus() } }
}


@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun SyncBlock() {
    val status by app.tvo.tv.data.Sync.status.collectAsState()
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf<String?>(null) }
    var entering by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    val padFr = remember { FocusRequester() }
    var qrCode by remember { mutableStateOf<app.tvo.tv.data.Sync.LoginRequest?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().clip(SquircleShape(18.dp)).background(Color.White.copy(alpha = 0.06f)).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).clip(SquircleShape(16.dp)).background(TvoColors.Blue), contentAlignment = Alignment.Center) { Icon(Icons.Default.Refresh, null, Modifier.size(28.dp), tint = Color.White) }
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Text(if (status.isBlank()) "Pas encore synchronisé" else status, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
                Text("Ma liste, épisodes vus, profils et add-ons suivent ton compte sur tous tes appareils, automatiquement.", fontSize = 13.sp, color = TvoColors.Muted)
            }
        }
        SubHeading("Relier cette télé")
        // À la ligne quand ça ne tient pas : « Afficher un code » et « J'ai un code » étaient invisibles, écrasés hors du cadre
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TvoButton("Connexion rapide (QR code)", {
                code = null; entering = false; msg = null
                scope.launch { qrCode = app.tvo.tv.data.Sync.loginStart(); if (qrCode == null) msg = "Pas de connexion." }
            }, primary = true)
            TvoButton("Synchroniser maintenant", { scope.launch { app.tvo.tv.data.Sync.syncNow() } }, icon = Icons.Default.Refresh)
            TvoButton("Afficher un code", {
                entering = false; msg = null; qrCode = null
                scope.launch { code = app.tvo.tv.data.Sync.createCode(); if (code == null) msg = "Pas de connexion." }
            })
            TvoButton("J'ai un code", { code = null; qrCode = null; entering = true; typed = ""; msg = null })
        }
        qrCode?.let { req ->
            val c = req.code
            val bmp = remember(req) { app.tvo.tv.data.RemoteInputServer.qr("https://mansstyle59.github.io/VOoTV/connect/?code=$c&k=${req.key}", 420).asImageBitmap() }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                androidx.compose.foundation.Image(bmp, "QR code", Modifier.size(210.dp).clip(SquircleShape(12.dp)).background(Color.White).padding(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Scanne avec l'appareil photo du téléphone", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
                    Text("L'appli TVO s'ouvre et te demande de confirmer.\nOu dans TVO › Profil › Compte › Connecter une TV, saisis :", fontSize = 14.sp, color = TvoColors.Muted)
                    Text(c.chunked(3).joinToString(" "), fontSize = 40.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
                    Text("En attente du téléphone… (valable 10 minutes)", fontSize = 13.sp, color = TvoColors.Cyan)
                }
            }
            LaunchedEffect(req) {
                repeat(300) {
                    delay(2000)
                    if (app.tvo.tv.data.Sync.loginPoll(req)) { qrCode = null; msg = "TV connectée à ton compte ✓"; return@LaunchedEffect }
                }
                qrCode = null; msg = "Code expiré, recommence."
            }
        }
        code?.let {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Text(it.chunked(3).joinToString(" "), fontSize = 40.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
                Text("Sur le téléphone : Réglages › Synchronisation › J'ai un code.\nValable 10 minutes.", fontSize = 14.sp, color = TvoColors.Muted)
            }
        }
        if (entering) {
            Text(if (typed.isEmpty()) "Tape le code affiché sur l'autre appareil" else typed.chunked(3).joinToString(" "),
                fontSize = if (typed.isEmpty()) 15.sp else 32.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
            DigitPad({ d -> if (typed.length < 6) typed += d }, { typed = typed.dropLast(1) }, first = padFr)
            TvoButton("Relier", {
                if (typed.length == 6) scope.launch {
                    msg = "Liaison…"
                    msg = if (app.tvo.tv.data.Sync.claim(typed)) { entering = false; "Appareils reliés ✓" } else "Code invalide ou expiré."
                }
            }, primary = true)
            LaunchedEffect(Unit) { delay(80); runCatching { padFr.requestFocus() } }
        }
        msg?.let { Text(it, fontSize = 15.sp, color = TvoColors.Cyan) }
    }
}


@Composable
private fun TmdbBlock(nav: Nav) {
    val key by Tvo.store.tmdbKey.collectAsState()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(if (key == null) "Ajoute ta clé API TMDB (gratuite sur themoviedb.org) pour avoir les catalogues, titres, résumés, affiches et épisodes en français. Elle passe aussi sur ton téléphone grâce à la synchro."
            else "Clé TMDB active (…${key!!.takeLast(4)}). Catalogues et fiches en français.",
            fontSize = 14.sp, color = TvoColors.Muted, modifier = Modifier.width(760.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TvoButton(if (key == null) "Ajouter la clé TMDB" else "Changer la clé", nav.tmdbKey, primary = key == null)
            if (key != null) TvoButton("Retirer", { Tvo.store.setTmdbKey(null); Tvo.client.clearCaches() }, icon = Icons.Default.Delete)
        }
    }
}

@Composable
fun TmdbKeyScreen(onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    var text by rememberSaveable { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val firstKey = remember { FocusRequester() }
    val server = remember { RemoteInputServer { v -> text = v } }
    var port by remember { mutableStateOf<Int?>(null) }
    val ip = remember { RemoteInputServer.localIp() }
    DisposableEffect(Unit) { port = server.start(); onDispose { server.stop() } }
    val phoneUrl = if (ip != null && port != null) "http://$ip:$port" else null
    val qr = remember(phoneUrl) { phoneUrl?.let { RemoteInputServer.qr(it).asImageBitmap() } }

    fun save() {
        if (busy || text.isBlank()) return
        busy = true; msg = "Vérification de la clé…"
        scope.launch {
            val err = app.tvo.tv.data.Tmdb.test(text)
            if (err == null) { Tvo.store.setTmdbKey(text); Tvo.client.clearCaches(); onDone() } else msg = err
            busy = false
        }
    }

    Row(Modifier.fillMaxSize().imageBackdrop(TvoColors.Blue).padding(48.dp), horizontalArrangement = Arrangement.spacedBy(48.dp)) {
        Column(Modifier.weight(1f)) {
            Text("Clé API TMDB", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
            Text("Sur themoviedb.org : Paramètres › API. La « clé d'API » ou le « jeton d'accès en lecture » fonctionnent.",
                fontSize = 14.sp, color = TvoColors.Muted, modifier = Modifier.padding(top = 6.dp))
            Box(Modifier.padding(vertical = 16.dp).fillMaxWidth().clip(SquircleShape(12.dp)).background(TvoColors.Surface).padding(14.dp)) {
                Text(text.ifEmpty { "Colle ou tape ta clé" }, fontSize = 16.sp, color = if (text.isEmpty()) TvoColors.Muted else TvoColors.Text, maxLines = 3)
            }
            TvKeyboard(onKey = { text += it }, onBackspace = { text = text.dropLast(1) }, onClear = { text = "" }, url = true, firstKey = firstKey)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TvoButton("Enregistrer", { save() }, primary = true, icon = Icons.Default.Add)
                TvoButton("Annuler", onDone)
            }
            msg?.let { Text(it, Modifier.padding(top = 12.dp), fontSize = 15.sp, color = TvoColors.Cyan) }
        }
        Column(Modifier.width(340.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Plus simple : depuis ton téléphone", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = TvoColors.Text)
            if (qr != null && phoneUrl != null) {
                Image(qr, "QR code", Modifier.padding(vertical = 14.dp).size(220.dp).clip(SquircleShape(12.dp)))
                Text("Scanne ce code (même Wi-Fi) ou ouvre :", fontSize = 14.sp, color = TvoColors.Muted)
                Text(phoneUrl, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = TvoColors.Cyan)
            }
            Text("Ou ajoute la clé dans l'appli du téléphone : elle arrive ici par la synchro.", fontSize = 14.sp,
                color = TvoColors.Muted, modifier = Modifier.padding(top = 14.dp))
        }
    }
    LaunchedEffect(Unit) { delay(80); runCatching { firstKey.requestFocus() } }
}


@Composable
private fun HomeEditor() {
    val store = Tvo.store
    val raw by store.addons.collectAsState()
    val key by store.tmdbKey.collectAsState()
    val home by store.home.collectAsState()
    var tab by rememberSaveable { mutableStateOf("movie") }
    val all = remember(raw, key) { buildRows(app.tvo.tv.data.Tmdb.withTmdb(raw, key), null) }
    val ordered = remember(all, home) { all.sortedBy { r -> home.order.indexOf(r.key).let { if (it < 0) Int.MAX_VALUE else it } } }
    val shown = ordered.filter { it.cat.type == tab && it.key !in home.hidden }
    val off = ordered.filter { it.cat.type == tab && it.key in home.hidden }
    // Échange deux rangées de la même page, en gardant l'ordre global des autres
    fun move(k: String, d: Int) {
        val sub = shown.map { it.key }; val si = sub.indexOf(k); val sj = si + d
        if (si < 0 || sj !in sub.indices) return
        val keys = ordered.map { it.key }.toMutableList()
        val a1 = keys.indexOf(k); val a2 = keys.indexOf(sub[sj]); keys[a1] = sub[sj]; keys[a2] = k
        store.setHome(home.copy(order = keys))
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Chip("Page Films", tab == "movie", { tab = "movie" }, big = true)
            Chip("Page Séries", tab == "series", { tab = "series" }, big = true)
        }
        Heading("Rangées affichées · ${shown.size}")
        if (shown.isEmpty()) Text("Aucune rangée affichée sur cette page.", fontSize = 15.sp, color = TvoColors.Muted)
        shown.forEachIndexed { i, r ->
            Row(Modifier.fillMaxWidth().clip(SquircleShape(14.dp)).background(Color.White.copy(alpha = 0.05f)).padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${i + 1}", Modifier.size(28.dp).clip(SquircleShape(8.dp)).background(Color.White.copy(alpha = 0.08f)).padding(top = 4.dp),
                    fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TvoColors.Muted, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                SectionTitleText(r.title, Modifier.weight(1f))
                if (i > 0) AddonAction("Monter", Icons.Default.KeyboardArrowUp, { move(r.key, -1) }, iconOnly = true)
                if (i < shown.size - 1) AddonAction("Descendre", Icons.Default.KeyboardArrowDown, { move(r.key, 1) }, iconOnly = true)
                AddonAction("Retirer", Icons.Default.Close, { store.setHome(home.copy(hidden = home.hidden + r.key)) }, danger = true)
            }
        }
        if (off.isNotEmpty()) {
            Heading("À ajouter · ${off.size}")
            off.forEach { r ->
                Row(Modifier.fillMaxWidth().clip(SquircleShape(14.dp)).background(Color.White.copy(alpha = 0.03f)).padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionTitleText(r.title, Modifier.weight(1f), muted = true)
                    AddonAction("Ajouter", Icons.Default.Add, { store.setHome(home.copy(hidden = home.hidden - r.key)) })
                }
            }
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AddonAction("Tout afficher", Icons.Default.Refresh, { store.setHome(home.copy(hidden = emptyList())) })
            AddonAction("Ordre par défaut", Icons.Default.Refresh, { store.setHome(home.copy(order = emptyList())) })
        }
    }
}

/**
 * Barre de recherche TV : un bouton qui ressemble à un champ. OK l'ouvre et affiche le clavier du système
 * (Gboard / clavier de la télé, avec dictée vocale). « Rechercher » ou Retour referme le clavier.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun TvSearchBar(query: String, onChange: (String) -> Unit, focus: FocusRequester, status: String?, onSubmit: () -> Unit = {}) {
    // Champ toujours présent : la télécommande s'y pose, OK ouvre le clavier de la télé (Gboard, avec micro)
    var tf by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(query, androidx.compose.ui.text.TextRange(query.length))) }
    LaunchedEffect(query) { if (query != tf.text) tf = androidx.compose.ui.text.input.TextFieldValue(query, androidx.compose.ui.text.TextRange(query.length)) }
    var focused by remember { mutableStateOf(false) }
    // Le relâchement de l'OK qui a ouvert la page ne doit pas ouvrir le clavier : il faut un appui complet dans le champ
    var okPressed by remember { mutableStateOf(false) }
    val kb = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val view = androidx.compose.ui.platform.LocalView.current
    val fm = androidx.compose.ui.platform.LocalFocusManager.current
    fun openKeyboard() {
        kb?.show()
        // Certaines télés ignorent la demande Compose : on passe aussi par le service clavier d'Android
        view.postDelayed({ (view.context.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager)
            ?.showSoftInput(view, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT) }, 80)
    }
    val shape = SquircleShape(18.dp)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        androidx.compose.foundation.text.BasicTextField(
            value = tf, onValueChange = { tf = it; onChange(it.text) }, singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Color.White),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(if (focused) Color.White else Color.Transparent),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { kb?.hide(); onSubmit() }),
            modifier = Modifier.weight(1f).focusRequester(focus)
                .onFocusChanged { focused = it.isFocused }
                .onPreviewKeyEvent { e ->
                    val k = e.key
                    val ok = k == androidx.compose.ui.input.key.Key.DirectionCenter || k == androidx.compose.ui.input.key.Key.Enter || k == androidx.compose.ui.input.key.Key.NumPadEnter
                    when {
                        ok && e.type == androidx.compose.ui.input.key.KeyEventType.KeyUp -> { if (okPressed) { okPressed = false; openKeyboard() }; true }
                        ok -> { if (e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown) okPressed = true; true }
                        k == androidx.compose.ui.input.key.Key.DirectionDown && e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown -> { kb?.hide(); fm.moveFocus(androidx.compose.ui.focus.FocusDirection.Down) }
                        else -> false
                    }
                },
            decorationBox = { inner ->
                Row(Modifier.fillMaxWidth().clip(shape).background(Color.White.copy(alpha = if (focused) 0.18f else 0.10f))
                    .border(if (focused) 2.dp else 1.dp, if (focused) Color.White else Color.White.copy(alpha = 0.16f), shape)
                    .padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Search, null, Modifier.size(26.dp), tint = if (focused) Color.White else TvoColors.Muted)
                    Spacer(Modifier.width(14.dp))
                    Box(Modifier.weight(1f)) {
                        if (tf.text.isEmpty()) Text("Rechercher des films et des séries", fontSize = 22.sp, color = TvoColors.Muted, maxLines = 1)
                        inner()
                    }
                    if (focused) Text("OK pour écrire", fontSize = 13.sp, color = TvoColors.Muted)
                }
            },
        )
        if (query.isNotEmpty()) AddonAction("Effacer", Icons.Default.Close, { onChange("") }, iconOnly = true)
    }
    if (status != null) Text(status, Modifier.padding(start = 6.dp), fontSize = 15.sp, color = TvoColors.Muted)
}

@Composable
private fun SectionTitleText(t: String, modifier: Modifier, muted: Boolean = false) {
    // Pastilles 🟢 🟠 🔴 retirées du texte (la page des rangées reste sobre)
    val clean = t.trimStart().let { s -> listOf("🟢", "🟠", "🔴", "🟡", "🔵", "🟣", "⚪").firstOrNull { s.startsWith(it) }?.let { s.removePrefix(it).trim() } ?: s }
    Text(clean, modifier, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = if (muted) TvoColors.Muted else TvoColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
}


// ---------- AllDebrid : connexion par code PIN (saisi sur le téléphone), jours Premium restants.
// La clé reste sur cette télé uniquement (pas envoyée au serveur de synchronisation).
internal object AllDebrid {
    private const val API = "https://api.alldebrid.com"
    private fun http(url: String, post: String? = null, key: String? = null): kotlinx.serialization.json.JsonObject {
        val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 10_000
        if (key != null) c.setRequestProperty("Authorization", "Bearer $key")
        if (post != null) { c.requestMethod = "POST"; c.doOutput = true; c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded"); c.outputStream.use { it.write(post.toByteArray()) } }
        val txt = (if (c.responseCode in 200..299) c.inputStream else c.errorStream ?: c.inputStream).bufferedReader().use { it.readText() }
        return kotlinx.serialization.json.Json.parseToJsonElement(txt) as kotlinx.serialization.json.JsonObject
    }
    private fun kotlinx.serialization.json.JsonObject.o(k: String) = this[k] as? kotlinx.serialization.json.JsonObject
    private fun kotlinx.serialization.json.JsonObject.t(k: String) = (this[k] as? kotlinx.serialization.json.JsonPrimitive)?.content
    data class Pin(val pin: String, val check: String, val expiresIn: Int)
    data class User(val name: String, val premium: Boolean, val until: Long)
    class AuthError : Exception()
    suspend fun pin(): Pin? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching { http("$API/v4.1/pin/get").o("data")?.let { Pin(it.t("pin")!!, it.t("check")!!, it.t("expires_in")?.toIntOrNull() ?: 600) } }.getOrNull()
    }
    /** null = pas encore validé ; "" = code expiré/invalide ; sinon la clé. */
    suspend fun check(p: Pin): String? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val j = http("$API/v4/pin/check", "pin=${p.pin}&check=${p.check}")
            if (j.t("status") == "error") "" else j.o("data")?.let { d -> if (d.t("activated") == "true") d.t("apikey") else null }
        }.getOrNull()
    }
    suspend fun user(key: String): User = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val j = http("$API/v4/user", key = key)
        if (j.t("status") != "success") { if (j.o("error")?.t("code")?.startsWith("AUTH") == true) throw AuthError() else throw Exception() }
        val u = j.o("data")!!.o("user")!!
        User(u.t("username") ?: "Compte connecté", u.t("isPremium") == "true", (u.t("premiumUntil")?.toLongOrNull() ?: 0L) * 1000)
    }
}

@Composable
private fun AllDebridBlock() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("tvo_alldebrid", android.content.Context.MODE_PRIVATE) }
    var key by remember { mutableStateOf(prefs.getString("key", null)) }
    var pin by remember { mutableStateOf<AllDebrid.Pin?>(null) }
    var user by remember { mutableStateOf<AllDebrid.User?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableStateOf(0) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    fun save(k: String?) { prefs.edit().putString("key", k).apply(); key = k; user = null }
    LaunchedEffect(key, retry) {
        val k = key ?: return@LaunchedEffect
        err = null
        try { user = AllDebrid.user(k) } catch (e: AllDebrid.AuthError) { save(null); err = "Connexion expirée, reconnecte-toi." } catch (e: Exception) { err = "Impossible de joindre AllDebrid pour le moment." }
    }
    LaunchedEffect(pin) {
        val p = pin ?: return@LaunchedEffect
        val end = System.currentTimeMillis() + p.expiresIn * 1000L
        while (System.currentTimeMillis() < end) {
            kotlinx.coroutines.delay(5000)
            when (val r = AllDebrid.check(p)) { null -> {}; "" -> break; else -> { pin = null; save(r); return@LaunchedEffect } }
        }
        pin = null; err = "Code expiré, recommence."
    }
    Column(Modifier.width(620.dp).clip(SquircleShape(18.dp)).background(TvoColors.Surface).padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Logo officiel AllDebrid (icône du site), repli « AD » si l'image ne charge pas
            Box(Modifier.size(46.dp).clip(SquircleShape(12.dp)).background(Color(0xFFF5A623)), contentAlignment = Alignment.Center) {
                Text("AD", fontSize = 15.sp, fontWeight = FontWeight.Black, color = Color(0xFF111111))
                coil.compose.SubcomposeAsyncImage(model = "https://www.google.com/s2/favicons?domain=alldebrid.com&sz=128", contentDescription = "AllDebrid",
                    modifier = Modifier.matchParentSize(), error = {}, loading = {},
                    success = { val sc = this; Box(Modifier.matchParentSize().background(Color.White).padding(7.dp)) { sc.SubcomposeAsyncImageContent() } })
            }
            Spacer(Modifier.width(14.dp))
            Text("AllDebrid", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
        }
        val p = pin; val u = user
        when {
            p != null -> {
                Text("Sur ton téléphone, va sur alldebrid.com/pin et saisis ce code :", fontSize = 16.sp, color = TvoColors.Text)
                Text(p.pin, fontSize = 56.sp, fontWeight = FontWeight.Black, color = Color.White, letterSpacing = 12.sp)
                Text("En attente de ta validation…", fontSize = 14.sp, color = TvoColors.Muted)
                TvoButton("Annuler", { pin = null })
            }
            key == null -> {
                Text("Connecte ton compte AllDebrid pour voir tes jours Premium restants.", fontSize = 16.sp, color = TvoColors.Text)
                err?.let { Text(it, fontSize = 14.sp, color = Color(0xFFF59E0B)) }
                TvoButton("Connecter AllDebrid", { scope.launch { val r = AllDebrid.pin(); if (r == null) err = "AllDebrid ne répond pas, réessaie." else { err = null; pin = r } } }, primary = true)
            }
            u != null -> {
                val days = if (u.until > 0) maxOf(0L, (u.until - System.currentTimeMillis() + 86_399_999L) / 86_400_000L) else 0L
                val col = if (!u.premium || days <= 3) Color(0xFFEF4444) else if (days <= 15) Color(0xFFF59E0B) else Color(0xFF22C55E)
                Text(u.name, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
                if (u.premium) Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("$days", fontSize = 48.sp, fontWeight = FontWeight.Black, color = col)
                    Text(if (days > 1) "jours Premium restants" else "jour Premium restant", Modifier.padding(bottom = 8.dp), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = TvoColors.Text)
                } else Text("Pas d'abonnement Premium actif", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = col)
                if (u.premium && u.until > 0) Text("Jusqu'au " + java.text.SimpleDateFormat("d MMMM yyyy", java.util.Locale.FRENCH).format(java.util.Date(u.until)), fontSize = 15.sp, color = TvoColors.Muted)
                TvoButton("Déconnecter AllDebrid", { save(null) })
            }
            else -> {
                Text(err ?: "Chargement…", fontSize = 16.sp, color = TvoColors.Muted)
                if (err != null) TvoButton("Réessayer", { retry++ })
            }
        }
    }
}


internal val TV_ICONS = listOf("classique" to "Classique", "turquoise" to "Turquoise", "nuit" to "Nuit", "clair" to "Clair", "noel" to "Noël", "or" to "Or")

/** Active l'icône choisie (alias d'activité) et désactive les autres, sans fermer l'appli. */
internal fun setTvIcon(ctx: android.content.Context, key: String) {
    val pm = ctx.packageManager
    // On active d'abord la nouvelle : l'appli reste toujours visible sur l'écran d'accueil
    val order = TV_ICONS.map { it.first }.sortedBy { if (it == key) 0 else 1 }
    for (k in order) {
        val cn = android.content.ComponentName(ctx, "app.tvo.tv.Icon_$k")
        val st = if (k == key) android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED else android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        runCatching { pm.setComponentEnabledSetting(cn, st, android.content.pm.PackageManager.DONT_KILL_APP) }
    }
}

@Composable
private fun IconChoice(key: String, label: String, on: Boolean, onClick: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val res = remember(key) { ctx.resources.getIdentifier("banner_$key", "drawable", ctx.packageName) }
    Surface(onClick = onClick, shape = ClickableSurfaceDefaults.shape(SquircleShape(14.dp)),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
        border = ClickableSurfaceDefaults.border(
            border = androidx.tv.material3.Border(androidx.compose.foundation.BorderStroke(if (on) 3.dp else 0.dp, if (on) TvoColors.Blue else Color.Transparent), shape = SquircleShape(14.dp)),
            focusedBorder = androidx.tv.material3.Border(androidx.compose.foundation.BorderStroke(3.dp, Color.White), shape = SquircleShape(14.dp))),
        colors = ClickableSurfaceDefaults.colors(containerColor = TvoColors.Surface, focusedContainerColor = TvoColors.Surface2)) {
        Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (res != 0) androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(res), label,
                Modifier.width(160.dp).height(90.dp).clip(SquircleShape(10.dp)), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            Spacer(Modifier.height(6.dp))
            Text((if (on) "✓ " else "") + label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TvoColors.Text)
        }
    }
}

/** Tous les studios : même page que « Plateformes ». */
@Composable
private fun StudiosGrid(type: String, nav: Nav) {
    var loading by remember { mutableStateOf(true) }
    val studios by produceState<List<app.tvo.tv.data.Tmdb.StudioRef>>(emptyList()) { value = app.tvo.tv.data.Tmdb.studios(); loading = false }
    val firstFr = remember { FocusRequester() }
    var pageFocus by remember { mutableStateOf(false) }
    // Au retour d'un studio, on retrouve le sien ; sinon le premier
    LaunchedEffect(studios.isNotEmpty()) { if (studios.isEmpty()) return@LaunchedEffect; delay(150); repeat(8) { if (FocusMemory.pending) delay(150) }; delay(60); if (!pageFocus) runCatching { firstFr.requestFocus() } }
    Column(Modifier.fillMaxSize().onFocusChanged { pageFocus = it.hasFocus }.padding(start = 30.dp, top = 30.dp, end = 30.dp)) {
        Column(Modifier.padding(start = 16.dp, bottom = 6.dp)) {
            Text("PARCOURIR", fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, color = TvoColors.Cyan)
            Text("Studios", fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Text(if (studios.isNotEmpty()) "${studios.size} studios" else if (loading) "Chargement…" else "Les studios ne sont pas joignables pour le moment.", Modifier.padding(top = 2.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.82f))
        }
        LazyVerticalGrid(GridCells.Fixed(3), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            itemsIndexed(studios, key = { _, s -> s.key }) { i, s ->
                MakerTile(s.key, s.name, s.logo, type, Modifier.fillMaxWidth().then(if (i == 0) Modifier.focusRequester(firstFr) else Modifier)) { nav.openGenre(type, "${s.key}:${s.name}") }
            }
        }
    }
}

/** Page « Toutes les plateformes » : grille de logos cliquables (ouvre le catalogue de la plateforme). */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun PlatformsGrid(type: String, nav: Nav) {
    val platforms = rememberAllPlatforms(false).sortedBy { it.first.second.lowercase() }
    val fresh by produceState<Map<String, String>>(emptyMap(), platforms) {
        value = if (app.tvo.tv.data.Tmdb.enabled) {
            app.tvo.tv.data.Tmdb.providerBackdrops(platforms.map { it.first.first })
        } else emptyMap()
    }
    val firstFr = remember { FocusRequester() }
    var pageFocus by remember { mutableStateOf(false) }
    // Au retour d'une plateforme, on retrouve la sienne ; sinon la première
    LaunchedEffect(Unit) { delay(150); repeat(8) { if (FocusMemory.pending) delay(150) }; delay(60); if (!pageFocus) runCatching { firstFr.requestFocus() } }
    Column(Modifier.fillMaxSize().onFocusChanged { pageFocus = it.hasFocus }.padding(start = 30.dp, top = 30.dp, end = 30.dp)) {
        Column(Modifier.padding(start = 16.dp, bottom = 6.dp)) {
            Text("PARCOURIR", fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, color = TvoColors.Cyan)
            Text("Plateformes", fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Text("${platforms.size} plateformes en France", Modifier.padding(top = 2.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.82f))
        }
        androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
            columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(4),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            itemsIndexed(platforms) { pi, (pl, logo) ->
                val (id, name, color) = pl
                val backdrop = fresh[id] ?: PROV_BG[id]
                val shape = SquircleShape(14.dp)
                Surface(
                    onClick = { FocusMemory.remember("prov", id); nav.openGenre(type, "prov:$id") },
                    modifier = Modifier.height(150.dp).restoreFocus("prov", id).then(if (pi == 0) Modifier.focusRequester(firstFr) else Modifier),
                    shape = ClickableSurfaceDefaults.shape(shape),
                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
                    border = ClickableSurfaceDefaults.border(focusedBorder = androidx.tv.material3.Border(androidx.compose.foundation.BorderStroke(3.dp, Color.White), shape = shape)),
                    colors = ClickableSurfaceDefaults.colors(containerColor = Color(color), focusedContainerColor = Color(color)),
                ) {
                    Box(Modifier.fillMaxSize()) {
                        if (backdrop != null) {
                            coil.compose.AsyncImage(
                                app.tvo.tv.ui.TMDB_IMG + "w1280" + backdrop,
                                name,
                                Modifier.fillMaxSize(),
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            )
                        }
                        Box(Modifier.fillMaxSize().background(
                            Brush.verticalGradient(0f to Color(0x33000000), 0.42f to Color(0x55000000), 1f to Color(0xDD000000))
                        ))
                        coil.compose.AsyncImage(
                            app.tvo.tv.ui.TMDB_IMG + "w300" + logo,
                            name,
                            Modifier.align(Alignment.Center).fillMaxWidth(0.78f).height(82.dp).padding(8.dp),
                            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                        )
                        Text(
                            name,
                            Modifier.align(Alignment.BottomCenter).padding(horizontal = 10.dp, vertical = 9.dp),
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
