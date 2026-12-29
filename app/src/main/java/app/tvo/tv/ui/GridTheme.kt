package app.tvo.tv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbUp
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
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

/**
 * Interface « Grille » (réglage Apparence > Interface) : barre du haut, grande affiche à gauche, tuiles à droite.
 * Palette commune : fond bleu nuit, accent bleu (voir TvoColors, qui suit UiStyle.grid).
 */
/** Accent : bleu en interface Grille, sinon la couleur du profil. */
private val gAccent: Color get() = if (UiStyle.grid) Color(UiStyle.ACCENT) else TvoColors.Blue

object UiStyle {
    var grid by mutableStateOf(false)
    const val ACCENT = 0xFF3D7CFF
}

val GridBarHeight = 68.dp

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
/** Barre du haut : sections à gauche, heure et date, recherche, réglages et profil à droite. */
@Composable
fun GridTopBar(current: Section, profile: Profile?, onSelect: (Section) -> Unit, onProfile: () -> Unit, kidsOnly: Boolean, modifier: Modifier = Modifier, contentFr: androidx.compose.ui.focus.FocusRequester? = null) {
    var barHasFocus by remember { mutableStateOf(false) }
    BackHandler(enabled = barHasFocus) { runCatching { contentFr?.requestFocus() } }
    val currentFr = remember { FocusRequester() }
    val tabs = if (kidsOnly) listOf(Section.HOME, Section.KIDS, Section.LIST) else Section.entries.filter { it.inRail && it != Section.LIVE }
    val time by produceState("") {
        while (true) {
            val d = java.util.Date()
            value = java.text.SimpleDateFormat("HH:mm", java.util.Locale.FRANCE).format(d) + "|" +
                java.text.SimpleDateFormat("EEE d MMM", java.util.Locale.FRANCE).format(d).uppercase()
            delay(20_000)
        }
    }
    // Recherche, Réglages et profil gardent toujours leur place : ce sont les onglets qui prennent la largeur restante
    // (et qui défilent s'il en manque). Avant, un onglet de plus poussait ces boutons hors de l'écran.
    Row(
        modifier.fillMaxWidth().height(GridBarHeight).background(Color(0xFF0A1122)).onFocusChanged { barHasFocus = it.hasFocus }
            .padding(horizontal = 48.dp).focusProperties { enter = { currentFr } },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TvoLogo(Modifier.height(22.dp))
        Spacer(Modifier.width(16.dp))
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
            tabs.forEach { s ->
                val on = s == current
                Surface(
                    onClick = { onSelect(s) },
                    modifier = if (on) Modifier.focusRequester(currentFr) else Modifier,
                    shape = ClickableSurfaceDefaults.shape(SquircleShape(8.dp)),
                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = Color.Transparent, contentColor = if (on) Color.White else BarMuted,
                        focusedContainerColor = gAccent, focusedContentColor = Color.White,
                    ),
                ) {
                    Column(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(s.label.uppercase(), fontSize = 13.sp, letterSpacing = 0.3.sp, maxLines = 1, softWrap = false, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium)
                        Box(Modifier.padding(top = 4.dp).size(width = 20.dp, height = 3.dp).clip(SquircleShape(2.dp))
                            .background(if (on) gAccent else Color.Transparent))
                    }
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        val parts = time.split("|")
        if (parts.size == 2) Column(horizontalAlignment = Alignment.End) {
            Text(parts[0], fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text(parts[1], fontSize = 12.sp, letterSpacing = 0.sp, maxLines = 1, softWrap = false, color = BarMuted)
        }
        Spacer(Modifier.width(12.dp))
        RoundIconButton(Icons.Default.Search, "Recherche", if (current == Section.SEARCH) Modifier.focusRequester(currentFr) else Modifier) { onSelect(Section.SEARCH) }
        // Réglages écrit en toutes lettres : seul le profil administrateur le voit
        if (!kidsOnly && Tvo.store.isAdmin(profile)) {
            Spacer(Modifier.width(4.dp))
            BarSettingsButton(current == Section.SETTINGS, if (current == Section.SETTINGS) Modifier.focusRequester(currentFr) else Modifier) { onSelect(Section.SETTINGS) }
        }
        Spacer(Modifier.width(8.dp))
        if (profile != null) Surface(
            onClick = onProfile, modifier = Modifier.size(38.dp),
            shape = ClickableSurfaceDefaults.shape(SquircleShape(10.dp)),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
            colors = ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, focusedContainerColor = Color.Transparent),
            border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(2.dp, Color.White), shape = SquircleShape(10.dp))),
        ) { Avatar(profile.name, profile.color, 38.dp, icon = profile.icon) }
    }
}

