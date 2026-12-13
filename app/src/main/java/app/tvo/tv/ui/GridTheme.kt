package app.tvo.tv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import app.tvo.tv.Tvo
import app.tvo.tv.data.MetaPreview
import app.tvo.tv.data.Profile
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Interface « Grille » (réglage Apparence > Interface) : barre du haut, grande affiche à gauche, tuiles à droite.
 * Palette violette commune : fond indigo, accent violet (voir TvoColors, qui suit UiStyle.grid).
 */
/** Accent : violet en interface Grille, sinon la couleur du profil. */
private val gAccent: Color get() = if (UiStyle.grid) Color(UiStyle.PURPLE) else TvoColors.Blue

object UiStyle {
    var grid by mutableStateOf(false)
    const val PURPLE = 0xFF7C5CFF
}

val GridBarHeight = 68.dp

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
/** Barre du haut : sections à gauche, heure et date, recherche, réglages et profil à droite. */
@Composable
fun GridTopBar(current: Section, profile: Profile?, onSelect: (Section) -> Unit, onProfile: () -> Unit, kidsOnly: Boolean, modifier: Modifier = Modifier, contentFr: androidx.compose.ui.focus.FocusRequester? = null) {
    var barHasFocus by remember { mutableStateOf(false) }
    BackHandler(enabled = barHasFocus) { runCatching { contentFr?.requestFocus() } }
    val currentFr = remember { FocusRequester() }
    val tabs = if (kidsOnly) listOf(Section.KIDS, Section.LIST) else Section.entries.filter { it.inRail && it != Section.LIVE }
    val time by produceState("") {
        while (true) {
            val d = java.util.Date()
            value = java.text.SimpleDateFormat("HH:mm", java.util.Locale.FRANCE).format(d) + "|" +
                java.text.SimpleDateFormat("EEEE d MMMM", java.util.Locale.FRANCE).format(d).uppercase()
            delay(20_000)
        }
    }
    Row(
        modifier.fillMaxWidth().height(GridBarHeight).background(Color(0xFF0B0820)).onFocusChanged { barHasFocus = it.hasFocus }
            .padding(horizontal = 48.dp).focusProperties { enter = { currentFr } },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TvoLogo(Modifier.height(26.dp))
        Spacer(Modifier.width(30.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            tabs.forEach { s ->
                val on = s == current
                Surface(
                    onClick = { onSelect(s) },
                    modifier = if (on) Modifier.focusRequester(currentFr) else Modifier,
                    shape = ClickableSurfaceDefaults.shape(SquircleShape(8.dp)),
                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = Color.Transparent, contentColor = if (on) Color.White else Color(0xFF9A93C8),
                        focusedContainerColor = gAccent, focusedContentColor = Color.White,
                    ),
                ) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(s.label.uppercase(), fontSize = 14.sp, letterSpacing = 1.4.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium)
                        Box(Modifier.padding(top = 4.dp).size(width = 20.dp, height = 3.dp).clip(SquircleShape(2.dp))
                            .background(if (on) gAccent else Color.Transparent))
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        val parts = time.split("|")
        if (parts.size == 2) Column(horizontalAlignment = Alignment.End) {
            Text(parts[0], fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text(parts[1], fontSize = 10.sp, letterSpacing = 1.sp, color = Color(0xFF9A93C8))
        }
        Spacer(Modifier.width(20.dp))
        RoundIconButton(Icons.Default.Search, "Recherche", if (current == Section.SEARCH) Modifier.focusRequester(currentFr) else Modifier) { onSelect(Section.SEARCH) }
        Spacer(Modifier.width(8.dp))
        if (Tvo.store.isAdmin(profile)) RoundIconButton(Icons.Default.Settings, "Réglages", if (current == Section.SETTINGS) Modifier.focusRequester(currentFr) else Modifier) { onSelect(Section.SETTINGS) }
        Spacer(Modifier.width(12.dp))
        if (profile != null) Surface(
            onClick = onProfile, modifier = Modifier.size(38.dp),
            shape = ClickableSurfaceDefaults.shape(SquircleShape(10.dp)),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
            colors = ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, focusedContainerColor = Color.Transparent),
            border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(2.dp, Color.White), shape = SquircleShape(10.dp))),
        ) { Avatar(profile.name, profile.color, 38.dp, icon = profile.icon) }
    }
}

private class GridTile(val label: String, val image: String?, val onClick: () -> Unit)