/** Textes secondaires de la barre du haut. */
private val BarMuted = Color(0xFFB4C0DA)

/** Bouton « Réglages » de la barre du haut : icône et nom, pour qu'on le trouve du premier coup d'œil. */
@Composable
private fun BarSettingsButton(on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick, modifier = modifier.height(40.dp),
        shape = ClickableSurfaceDefaults.shape(SquircleShape(8.dp)),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.White.copy(alpha = if (on) 0.22f else 0.10f), contentColor = Color.White,
            focusedContainerColor = Color.White, focusedContentColor = Color.Black),
    ) {
        Row(Modifier.fillMaxHeight().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            androidx.tv.material3.Icon(Icons.Default.Settings, null, Modifier.size(20.dp))
            Text("Réglages", Modifier.padding(start = 7.dp), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
        }
    }
}

/** Une tuile de l'accueil. [badge] et [tint] : tuiles colorées du profil enfant ; [emoji] : catégories reçues du serveur. */
internal class GridTile(val label: String, val image: String?, val icon: androidx.compose.ui.graphics.vector.ImageVector? = null, val res: Int = 0,
    val emoji: String? = null, val tint: Color? = null, val badge: androidx.compose.ui.graphics.vector.ImageVector? = null, val onClick: () -> Unit)

/** Texte de l'affiche : il s'efface quand le menu s'ouvre, pour ne jamais se retrouver dessous. Les tuiles, elles, ne bougent pas. */
@Composable
private fun Modifier.fadeWithRail(): Modifier {
    val open = LocalRailOpen.current.value
    val a by androidx.compose.animation.core.animateFloatAsState(if (open) 0f else 1f, androidx.compose.animation.core.tween(180), label = "railFade")
    return this.graphicsLayer { alpha = a }
}
/** Contenu décalé d'un bloc quand le menu s'ouvre, sans changer de taille. */
@Composable
internal fun Modifier.railPushed(): Modifier { val push = LocalRailPush.current; return this.offset { androidx.compose.ui.unit.IntOffset(push().roundToPx(), 0) } }

/** L'image commence un peu plus bas, en fondu : le titre se lit au-dessus et les visages restent visibles. */
private val HeroDrop get() = if (UiStyle.grid) 0.dp else 72.dp

/** Ombre légère derrière les textes posés sur une image. */
private val HeroShadow = androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Color(0xCC000000), androidx.compose.ui.geometry.Offset(0f, 1f), 8f))

/** Taille, interligne et nombre de lignes à essayer pour le titre à la une, du plus grand au plus petit. */
private class TitleFit(val size: Int, val line: Int, val lines: Int)
/** Interface « Grille » : colonne étroite à gauche des tuiles, la hauteur ne manque pas. */
private val HERO_FITS_GRID = listOf(TitleFit(34, 40, 2), TitleFit(28, 33, 3), TitleFit(26, 31, 4), TitleFit(22, 27, 4), TitleFit(20, 25, 4))
/** Interface classique : le titre tient au-dessus des tuiles, donc deux petites lignes au plus. */
private val HERO_FITS_TOP = listOf(TitleFit(34, 40, 1), TitleFit(28, 34, 1), TitleFit(23, 26, 2), TitleFit(20, 24, 2))

/** Titre à la une toujours lisible : il rapetisse puis passe à la ligne entre deux mots. Un titre démesuré perd des mots entiers, jamais une moitié de mot. */
@Composable
private fun HeroTitle(name: String, fits: List<TitleFit>) {
    val measurer = androidx.compose.ui.text.rememberTextMeasurer(cacheSize = 0)
    val base = androidx.tv.material3.LocalTextStyle.current.merge(HeroShadow).copy(fontWeight = FontWeight.ExtraBold, color = Color.White)
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 2.dp)) {
        val width = constraints.maxWidth
        val (text, fit) = remember(name, width, fits, base) {
            fun ok(t: String, f: TitleFit): Boolean {
                val r = measurer.measure(t, base.copy(fontSize = f.size.sp, lineHeight = f.line.sp), maxLines = f.lines, constraints = androidx.compose.ui.unit.Constraints(maxWidth = width))
                // Chaque ligne doit finir sur un espace ou un tiret : sinon un mot est coupé en deux
                return !r.hasVisualOverflow && (0 until r.lineCount - 1).all { l -> t.getOrNull(r.getLineEnd(l) - 1).let { it == null || !it.isLetterOrDigit() } }
            }
            fits.firstOrNull { ok(name, it) }?.let { name to it } ?: run {
                val last = fits.last(); val words = name.split(" ")
                val n = (words.size - 1 downTo 1).firstOrNull { ok(words.take(it).joinToString(" ") + "…", last) }
                (if (n != null) words.take(n).joinToString(" ") + "…" else name) to last
            }
        }
        Text(text, style = base.copy(fontSize = fit.size.sp, lineHeight = fit.line.sp), maxLines = fit.lines, overflow = TextOverflow.Ellipsis)
    }
}

/** Voile de lecture : foncé en haut, derrière le titre, et à gauche, derrière le menu. Le reste de l'image reste net. */
@Composable
private fun HomeHeroShade() {
    if (UiStyle.grid) {
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to TvoColors.Bg.copy(alpha = 0.6f), 0.45f to Color.Transparent)))
        // Le texte est en bas à gauche : l'image s'assombrit dessous, les visages du haut restent nets
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.35f to Color.Transparent, 0.7f to TvoColors.Bg.copy(alpha = 0.7f), 1f to TvoColors.Bg.copy(alpha = 0.85f))))
        return
    }
    Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to TvoColors.Bg.copy(alpha = 0.55f), 0.22f to Color.Transparent)))
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to TvoColors.Bg.copy(alpha = 0.7f), 0.2f to TvoColors.Bg.copy(alpha = 0.5f), 0.4f to Color.Transparent)))
}

/**
 * Titre à la une, tout en haut de l'accueil : une ligne pour le titre, une pour les genres, l'année et la note, puis les boutons.
 * Il tient au-dessus des tuiles et ne cache plus le milieu de l'image.
 */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.HomeHeroText(label: String, hero: MetaPreview?, nav: Nav, inset: androidx.compose.ui.unit.Dp) {
    if (hero == null) return
    val low = UiStyle.grid // interface « Grille » : la barre du haut prend la place, le texte reste à gauche des tuiles
    val place = if (low) Modifier.align(Alignment.BottomStart) else Modifier.align(Alignment.TopStart)
    Column(place.enterFade("hero").fadeWithRail().then(if (low) Modifier.padding(start = 48.dp, bottom = 52.dp).width(300.dp)
        else Modifier.padding(start = inset + 48.dp, top = 26.dp, end = 200.dp))) { // à droite : l'heure et la date
        // Le texte change en fondu avec l'affiche ; les boutons restent en place
        androidx.compose.animation.AnimatedContent(label to hero, Modifier.fillMaxWidth(), transitionSpec = {
            androidx.compose.animation.ContentTransform(androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(260, delayMillis = 170)), androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(160)), sizeTransform = null)
        }, contentAlignment = Alignment.BottomStart, label = "heroText") { (l, h) ->
            Column {
                Text(l, fontSize = 14.sp, lineHeight = 18.sp, color = TvoColors.Cyan, fontWeight = FontWeight.SemiBold, style = HeroShadow)
                HeroTitle(h.name, if (low) HERO_FITS_GRID else HERO_FITS_TOP)
                val meta = listOfNotNull(h.genres.take(3).takeIf { it.isNotEmpty() }?.joinToString(", ") { genreLabel(it) },
                    h.releaseInfo?.takeIf { it.isNotBlank() }, h.imdbRating?.takeIf { it.isNotBlank() }?.let { "★ $it" }).joinToString("  ·  ")
                Text(meta, Modifier.padding(top = 2.dp), fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = Color.White, style = HeroShadow, maxLines = if (low) 2 else 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BlueButton("Regarder", filled = true, icon = Icons.Default.PlayArrow, onClick = { if (hero.type == "movie") nav.openStreams("movie", hero.id, hero.id) else nav.openMeta(hero) })
            BlueButton("Plus d'infos", filled = false, onClick = { nav.openMeta(hero) })
        }
    }
}