/** Accueil « Grille » : affiche à la une à gauche (qui change toute seule), tuiles de rubriques à droite. */
@Composable
fun GridHome(nav: Nav, inset: androidx.compose.ui.unit.Dp = 0.dp, go: (Section) -> Unit) {
    val scope = rememberCoroutineScope()
    val library by Tvo.store.library.collectAsState()
    val progress by Tvo.store.progress.collectAsState()
    val epoch = Tvo.refreshEpoch.intValue
    val top by produceState<List<MetaPreview>>(emptyList(), epoch) {
        for (attempt in 0 until 6) {
            val t = runCatching { app.tvo.tv.data.Tmdb.top10(null) }.getOrNull().orEmpty().filter { it.background != null || it.poster != null }
            if (t.isNotEmpty()) { value = t; return@produceState }
            delay(2000L + attempt * 2000L)
        }
    }
    val popular by produceState<List<MetaPreview>>(emptyList(), epoch) { value = runCatching { app.tvo.tv.data.Tmdb.top10(null, 20) }.getOrDefault(emptyList()) }
    val movies by produceState<List<MetaPreview>>(emptyList(), epoch) { value = runCatching { app.tvo.tv.data.Tmdb.trending("movie") }.getOrDefault(emptyList()) }
    val shows by produceState<List<MetaPreview>>(emptyList(), epoch) { value = runCatching { app.tvo.tv.data.Tmdb.trending("series") }.getOrDefault(emptyList()) }
    val cont = remember(progress) { Tvo.store.continueWatching(progress) }

    var idx by remember { mutableStateOf(0) }
    LaunchedEffect(top.size) { while (top.size > 1) { delay(9000); idx = (idx + 1) % top.size } }
    val hero = top.getOrNull(idx)
    // Charge d'avance l'affiche suivante : le fondu enchaîné est alors immédiat, sans trou
    val hctx = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(idx, top) {
        top.getOrNull((idx + 1) % top.size.coerceAtLeast(1))?.let { heroImage(it.background ?: it.poster) }?.let {
            coil.Coil.imageLoader(hctx).enqueue(coil.request.ImageRequest.Builder(hctx).data(it).build())
        }
    }

    // Liste plein écran ouverte depuis une tuile (Retour la referme)
    var pageLabel by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var page by remember { mutableStateOf<Pair<String, List<MetaPreview>>?>(null) }
    BackHandler(enabled = page != null) { page = null; pageLabel = null }
    // Au retour, le focus revient sur la tuile qui avait ouvert la page (et non au hasard)
    var lastTile by remember { mutableStateOf(-1) }
    val tileFr = remember { List(12) { FocusRequester() } }
    LaunchedEffect(page) { if (page == null && lastTile >= 0) { delay(200); runCatching { tileFr[lastTile].requestFocus() } } }

    fun img(m: MetaPreview?) = m?.let { heroImage(it.background ?: it.poster) }
    val tiles = listOf(
        GridTile("Les plus populaires", img(top.getOrNull(1))) { pageLabel = "Les plus populaires"; page = "Les plus populaires" to popular.ifEmpty { top } },
        GridTile("Films du moment", img(movies.firstOrNull())) { pageLabel = "Films du moment"; page = "Films du moment" to movies },
        GridTile("Séries du moment", img(shows.firstOrNull())) { pageLabel = "Séries du moment"; page = "Séries du moment" to shows },
        GridTile("Films", img(top.firstOrNull { it.type == "movie" } ?: movies.getOrNull(1))) { go(Section.MOVIES) },
        GridTile("Séries", img(top.firstOrNull { it.type == "series" } ?: shows.getOrNull(1))) { go(Section.SERIES) },
        GridTile("Ma liste", library.firstOrNull()?.let { heroImage(it.background ?: it.poster) } ?: img(top.getOrNull(2))) { go(Section.LIST) },
        GridTile("Reprendre", cont.firstOrNull()?.let { heroImage(it.background ?: it.poster) } ?: img(top.getOrNull(3))) {
            pageLabel = "Reprendre"; page = "Reprendre" to cont.map { MetaPreview(it.metaId, it.type, it.name, it.poster, it.background) }
        },
        GridTile("Recherche", img(top.lastOrNull())) { go(Section.SEARCH) },
    )

    // Retour d'une fiche : rouvrir la page de tuile quittée
    LaunchedEffect(tiles.map { it.label }, pageLabel) { val l = pageLabel; if (page == null && l != null) tiles.firstOrNull { it.label == l }?.onClick?.invoke() }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        // Les tuiles se resserrent si la place manque (menu à gauche en mode classique)
        val tileW = ((maxWidth - inset - 44.dp - 48.dp - 330.dp - 36.dp - 24.dp) / 3).coerceIn(104.dp, 176.dp)
        // Affiche à la une : fondue vers la droite et vers le bas dans le fond indigo
        Box(Modifier.fillMaxHeight().fillMaxWidth(0.66f).align(Alignment.TopStart)
            .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(Brush.horizontalGradient(0f to Color.Black, 0.55f to Color.Black.copy(alpha = 0.8f), 1f to Color.Transparent),
                    blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
                drawRect(Brush.verticalGradient(0.5f to Color.Black, 1f to Color.Transparent), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
            }) {
            val u = hero?.let { heroImage(it.background ?: it.poster) }
            androidx.compose.animation.Crossfade(u, Modifier.fillMaxSize(), animationSpec = androidx.compose.animation.core.tween(700), label = "hero") { x ->
                if (x != null) AsyncImage(x, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
            }
        }
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to TvoColors.Bg.copy(alpha = 0.6f), 0.45f to Color.Transparent)))

        // Texte et boutons de l'affiche (retirés quand une page est ouverte : sinon ils gardent le focus de la télécommande)
        if (page == null) Column(Modifier.align(Alignment.BottomStart).enterFade("hero").padding(start = inset + 48.dp, bottom = 56.dp).width(330.dp)) {
            // Le texte change en fondu avec l'affiche (plus de titres superposés) ; les boutons restent en place
            androidx.compose.animation.Crossfade(hero, Modifier.fillMaxWidth(), animationSpec = androidx.compose.animation.core.tween(380), label = "heroText") { h ->
                if (h != null) Column {
                    Text("TENDANCE", fontSize = 12.sp, letterSpacing = 2.sp, color = if (UiStyle.grid) Color(0xFFB9A8FF) else TvoColors.Cyan, fontWeight = FontWeight.SemiBold)
                    Text(h.name.uppercase(), Modifier.padding(top = 6.dp), fontSize = 32.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold,
                        color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val meta = listOfNotNull(h.genres.take(3).takeIf { it.isNotEmpty() }?.joinToString(", ") { genreLabel(it) },
                        h.releaseInfo?.takeIf { it.isNotBlank() }, h.imdbRating?.takeIf { it.isNotBlank() }?.let { "★ $it" }).joinToString("  ·  ")
                    if (meta.isNotBlank()) Text(meta.uppercase(), Modifier.padding(top = 8.dp), fontSize = 11.sp, letterSpacing = 1.sp, color = Color(0xFFC9C3EE), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (hero != null) {
                Row(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GridButton("REGARDER", true) { if (hero.type == "movie") nav.openStreams("movie", hero.id, hero.id) else nav.openMeta(hero) }
                    GridButton("PLUS D'INFOS", false) { nav.openMeta(hero) }
                }
            }
        }

        // Tuiles : 3 colonnes
        if (page == null) Column(Modifier.align(Alignment.CenterEnd).enterFade("tiles").padding(end = 44.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            tiles.chunked(3).forEachIndexed { r, row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEachIndexed { c, t ->
                        val i = r * 3 + c
                        GridTileView(GridTile(t.label, t.image) { lastTile = i; t.onClick() }, Modifier.width(tileW).focusRequester(tileFr[i]))
                    }
                }
            }
        }

        // Heure en haut à droite, en interface classique (en Grille, elle est dans la barre du haut)
        if (!UiStyle.grid && page == null) TopClock(Modifier.align(Alignment.TopEnd).padding(top = 28.dp, end = 48.dp))

        val p = page
        if (p != null) Column(Modifier.fillMaxSize().enterFade(p.first).imageBackdrop(TvoColors.Blue, p.second.firstOrNull()?.let { heroImage(it.background ?: it.poster) }).padding(top = 18.dp)) {
            // En-tête de la page : titre, nombre de titres et rappel du bouton Retour
            Row(Modifier.padding(start = inset + 48.dp, end = 48.dp, top = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.Bottom) {
                Text(p.first, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color.White)
                if (p.second.isNotEmpty()) Text("  ${p.second.size} titre${if (p.second.size > 1) "s" else ""}", fontSize = 15.sp, color = TvoColors.Muted)
                Spacer(Modifier.weight(1f))
                Text("Retour pour revenir à l'accueil", fontSize = 13.sp, color = TvoColors.Muted)
            }
            if (p.second.isEmpty()) Text(if (p.first == "Reprendre") "Rien à reprendre pour l'instant : lance un film ou une série, il apparaîtra ici." else "Rien à afficher pour l'instant.", Modifier.padding(start = inset + 48.dp), fontSize = 15.sp, color = Color(0xFF9A93C8))
            else if (p.first == "Reprendre") {
                // Reprendre : cartes paysage avec la barre de progression, OK relance là où on s'était arrêté
                val ctx = androidx.compose.ui.platform.LocalContext.current
                val firstCard = remember(p.first) { androidx.compose.ui.focus.FocusRequester() }
                LaunchedEffect(p.first) { delay(120); runCatching { firstCard.requestFocus() } }
                LazyVerticalGrid(GridCells.Adaptive(250.dp), contentPadding = PaddingValues(start = inset + 48.dp, end = 48.dp, top = 8.dp, bottom = 48.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    itemsIndexed(cont, key = { _, c -> c.metaId + c.videoId }) { i, c ->
                        WideCard(
                            image = c.background ?: c.poster, title = c.name,
                            subtitle = (if (c.season != null) "S${c.season} : É${c.episode} · " else "") + "reste ${((c.duration - c.position) / 60000).coerceAtLeast(1)} min",
                            progress = c.fraction, onClick = { resumeFast(ctx, scope, nav, c.type, c.metaId, c.videoId) },
                            modifier = if (i == 0) Modifier.focusRequester(firstCard) else Modifier, width = 250.dp, showPlay = true,
                        )
                    }
                }
            }
            else {
                val firstCard = remember(p.first) { androidx.compose.ui.focus.FocusRequester() }
                LaunchedEffect(p.first) { delay(120); runCatching { firstCard.requestFocus() } }
                LazyVerticalGrid(GridCells.Adaptive(112.dp), contentPadding = PaddingValues(start = inset + 48.dp, end = 48.dp, top = 8.dp, bottom = 48.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    itemsIndexed(p.second, key = { _, m -> m.type + m.id }) { i, m ->
                        PosterCard(m, onClick = { nav.openMeta(m) }, modifier = if (i == 0) Modifier.focusRequester(firstCard) else Modifier, width = 112.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun GridButton(text: String, primary: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(SquircleShape(6.dp)),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (primary) gAccent else if (UiStyle.grid) Color(0xFF3A3560) else TvoColors.Surface2, contentColor = Color.White,
            focusedContainerColor = Color.White, focusedContentColor = TvoColors.Bg,
        ),
    ) { Text(text, Modifier.padding(horizontal = 20.dp, vertical = 11.dp), fontSize = 12.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun GridTileView(t: GridTile, modifier: Modifier) {
    Surface(
        onClick = t.onClick,
        modifier = modifier.aspectRatio(16f / 9f),
        shape = ClickableSurfaceDefaults.shape(SquircleShape(10.dp)),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
        colors = ClickableSurfaceDefaults.colors(containerColor = TvoColors.Surface, focusedContainerColor = TvoColors.Surface),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)), shape = SquircleShape(10.dp)),
            focusedBorder = Border(BorderStroke(2.dp, gAccent), shape = SquircleShape(10.dp)),
        ),
    ) {
        Box(Modifier.fillMaxSize()) {
            // Sans image : dégradé de la couleur d'accent, pour que la tuile ne soit jamais vide
            if (t.image != null) AsyncImage(t.image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(gAccent.copy(alpha = 0.35f), TvoColors.Surface2))))
            // Dégradé de lecture : plus sombre en bas, là où se trouve le titre
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.3f to Color.Transparent, 0.7f to Color(0xCC05030D), 1f to Color(0xF205030D))))
            Column(Modifier.align(Alignment.BottomStart).padding(start = 12.dp, end = 10.dp, bottom = 10.dp)) {
                Box(Modifier.size(width = 18.dp, height = 3.dp).clip(SquircleShape(2.dp)).background(gAccent))
                Text(t.label.uppercase(), Modifier.padding(top = 6.dp), fontSize = 13.sp, letterSpacing = 0.8.sp,
                    fontWeight = FontWeight.Bold, color = Color.White, maxLines = 2, lineHeight = 15.sp)
            }
        }
    }
}

/** Heure et date en haut à droite (accueil classique : la barre du haut n'existe pas dans ce mode). */
@Composable
fun TopClock(modifier: Modifier = Modifier) {
    val time by produceState("") {
        while (true) {
            val d = java.util.Date()
            value = java.text.SimpleDateFormat("HH:mm", java.util.Locale.FRANCE).format(d) + "|" +
                java.text.SimpleDateFormat("EEEE d MMMM", java.util.Locale.FRANCE).format(d).uppercase()
            delay(20_000)
        }
    }
    val parts = time.split("|")
    if (parts.size == 2) Column(modifier, horizontalAlignment = Alignment.End) {
        Text(parts[0], fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Text(parts[1], fontSize = 11.sp, letterSpacing = 1.sp, color = Color(0xFFB9B3DD))
    }
}


/** Un thème de la page Kids : un catalogue enfants (films ou séries). */
private class KidsCat(val label: String, val type: String, val id: String)
private val KIDS_CATS = listOf(
    KidsCat("Nouveautés", "movie", "kids_new"), KidsCat("Animation", "movie", "kids_anim"), KidsCat("Dessins animés", "series", "kids_tv"),
    KidsCat("Tout-petits", "series", "kids_tiny"), KidsCat("Comédies", "movie", "kids_fun"), KidsCat("Aventures", "movie", "kids_adv"),
    KidsCat("Séries enfants", "series", "kids"), KidsCat("Disney+", "movie", "kids_disney"), KidsCat("Netflix", "movie", "kids_netflix"),
    KidsCat("Prime Video", "movie", "kids_prime"),
)

/**
 * Page Kids : même présentation que l'accueil (grande affiche à gauche, tuiles à droite), mais tout en catalogues enfants.
 * Pensée pour un enfant : un thème = une tuile, un appui ouvre tous les titres du thème.
 */
@Composable
fun KidsHome(nav: Nav, inset: androidx.compose.ui.unit.Dp = 0.dp, go: (Section) -> Unit) {
    val library by Tvo.store.library.collectAsState()
    val epoch = Tvo.refreshEpoch.intValue
    // Premier lot de chaque thème, chargé en parallèle (images des tuiles et affiche à la une)
    val lists by produceState<Map<String, List<MetaPreview>>>(emptyMap(), epoch) {
        val acc = java.util.concurrent.ConcurrentHashMap<String, List<MetaPreview>>()
        kotlinx.coroutines.coroutineScope {
            KIDS_CATS.forEach { c -> launch {
                val l = runCatching { app.tvo.tv.data.Tmdb.catalog(app.tvo.tv.data.CatalogDef(c.type, c.id, c.label), emptyMap()) }.getOrDefault(emptyList())
                acc[c.type + c.id] = l; value = HashMap(acc)
            } }
        }
    }
    val top = remember(lists) {
        (lists["moviekids_new"].orEmpty().take(4) + lists["serieskids_tv"].orEmpty().take(3) + lists["moviekids_anim"].orEmpty().take(3))
            .filter { it.background != null }.distinctBy { it.id }
    }
    var idx by remember { mutableStateOf(0) }
    LaunchedEffect(top.size) { while (top.size > 1) { delay(9000); idx = (idx + 1) % top.size } }
    val hero = top.getOrNull(idx)

    var page by remember { mutableStateOf<KidsCat?>(null) }
    var all by remember { mutableStateOf(false) }
    BackHandler(enabled = page != null || all) { page = null; all = false }
    if (all) { BrowseSection("kids", nav); return }

    fun img(c: KidsCat) = lists[c.type + c.id]?.firstOrNull { it.background != null }?.let { heroImage(it.background) }
    val tiles = KIDS_CATS.map { c -> GridTile(c.label, img(c)) { page = c } } +
        GridTile("Ma liste", library.firstOrNull()?.let { heroImage(it.background ?: it.poster) }) { go(Section.LIST) } +
        GridTile("Tout le catalogue", top.lastOrNull()?.let { heroImage(it.background) }) { all = true }

    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        val tileW = ((maxWidth - inset - 44.dp - 48.dp - 330.dp - 36.dp - 24.dp) / 3).coerceIn(104.dp, 168.dp)
        Box(Modifier.fillMaxHeight().fillMaxWidth(0.66f).align(Alignment.TopStart)
            .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(Brush.horizontalGradient(0f to Color.Black, 0.55f to Color.Black.copy(alpha = 0.8f), 1f to Color.Transparent), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
                drawRect(Brush.verticalGradient(0.5f to Color.Black, 1f to Color.Transparent), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
            }) {
            val u = hero?.let { heroImage(it.background ?: it.poster) }
            if (u != null) AsyncImage(u, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
        }
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to TvoColors.Bg.copy(alpha = 0.6f), 0.45f to Color.Transparent)))

        if (page == null) Column(Modifier.align(Alignment.BottomStart).enterFade("hero").padding(start = inset + 48.dp, bottom = 56.dp).width(330.dp)) {
            if (hero != null) {
                Text(if (hero.type == "series") "DESSIN ANIMÉ" else "FILM POUR ENFANTS", fontSize = 12.sp, letterSpacing = 2.sp, color = if (UiStyle.grid) Color(0xFFB9A8FF) else TvoColors.Cyan, fontWeight = FontWeight.SemiBold)
                Text(hero.name.uppercase(), Modifier.padding(top = 6.dp), fontSize = 32.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold,
                    color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GridButton("REGARDER", true) { if (hero.type == "movie") nav.openStreams("movie", hero.id, hero.id) else nav.openMeta(hero) }
                    GridButton("PLUS D'INFOS", false) { nav.openMeta(hero) }
                }
            }
        }
        if (page == null) Column(Modifier.align(Alignment.CenterEnd).enterFade("tiles").padding(end = 44.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            tiles.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { row.forEach { t -> GridTileView(t, Modifier.width(tileW)) } }
            }
        }
        if (!UiStyle.grid && page == null) TopClock(Modifier.align(Alignment.TopEnd).padding(top = 28.dp, end = 48.dp))

        val p = page
        if (p != null) {
            // Page d'un thème : le premier lot tout de suite, puis 2 pages de plus (environ 60 titres)
            val more by produceState<List<MetaPreview>>(emptyList(), p.id, p.type) {
                val acc = mutableListOf<MetaPreview>()
                for (skip in listOf(20, 40)) {
                    acc += runCatching { app.tvo.tv.data.Tmdb.catalog(app.tvo.tv.data.CatalogDef(p.type, p.id, p.label), mapOf("skip" to "$skip")) }.getOrDefault(emptyList())
                    value = acc.toList()
                }
            }
            val items = (lists[p.type + p.id].orEmpty() + more).distinctBy { it.type + it.id }
            Column(Modifier.fillMaxSize().enterFade(p.id).imageBackdrop(TvoColors.Blue, items.firstOrNull()?.let { heroImage(it.background ?: it.poster) }).padding(top = 18.dp)) {
                Row(Modifier.padding(start = inset + 48.dp, end = 48.dp, top = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.Bottom) {
                    Text(p.label, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    if (items.isNotEmpty()) Text("  ${items.size} titres", fontSize = 15.sp, color = TvoColors.Muted)
                    Spacer(Modifier.weight(1f))
                    Text("Retour pour revenir", fontSize = 13.sp, color = TvoColors.Muted)
                }
                if (items.isEmpty()) Text("Chargement…", Modifier.padding(start = inset + 48.dp), fontSize = 15.sp, color = TvoColors.Muted)
                else {
                    val firstCard = remember(p.id) { androidx.compose.ui.focus.FocusRequester() }
                    LaunchedEffect(p.id) { delay(120); runCatching { firstCard.requestFocus() } }
                    LazyVerticalGrid(GridCells.Adaptive(112.dp), contentPadding = PaddingValues(start = inset + 48.dp, end = 48.dp, top = 8.dp, bottom = 48.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        itemsIndexed(items, key = { _, m -> m.type + m.id }) { i, m ->
                            PosterCard(m, onClick = { nav.openMeta(m) }, modifier = if (i == 0) Modifier.focusRequester(firstCard) else Modifier, width = 112.dp)
                        }
                    }
                }
            }
        }
    }
}


/** Apparition douce (fondu + légère montée, 280 ms) : pages de titres et retour à l'accueil, sans à-coup. */
@Composable
fun Modifier.enterFade(key: Any): Modifier {
    val a = remember(key) { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(key) { a.animateTo(1f, androidx.compose.animation.core.tween(320, easing = TvoEaseOut)) }
    return this.graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 22f }
}