/** Taille d'une tuile de l'accueil : fixe, calculée pour la largeur de la télé menu replié. */
private fun homeTileWidth(maxWidth: androidx.compose.ui.unit.Dp, inset: androidx.compose.ui.unit.Dp) = ((maxWidth - inset - 48.dp - 300.dp - 28.dp - 48.dp - 24.dp) / 3).coerceIn(120.dp, 190.dp)

/** Une dernière rangée de deux tuiles occupe toute la largeur, à la même hauteur que les rangées de trois. */
private fun homeTileSize(w: androidx.compose.ui.unit.Dp, inRow: Int): Pair<androidx.compose.ui.unit.Dp, Float> =
    if (inRow == 2) ((w * 3 + 12.dp) / 2).let { it to it / (w / 1.5f) } else w to 1.5f

/** Listes TMDB de l'accueil : tendances mélangées, films et séries de la semaine. */
private class HomeLists(val popular: List<MetaPreview> = emptyList(), val movies: List<MetaPreview> = emptyList(), val shows: List<MetaPreview> = emptyList())

/** Image d'une tuile (170 dp de large) : la version w500 suffit, bien plus légère que celle de la grande affiche. */
private fun tileImage(m: MetaPreview): String? = (m.background ?: m.poster)?.let { TMDB_TILE_SIZE.replace(it, "/t/p/w500/") }
private val TMDB_TILE_SIZE = Regex("/t/p/w\\d+/")

/**
 * Distribue les images des tuiles : jamais deux fois le même titre ni la même image.
 * [avoid] : titres de la grande affiche, repris seulement s'il ne reste rien d'autre.
 */
private class TileArt(avoid: List<MetaPreview>) {
    private val avoid = avoid.map { it.id }.toHashSet()
    private val ids = HashSet<String>(); private val urls = HashSet<String>()
    fun pick(vararg from: List<MetaPreview>, own: Boolean = false): String? {
        fun free(m: MetaPreview) = m.id !in ids && tileImage(m).let { it != null && it !in urls }
        val m = (if (own) null else from.firstNotNullOfOrNull { l -> l.firstOrNull { free(it) && it.background != null && it.id !in avoid } })
            ?: from.firstNotNullOfOrNull { l -> l.firstOrNull { free(it) } } ?: return null
        ids += m.id
        return tileImage(m)?.also { urls += it }
    }
}

/** Une image par tuile, tirée de ce que la tuile ouvre. « Reprendre » et « Ma liste » passent d'abord : ce sont les titres du profil. */
private fun homeTileArt(l: HomeLists, library: List<MetaPreview>, cont: List<MetaPreview>): Map<String, String?> {
    val a = TileArt(l.popular.take(10)); val all = l.popular + l.movies + l.shows
    val out = HashMap<String, String?>()
    out["resume"] = a.pick(cont, own = true); out["list"] = a.pick(library, own = true)
    out["popular"] = a.pick(l.popular)
    out["moviesNow"] = a.pick(l.movies); out["showsNow"] = a.pick(l.shows)
    out["movies"] = a.pick(l.movies); out["shows"] = a.pick(l.shows)
    for (k in listOf("search", "resume", "list")) if (out[k] == null) out[k] = a.pick(all)
    return out
}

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
            if (t.isNotEmpty()) { value = t.take(app.tvo.tv.data.Featured.HERO_MAX); return@produceState }
            delay(2000L + attempt * 2000L)
        }
    }
    // Les trois listes arrivent ensemble : chaque tuile reçoit son image une seule fois, sans changer sous les yeux
    val lists by produceState(HomeLists(), epoch) {
        for (attempt in 0 until 6) {
            val l = kotlinx.coroutines.coroutineScope {
                val p = async { runCatching { app.tvo.tv.data.Tmdb.top10(null, 20) }.getOrDefault(emptyList()) }
                val m = async { runCatching { app.tvo.tv.data.Tmdb.trending("movie") }.getOrDefault(emptyList()) }
                val s = async { runCatching { app.tvo.tv.data.Tmdb.trending("series") }.getOrDefault(emptyList()) }
                HomeLists(p.await(), m.await(), s.await())
            }
            if (l.popular.isNotEmpty() || l.movies.isNotEmpty() || l.shows.isNotEmpty()) value = l
            if (l.popular.isNotEmpty() && l.movies.isNotEmpty() && l.shows.isNotEmpty()) return@produceState
            delay(2000L + attempt * 2000L)
        }
    }
    val popular = lists.popular; val movies = lists.movies; val shows = lists.shows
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

    val art = remember(lists, library, cont) { homeTileArt(lists, app.tvo.tv.data.Started.myList(library, cont).map { it.toPreview() }, cont.map { MetaPreview(it.metaId, it.type, it.name, it.poster, it.background) }) }
    val tiles = listOf(
        GridTile("Les plus populaires", art["popular"], Icons.Default.ThumbUp) { pageLabel = "Les plus populaires"; page = "Les plus populaires" to popular.ifEmpty { top } },
        GridTile("Films du moment", art["moviesNow"], Icons.Default.PlayArrow) { pageLabel = "Films du moment"; page = "Films du moment" to movies },
        GridTile("Séries du moment", art["showsNow"], Icons.Default.PlayArrow) { pageLabel = "Séries du moment"; page = "Séries du moment" to shows },
        GridTile("Films", art["movies"], res = app.tvo.tv.R.drawable.ic_movie) { go(Section.MOVIES) },
        GridTile("Séries", art["shows"], res = app.tvo.tv.R.drawable.ic_series) { go(Section.SERIES) },
        GridTile("Ma liste", art["list"], Icons.Default.Favorite) { go(Section.LIST) },
        GridTile("Reprendre", art["resume"], Icons.Default.Refresh) {
            pageLabel = "Reprendre"; page = "Reprendre" to cont.map { MetaPreview(it.metaId, it.type, it.name, it.poster, it.background) }
        },
        GridTile("Recherche", art["search"], Icons.Default.Search) { go(Section.SEARCH) },
    )

    // Retour d'une fiche : rouvrir la page de tuile quittée
    LaunchedEffect(tiles.map { it.label }, pageLabel) { val l = pageLabel; if (page == null && l != null) tiles.firstOrNull { it.label == l }?.onClick?.invoke() }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        // Taille fixe : les tuiles ne changent plus quand le menu s'ouvre
        val tileW = homeTileWidth(maxWidth, inset)
        // Affiche à la une : fondue vers la droite et vers le bas dans le fond indigo
        Box(Modifier.padding(top = HeroDrop).fillMaxHeight().fillMaxWidth(0.66f).align(Alignment.TopStart)
            .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(Brush.horizontalGradient(0f to Color.Black, 0.55f to Color.Black.copy(alpha = 0.8f), 1f to Color.Transparent),
                    blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
                drawRect(Brush.verticalGradient(0f to (if (UiStyle.grid) Color.Black else Color.Transparent), 0.24f to Color.Black, 0.68f to Color.Black, 1f to Color.Transparent), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
            }) {
            val u = hero?.let { heroImage(it.background ?: it.poster) }
            androidx.compose.animation.Crossfade(u, Modifier.fillMaxSize(), animationSpec = androidx.compose.animation.core.tween(700), label = "hero") { x ->
                if (x != null) AsyncImage(x, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
            }
        }
        HomeHeroShade()

        // Retiré quand une page est ouverte : sinon les boutons gardent le focus de la télécommande
        if (page == null) HomeHeroText("Tendance cette semaine", hero, nav, inset)

        // Tuiles : 3 colonnes
        if (page == null) Column(Modifier.align(Alignment.BottomEnd).enterFade("tiles").padding(end = 48.dp, bottom = 52.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            tiles.chunked(3).forEachIndexed { r, row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEachIndexed { c, t ->
                        val i = r * 3 + c
                        val size = homeTileSize(tileW, row.size)
                        GridTileView(GridTile(t.label, t.image, t.icon, t.res) { lastTile = i; t.onClick() }, Modifier.width(size.first).focusRequester(tileFr[i]), size.second)
                    }
                }
            }
        }

        // Heure en haut à droite, en interface classique (en Grille, elle est dans la barre du haut)
        if (!UiStyle.grid && page == null) TopClock(Modifier.align(Alignment.TopEnd).padding(top = 28.dp, end = 48.dp))

        val p = page
        if (p != null) Column(Modifier.fillMaxSize().enterFade(p.first).imageBackdrop(TvoColors.Blue, p.second.firstOrNull()?.let { heroImage(it.background ?: it.poster) }).railPushed().padding(top = 18.dp)) {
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
                CenteredGrid(GridCells.Adaptive(250.dp), contentPadding = PaddingValues(start = inset + 48.dp, end = 48.dp, top = 8.dp, bottom = 48.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    itemsIndexed(cont, key = { _, c -> c.metaId + c.videoId }) { i, c ->
                        WideCard(
                            image = c.background ?: c.poster, title = c.name,
                            subtitle = app.tvo.tv.data.Started.label(c),
                            progress = if (app.tvo.tv.data.Started.isNext(c)) null else c.fraction, onClick = { resumeFast(ctx, scope, nav, c.type, c.metaId, c.videoId) },
                            modifier = if (i == 0) Modifier.focusRequester(firstCard) else Modifier, width = 250.dp, showPlay = true,
                        )
                    }
                }
            }
            else {
                val firstCard = remember(p.first) { androidx.compose.ui.focus.FocusRequester() }
                LaunchedEffect(p.first) { delay(120); runCatching { firstCard.requestFocus() } }
                CenteredGrid(GridCells.Adaptive(112.dp), contentPadding = PaddingValues(start = inset + 48.dp, end = 48.dp, top = 8.dp, bottom = 48.dp),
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
internal fun GridTileView(t: GridTile, modifier: Modifier, ratio: Float = 1.5f) {
    val shape = SquircleShape(14.dp)
    Surface(
        onClick = t.onClick,
        modifier = modifier.aspectRatio(ratio),
        shape = ClickableSurfaceDefaults.shape(shape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
        colors = ClickableSurfaceDefaults.colors(containerColor = TvoColors.Surface, focusedContainerColor = TvoColors.Surface),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)), shape = shape),
            focusedBorder = Border(BorderStroke(3.dp, Color.White), shape = shape),
        ),
    ) {
        Box(Modifier.fillMaxSize()) {
            val tint = t.tint
            // Sans image : dégradé de la couleur d'accent, pour que la tuile ne soit jamais vide
            if (t.image != null) AsyncImage(t.image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf((tint ?: gAccent).copy(alpha = 0.55f), TvoColors.Surface2))))
            // Dégradé de lecture sous le titre ; aux couleurs de la tuile pour les enfants
            if (tint != null) Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.15f to tint.copy(alpha = 0.25f), 0.62f to tint.copy(alpha = 0.88f), 1f to tint)))
            else Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.2f to Color(0x14030812), 0.6f to Color(0xC2030812), 1f to Color(0xFA030812))))
            if (t.badge != null) Box(Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 8.dp).size(38.dp).clip(SquircleShape(12.dp)).background(Color.White),
                contentAlignment = Alignment.Center) { androidx.tv.material3.Icon(t.badge, null, Modifier.size(24.dp), tint = tint ?: gAccent) }
            else if (t.emoji != null) Text(t.emoji, Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 10.dp), fontSize = 30.sp)
            Row(Modifier.align(Alignment.BottomStart).padding(start = 12.dp, end = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (t.icon != null) androidx.tv.material3.Icon(t.icon, null, Modifier.size(18.dp), tint = TvoColors.Cyan)
                else if (t.res != 0) androidx.tv.material3.Icon(androidx.compose.ui.res.painterResource(t.res), null, Modifier.size(18.dp), tint = TvoColors.Cyan)
                Text(t.label, Modifier.padding(start = if (t.icon != null || t.res != 0) 8.dp else 0.dp), fontSize = if (t.emoji != null || t.badge != null) 17.sp else 16.sp,
                    lineHeight = 19.sp, fontWeight = FontWeight.Bold, color = Color.White, style = HeroShadow, maxLines = 2, overflow = TextOverflow.Ellipsis)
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
        val sh = androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Color(0xB3000000), androidx.compose.ui.geometry.Offset(0f, 1f), 8f))
        Text(parts[0], fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White, style = sh)
        Text(parts[1], fontSize = 11.sp, letterSpacing = 1.sp, color = Color.White.copy(alpha = 0.85f), style = sh)
    }
}


/** Un thème de l'accueil enfant : un catalogue enfants (films ou séries), sa couleur et son dessin. */
private class KidsCat(val label: String, val type: String, val id: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val color: Color)
private val KIDS_CATS = listOf(
    KidsCat("Nouveautés", "movie", "kids_new", KidsIcons.Movie, Color(0xFFDC2626)), KidsCat("Dessins animés", "series", "kids_tv", KidsIcons.Palette, Color(0xFF7C3AED)),
    KidsCat("Tout-petits", "series", "kids_tiny", KidsIcons.Baby, Color(0xFFDB2777)), KidsCat("Films d'animation", "movie", "kids_anim", KidsIcons.Film, Color(0xFF2563EB)),
    KidsCat("Aventures", "movie", "kids_adv", KidsIcons.Compass, Color(0xFF0F766E)), KidsCat("Pour rire", "movie", "kids_fun", KidsIcons.Smile, Color(0xFFC2410C)),
    KidsCat("Disney+", "movie", "kids_disney", KidsIcons.Castle, Color(0xFF1E40AF)),
)

/**
 * Accueil du profil enfant : même présentation que l'accueil (grande affiche à gauche, 9 tuiles à droite), mais tout en catalogues enfants.
 * Pensée pour un enfant : un thème = une tuile, un appui ouvre tous les titres du thème.
 */
@Composable
fun KidsHome(nav: Nav, inset: androidx.compose.ui.unit.Dp = 0.dp, go: (Section) -> Unit) {
    val epoch = Tvo.refreshEpoch.intValue
    // Premier lot de chaque thème, chargé en parallèle (images des tuiles et affiche à la une).
    // Les images des tuiles attendent que tout soit là (2,5 s au plus) pour ne pas changer sous les yeux.
    var artReady by remember { mutableStateOf(false) }
    val lists by produceState<Map<String, List<MetaPreview>>>(emptyMap(), epoch) {
        val acc = java.util.concurrent.ConcurrentHashMap<String, List<MetaPreview>>()
        kotlinx.coroutines.coroutineScope {
            val limit = launch { delay(2500); artReady = true }
            KIDS_CATS.map { c -> launch {
                val l = runCatching { app.tvo.tv.data.Tmdb.catalog(app.tvo.tv.data.CatalogDef(c.type, c.id, c.label), emptyMap()) }.getOrDefault(emptyList())
                acc[c.type + c.id] = l; value = HashMap(acc)
            } }.joinAll()
            limit.cancel(); artReady = true
        }
    }
    val top = remember(lists) {
        (lists["moviekids_new"].orEmpty().take(3) + lists["serieskids_tv"].orEmpty().take(2) + lists["moviekids_anim"].orEmpty().take(4))
            .filter { it.background != null }.distinctBy { it.id }.take(app.tvo.tv.data.Featured.HERO_MAX)
    }
    var idx by remember { mutableStateOf(0) }
    LaunchedEffect(top.size) { while (top.size > 1) { delay(9000); idx = (idx + 1) % top.size } }
    val hero = top.getOrNull(idx)

    // Thème ouvert, gardé quand on va voir une fiche : au retour, l'enfant retrouve sa page
    var pageKey by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    val page = KIDS_CATS.firstOrNull { it.type + it.id == pageKey }
    BackHandler(enabled = page != null) { pageKey = null }
    val progress by Tvo.store.progress.collectAsState()
    val cont = kidsOnlyList(remember(progress) { Tvo.store.continueWatching(progress) }) { MetaPreview(it.metaId, it.type, it.name, it.poster, it.background) }
    val kctx = androidx.compose.ui.platform.LocalContext.current
    val kscope = rememberCoroutineScope()
    // Au retour d'un thème, la télécommande revient sur sa tuile
    var lastTile by remember { mutableStateOf(-1) }
    val tileFr = remember { List(9) { FocusRequester() } }
    LaunchedEffect(page) { if (page == null && lastTile >= 0) { delay(200); runCatching { tileFr[lastTile].requestFocus() } } }

    // « Reprendre » relance directement le dernier dessin animé ; s'il n'y en a pas, pas de tuile
    val last = cont.firstOrNull()
    // Les thèmes partagent beaucoup de films (Nouveautés, Animation, Disney+) : chaque tuile a quand même sa propre image
    val art = remember(lists, last, artReady) {
        val a = TileArt(top); val out = HashMap<String, String?>()
        if (last != null) out["resume"] = a.pick(listOf(MetaPreview(last.metaId, last.type, last.name, last.poster, last.background)), own = true)
        if (artReady) { KIDS_CATS.forEach { c -> out[c.type + c.id] = a.pick(lists[c.type + c.id].orEmpty()) }; val all = lists.values.flatten(); out["all"] = a.pick(all) }
        out
    }
    val tiles = KIDS_CATS.map { c -> GridTile(c.label, art[c.type + c.id], badge = c.icon, tint = c.color) { pageKey = c.type + c.id } } +
        listOfNotNull(if (last != null) GridTile("Reprendre", art["resume"], badge = KidsIcons.Play, tint = Color(0xFF15803D)) { resumeFast(kctx, kscope, nav, last.type, last.metaId, last.videoId) } else null) +
        GridTile("Tout voir", art["all"], badge = KidsIcons.Apps, tint = Color(0xFF334155)) { go(Section.KIDS) }

    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        val tileW = homeTileWidth(maxWidth, inset)
        Box(Modifier.padding(top = HeroDrop).fillMaxHeight().fillMaxWidth(0.66f).align(Alignment.TopStart)
            .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(Brush.horizontalGradient(0f to Color.Black, 0.55f to Color.Black.copy(alpha = 0.8f), 1f to Color.Transparent), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
                drawRect(Brush.verticalGradient(0f to (if (UiStyle.grid) Color.Black else Color.Transparent), 0.24f to Color.Black, 0.68f to Color.Black, 1f to Color.Transparent), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
            }) {
            val u = hero?.let { heroImage(it.background ?: it.poster) }
            androidx.compose.animation.Crossfade(u, Modifier.fillMaxSize(), animationSpec = androidx.compose.animation.core.tween(700), label = "kidsHero") { x ->
                if (x != null) AsyncImage(x, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
            }
        }
        HomeHeroShade()

        if (page == null) HomeHeroText(if (hero?.type == "series") "Dessin animé" else "Film pour enfants", hero, nav, inset)
        if (page == null) Column(Modifier.align(Alignment.BottomEnd).enterFade("tiles").padding(end = 48.dp, bottom = 52.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            tiles.chunked(3).forEachIndexed { r, row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { row.forEachIndexed { c, t ->
                    val i = r * 3 + c
                    val size = homeTileSize(tileW, row.size)
                    GridTileView(GridTile(t.label, t.image, emoji = t.emoji, tint = t.tint, badge = t.badge) { lastTile = i; t.onClick() }, Modifier.width(size.first).focusRequester(tileFr[i]), size.second)
                } }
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
            Column(Modifier.fillMaxSize().enterFade(p.id).imageBackdrop(TvoColors.Blue, items.firstOrNull()?.let { heroImage(it.background ?: it.poster) }).railPushed().padding(top = 18.dp)) {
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
                    CenteredGrid(GridCells.Adaptive(112.dp), contentPadding = PaddingValues(start = inset + 48.dp, end = 48.dp, top = 8.dp, bottom = 48.dp),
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

/** Grille dont la carte choisie reste entière à l'écran (la dernière rangée était coupée en bas). */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun CenteredGrid(columns: GridCells, contentPadding: PaddingValues, horizontalArrangement: Arrangement.Horizontal, verticalArrangement: Arrangement.Vertical,
                         content: androidx.compose.foundation.lazy.grid.LazyGridScope.() -> Unit) =
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.gestures.LocalBringIntoViewSpec provides GridCenterSpec) {
        LazyVerticalGrid(columns, contentPadding = contentPadding, horizontalArrangement = horizontalArrangement, verticalArrangement = verticalArrangement, content = content)
    }
