package app.tvo.tv.ui

import androidx.compose.foundation.border
import androidx.compose.ui.graphics.compositeOver
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.key
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import app.tvo.tv.R
import app.tvo.tv.Tvo
import app.tvo.tv.data.Addon
import app.tvo.tv.data.CatalogDef
import app.tvo.tv.data.MetaPreview
import app.tvo.tv.data.Profile
import coil.compose.AsyncImage
import kotlinx.coroutines.delay

/** Menu identique sur TV et téléphone : Accueil, Films, Séries, Live TV, Ma liste (recherche et réglages en haut). */
enum class Section(val label: String, val icon: ImageVector?, val res: Int = 0, val inRail: Boolean = true) {
    HOME("Accueil", Icons.Default.Home),
    MOVIES("Films", null, R.drawable.ic_movie),
    SERIES("Séries", null, R.drawable.ic_series),
    KIDS("Kids", Icons.Default.Face),
    LIVE("Live TV", null, R.drawable.ic_live),
    LIST("Ma liste", Icons.Default.Favorite),
    SEARCH("Recherche", Icons.Default.Search, inRail = false),
    SETTINGS("Réglages", Icons.Default.Settings, inRail = false),
}

class Nav(
    val openMeta: (MetaPreview) -> Unit,
    val openGenre: (type: String, genre: String) -> Unit,
    val openStreams: (type: String, metaId: String, videoId: String) -> Unit,
    val switchProfile: () -> Unit,
    val addAddon: () -> Unit,
    val editProfile: (String) -> Unit,
    val tmdbKey: () -> Unit,
    val openPerson: (String) -> Unit = {},
)

/** Item shown in the right-hand detail panel (follows the focused card). */
val LocalSelect = androidx.compose.runtime.staticCompositionLocalOf<(MetaPreview) -> Unit> { {} }

/** Barre du haut masquée quand on parcourt les rangées (elle revient en remontant). */
/** Menu de gauche ouvert : les écrans ne prennent pas la sélection pendant qu'on parcourt le menu. */
val LocalRailOpen = androidx.compose.runtime.staticCompositionLocalOf { androidx.compose.runtime.mutableStateOf(false) }
/** Décalage de la page quand le menu s'ouvre (0 menu replié). Lu au dessin : la page n'est pas recalculée. */
val LocalRailPush = androidx.compose.runtime.staticCompositionLocalOf<() -> androidx.compose.ui.unit.Dp> { { 0.dp } }
val LocalNavHidden = androidx.compose.runtime.staticCompositionLocalOf { androidx.compose.runtime.mutableStateOf(false) }

/** Défilement vertical : la rangée choisie se place toujours en haut de la liste (titre compris), jamais coupée. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
val RowTopSpec = object : androidx.compose.foundation.gestures.BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = offset - 50f * UiScale.density
}
/** Aucun défilement : pour les boutons du haut des fiches (la page reste fixe quand on change de bouton). */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
val NoScrollSpec = object : androidx.compose.foundation.gestures.BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = 0f
}
/** Rangées : la carte choisie se cale toujours au même endroit à gauche (48 dp, l'alignement des titres).
 *  C'est la liste qui glisse, pas le cadre : l'œil ne cherche jamais la sélection. En fin de rangée, la liste s'arrête net. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
val RowSideSpec = object : androidx.compose.foundation.gestures.BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        if (containerSize <= 0f || size <= 0f) return 0f
        val anchor = 48f * UiScale.density
        // carte plus large que la place restante : on la colle à droite pour qu'elle reste entière
        val target = if (size > containerSize - anchor) (containerSize - size).coerceAtLeast(0f) else anchor
        return offset - target
    }
}

/** Grilles (plateformes, catégories, acteurs, Ma liste) : la ligne choisie est ramenée vers le centre de l'écran,
 *  on voit toujours ce qui vient au-dessus et en dessous. Petite zone morte pour éviter les micro-sauts. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
val GridCenterSpec = object : androidx.compose.foundation.gestures.BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        if (containerSize <= 0f || size <= 0f) return 0f
        val d = (offset + size / 2f) - containerSize * 0.42f
        val visible = offset >= 0f && offset + size <= containerSize
        return if (visible && kotlin.math.abs(d) < 24f * UiScale.density) 0f else d
    }
}


/** Mémoire de focus d'une rangée : en descendant/remontant, on arrive sur la dernière carte choisie de la rangée
 *  (ou la première), jamais sur une carte décalée vers la droite. */
class RowFocus {
    var last by androidx.compose.runtime.mutableIntStateOf(0)
    val reqs = mutableMapOf<Int, FocusRequester>()
}
/** Gardée quand on ouvre une fiche : au retour, la rangée se souvient de la carte quittée (avant : la carte d'à côté). */
private val RowFocusSaver = androidx.compose.runtime.saveable.Saver<RowFocus, Int>({ it.last }, { v -> RowFocus().apply { last = v } })
@Composable fun rememberRowFocus() = rememberSaveable(saver = RowFocusSaver) { RowFocus() }
@OptIn(ExperimentalComposeUiApi::class)
fun Modifier.rowEnter(rf: RowFocus) = this.focusProperties { enter = { rf.reqs[rf.last] ?: rf.reqs.entries.minByOrNull { it.key }?.value ?: FocusRequester.Default } }
@Composable
fun RowItem(rf: RowFocus, i: Int, content: @Composable () -> Unit) {
    val r = remember(i) { FocusRequester() }
    var hadFocus by remember(i) { mutableStateOf(false) }
    androidx.compose.runtime.DisposableEffect(i) { rf.reqs[i] = r; onDispose {
        if (rf.reqs[i] === r) rf.reqs.remove(i)
        // Carte supprimée alors qu'elle avait le focus : refocaliser le voisin survivant (même index, sinon précédent)
        if (hadFocus) android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            val target = rf.reqs[i] ?: rf.reqs[i - 1] ?: rf.reqs.entries.minByOrNull { it.key }?.value
            if (target != null) { rf.last = rf.reqs.entries.firstOrNull { it.value === target }?.key ?: 0; runCatching { target.requestFocus() } }
        }, 90)
    } }
    Box(Modifier.focusRequester(r).onFocusChanged { hadFocus = it.hasFocus; if (it.hasFocus) rf.last = i }) { content() }
}

/** Grande image de l'accueil : les listes donnent des images TMDB petites (w780) qui deviennent floues étirées sur une télé.
 *  On demande la version plus grande (w1280) de la même image ; les autres adresses sont laissées telles quelles. */
private val TMDB_SIZE = Regex("/t/p/w\\d+/")
internal fun heroImage(u: String?): String? = u?.let {
    when {
        it.contains("image.tmdb.org/t/p/") -> TMDB_SIZE.replace(it, "/t/p/w1280/")
        it.contains("images.metahub.space/background/medium/") -> it.replace("/background/medium/", "/background/large/")
        else -> it
    }
}

/** Marge du haut des écrans (le menu est maintenant une colonne à gauche, façon Netflix). */
val NavBarHeight = 28.dp
/** Largeur de la colonne de menu repliée (icônes seules). */
val RailWidth = 84.dp
/** Largeur du menu ouvert (icônes + noms) : la page est poussée d'autant. */
val RailOpenWidth = 216.dp

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun HomeScreen(nav: Nav) {
    // Profil enfant : seulement la page Kids (son accueil) et Ma liste ; ni Films, ni Séries, ni Recherche, ni Réglages
    // Profil enfant : son propre accueil (affiche + tuiles pour enfants), puis Kids (tout le catalogue enfants) et Ma liste
    val kidsOnly = Tvo.store.currentProfile.value?.kids == true
    val start = Section.HOME
    var section by rememberSaveable { mutableStateOf(start) }
    // Réglages : réservés au profil administrateur
    LaunchedEffect(section, Tvo.store.currentProfile.value?.id) { if (section == Section.SETTINGS && !Tvo.store.isAdmin(Tvo.store.currentProfile.value)) section = Section.HOME }
    LaunchedEffect(kidsOnly) { if (kidsOnly && section != Section.HOME && section != Section.KIDS && section != Section.LIST && section != Section.SEARCH) section = Section.HOME }
    val profile by Tvo.store.currentProfile.collectAsState()
    BackHandler(enabled = section != start) { section = start }
    // Accueil : Retour une fois = message, Retour une 2e fois (dans les 3 s) = quitter TVO. Jamais de sortie par erreur.
    val act = androidx.compose.ui.platform.LocalContext.current as? android.app.Activity
    var exitAsk by remember { mutableStateOf(0L) }
    fun rootBack() {
        if (System.currentTimeMillis() - exitAsk < 3000) act?.finish()
        else { exitAsk = System.currentTimeMillis(); act?.let { android.widget.Toast.makeText(it, "Appuie encore sur Retour pour quitter TVO", android.widget.Toast.LENGTH_SHORT).show() } }
    }
    // Retour depuis le contenu de l'accueil : d'abord vers le menu (comme Nuvio), puis, depuis le menu, quitter avec confirmation
    val railFr = remember { FocusRequester() }
    BackHandler(enabled = section == start) {
        if (UiStyle.grid || !runCatching { railFr.requestFocus() }.isSuccess) rootBack()
    }
    LaunchedEffect(exitAsk) { if (exitAsk > 0) { delay(3000); exitAsk = 0L } }
    val immersive = section == Section.HOME || section == Section.MOVIES || section == Section.SERIES || section == Section.KIDS || section == Section.LIVE

    // Live TV n'apparaît que si un add-on de chaînes TV est installé
    val addonsAll by Tvo.store.addons.collectAsState()
    // Live TV retiré de TVO
    val hasTv = false
    LaunchedEffect(hasTv, section) { if (!hasTv && section == Section.LIVE) section = Section.HOME }
    val navHidden = remember { mutableStateOf(false) }
    LaunchedEffect(section) { navHidden.value = false }
    val contentFr = remember { FocusRequester() }
    val railOpen = remember { mutableStateOf(false) }
    // Menu ouvert : la page glisse d'un bloc vers la droite. Elle garde sa taille : rien ne rétrécit et rien n'est recouvert.
    val railW by androidx.compose.animation.core.animateDpAsState(if (railOpen.value) RailOpenWidth else RailWidth, androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing), label = "railPush")
    // Accueil : l'image passe sous le menu, la page gère elle-même le décalage de son contenu
    val underRail = section == Section.HOME
    // Filet de sécurité : si plus rien n'a la sélection (rangée supprimée, carte recyclée…), la télécommande ne répond plus.
    // On rend alors la sélection au contenu au bout d'un instant, au lieu de laisser l'écran figé.
    var anyFocus by remember { mutableStateOf(true) }
    var pageFocus by remember { mutableStateOf(false) }
    val winFocused = androidx.compose.ui.platform.LocalWindowInfo.current.isWindowFocused
    val guardFm = androidx.compose.ui.platform.LocalFocusManager.current
    LaunchedEffect(anyFocus, winFocused) {
        if (anyFocus || !winFocused) return@LaunchedEffect
        delay(if (FocusMemory.pending) 2200 else 700) // retour d'une fiche : la carte quittée reprend d'abord la sélection
        runCatching { contentFr.requestFocus() }
        delay(300)
        if (!anyFocus) guardFm.moveFocus(androidx.compose.ui.focus.FocusDirection.Next)
    }
    Box(Modifier.fillMaxSize().onFocusChanged { anyFocus = it.hasFocus }) {
      // Fond commun sous toutes les pages : quand le menu pousse la page, la bande découverte garde le même fond (plus de coupure)
      Box(Modifier.fillMaxSize().imageBackdrop(TvoColors.Blue, null))
      androidx.compose.runtime.CompositionLocalProvider(LocalNavHidden provides navHidden, LocalRailOpen provides railOpen, LocalRailPush provides { railW - RailWidth }) {
        // En revenant du menu (flèche droite), on retrouve l'élément où l'on était, pas le plus proche à l'écran
        val grid = UiStyle.grid
        Box(Modifier.fillMaxSize().padding(start = if (grid || underRail) 0.dp else RailWidth, top = if (grid) GridBarHeight else if (immersive) 0.dp else NavBarHeight)
            .offset { androidx.compose.ui.unit.IntOffset(if (grid || underRail) 0 else (railW - RailWidth).roundToPx(), 0) }.onFocusChanged { pageFocus = it.hasFocus }.focusRequester(contentFr)) {
            PAGE_LOCK = when (section) { Section.MOVIES -> "movie"; Section.SERIES -> "series"; else -> null }
            // Passage d'une page à l'autre : fondu court et léger zoom (rapide, sans saccade, l'ancienne page part tout de suite)
            androidx.compose.animation.AnimatedContent(
                targetState = section,
                transitionSpec = {
                    // L'ancienne page disparaît (90 ms) AVANT que la nouvelle apparaisse : plus de textes superposés
                    fadeIn(androidx.compose.animation.core.tween(300, delayMillis = 110, easing = TvoEaseOut)) togetherWith
                        fadeOut(androidx.compose.animation.core.tween(110, easing = androidx.compose.animation.core.LinearEasing))
                },
                label = "section",
            ) { s ->
                when (s) {
                    Section.HOME -> if (kidsOnly) KidsHome(nav, if (grid) 0.dp else RailWidth) { section = it } else GridHome(nav, if (grid) 0.dp else RailWidth) { section = it }
                    Section.MOVIES -> BrowseSection("movie", nav)
                    Section.SERIES -> BrowseSection("series", nav)
                    Section.KIDS -> BrowseSection("kids", nav)
                    Section.LIVE -> LiveSection(nav)
                    Section.LIST -> LibrarySection(nav)
                    Section.SEARCH -> SearchSection(nav)
                    Section.SETTINGS -> SettingsSection(nav)
                }
            }
        }
        // Heure et date en haut à droite sur toutes les pages à grande affiche (l'accueil affiche déjà la sienne)
        if (!grid && section != Section.HOME && immersive) TopClock(Modifier.align(Alignment.TopEnd).padding(top = 28.dp, end = 48.dp))
        if (grid) GridTopBar(section, profile, onSelect = { section = it }, onProfile = nav.switchProfile, kidsOnly = kidsOnly, modifier = Modifier.align(Alignment.TopStart), contentFr = contentFr)
        else SideRail(section, profile, onSelect = { section = it }, onProfile = nav.switchProfile, showLive = hasTv, contentFr = contentFr, railOpen = railOpen, kidsOnly = kidsOnly, exitAtRoot = if (section == start) ({ rootBack() }) else null, railFr = railFr, pageHasFocus = { pageFocus })
        if (exitAsk > 0) Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 36.dp).clip(SquircleShape(28.dp))
            .background(Color(0xF0101626)).border(1.dp, Color.White.copy(alpha = 0.14f), SquircleShape(28.dp)).padding(horizontal = 22.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Close, null, Modifier.size(20.dp), tint = TvoColors.Blue)
            Text("Appuie encore sur Retour pour quitter TVO", Modifier.padding(start = 12.dp), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
        }
      }
    }
}

/**
 * Menu en colonne à gauche (façon Netflix TV) : icônes seules, la section active est marquée d'un trait bleu.
 * Quand on va dans le menu à la télécommande, il s'élargit et affiche les noms ; il se replie en revenant au contenu.
 * Ordre logique : profil, Recherche, puis les sections, et Réglages en bas.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun SideRail(current: Section, profile: Profile?, onSelect: (Section) -> Unit, onProfile: () -> Unit, showLive: Boolean = true, contentFr: FocusRequester? = null,
                     railOpen: androidx.compose.runtime.MutableState<Boolean>, kidsOnly: Boolean = false, exitAtRoot: (() -> Unit)? = null, railFr: FocusRequester? = null, pageHasFocus: () -> Boolean = { false }) {
    val ctxUp = androidx.compose.ui.platform.LocalContext.current
    val open = railOpen.value
    val currentFr = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val w by androidx.compose.animation.core.animateDpAsState(if (open) RailOpenWidth else RailWidth, androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing), label = "rail")
    val items = if (kidsOnly) listOf(Section.SEARCH, Section.HOME, Section.KIDS, Section.LIST)
        else listOf(Section.SEARCH) + Section.entries.filter { it.inRail && (it != Section.LIVE || showLive) }
    // On ne quitte le menu que volontairement : flèche droite, OK ou Retour. Si un écran « vole » la sélection
    // (en se chargeant), on la remet tout de suite sur l'élément du menu.
    var leaving by remember { mutableStateOf(false) }
    // À l'ouverture, le menu reste réduit : le focus part sur la page, le menu ne s'ouvre qu'en y allant exprès
    var settled by remember { mutableStateOf(false) }
    // Sauf si la page a déjà repris la sélection : au retour d'une fiche, elle était volée à l'affiche quittée
    LaunchedEffect(Unit) { delay(500); if (!railOpen.value && !pageHasFocus()) runCatching { contentFr?.requestFocus() }; settled = true }
    fun leave() { leaving = true; runCatching { contentFr?.requestFocus() } }
    // Passer sur Films, Séries, Kids, Ma liste… affiche la page directement (petit délai pour ne pas tout charger en descendant vite)
    var hover by remember { mutableStateOf<Section?>(null) }
    // Élément du menu qui a le focus : un seul est allumé à la fois (la page courante s'éteint quand on en survole une autre)
    var railFocus by remember { mutableStateOf<Section?>(null) }
    // Menu en icônes seules : passer sur une icône ne change pas de page, seul OK l'ouvre
    var railHasFocus by remember { mutableStateOf(false) }
    // Retour dans le menu (ouvert ou replié) : on revient sur l'écran, jamais quitter section/app
    BackHandler(enabled = open || railHasFocus) { if (exitAtRoot != null) exitAtRoot() else leave() }
    Box(Modifier.fillMaxHeight().width(w)) {
        // Fond translucide replié ; plus dense ouvert (la page est poussée à droite, rien n'est recouvert)
        Box(Modifier.fillMaxSize().background(if (open) Brush.horizontalGradient(0f to Color(0x3303050C), 1f to Color.Transparent)
            else Brush.horizontalGradient(0f to Color(0x1A03050C), 1f to Color.Transparent)))
        // Sur l'accueil l'affiche passe sous le menu : le menu ouvert se pose dessus (fond plus dense pour rester lisible)
        if (open && current == Section.HOME) Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color(0xB303050C), 1f to Color.Transparent)))
        Column(
            (if (railFr != null) Modifier.focusRequester(railFr) else Modifier).fillMaxHeight().fillMaxWidth().padding(vertical = 26.dp)
                .onFocusChanged { f ->
                    railHasFocus = f.hasFocus
                    if (!f.hasFocus) railFocus = null
                    if (f.hasFocus) { leaving = false; if (settled) railOpen.value = true }
                    else if (railOpen.value && !leaving) scope.launch { delay(40); runCatching { currentFr.requestFocus() } }
                    else railOpen.value = false
                }
                .onPreviewKeyEvent { e ->
                    if (e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown && e.key == androidx.compose.ui.input.key.Key.DirectionRight) leaving = true
                    // Flèche gauche dans le menu : affiche les noms (encore une fois : les cache)
                    if (e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown && e.key == androidx.compose.ui.input.key.Key.DirectionLeft && settled) { railOpen.value = !railOpen.value; true } else false
                }
                .focusProperties {
                    // On n'entre dans le menu que par la flèche gauche (ou par code). Haut/Bas depuis la page ne doivent jamais
                    // « glisser » dans le menu quand il n'y a plus rien en dessous : le mouvement est simplement annulé.
                    enter = { dir -> if (dir == androidx.compose.ui.focus.FocusDirection.Up || dir == androidx.compose.ui.focus.FocusDirection.Down || dir == androidx.compose.ui.focus.FocusDirection.Right) FocusRequester.Cancel else currentFr }
                    // Flèche droite : retour sur l'élément quitté dans l'écran (pas le plus proche du menu). Haut/Bas ne sortent pas du menu.
                    exit = { dir -> when (dir) {
                        androidx.compose.ui.focus.FocusDirection.Right -> contentFr ?: FocusRequester.Default
                        androidx.compose.ui.focus.FocusDirection.Up, androidx.compose.ui.focus.FocusDirection.Down -> FocusRequester.Cancel
                        else -> FocusRequester.Default
                    } }
                }.focusGroup(),
            horizontalAlignment = Alignment.Start,
        ) {
            if (profile != null) Surface(
                onClick = onProfile, modifier = Modifier.padding(start = 20.dp).size(44.dp).onFocusChanged { if (it.hasFocus) railFocus = null },
                shape = ClickableSurfaceDefaults.shape(SquircleShape(44.dp * 0.23f)),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
                colors = ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, focusedContainerColor = Color.Transparent),
                border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(3.dp, Color.White), shape = SquircleShape(44.dp * 0.23f))),
            ) { Avatar(profile.name, profile.color, 44.dp, icon = profile.icon) }
            Spacer(Modifier.weight(1f))
            items.forEach { s -> RailItem(s, s == current && (railFocus == null || railFocus == s), open, (if (s == current) Modifier.focusRequester(currentFr) else Modifier).onFocusChanged { if (it.hasFocus) { hover = s; railFocus = s } }) {
                onSelect(s); scope.launch { delay(80); leave() } } }
            Spacer(Modifier.weight(1f))
            // Mise à jour pas encore installée : toujours accessible ici, même après « Plus tard »
            app.tvo.tv.PendingUpdate.release.value?.let { r ->
                if (r.versionCode > app.tvo.tv.BuildConfig.VERSION_CODE) RailItem(null, false, open, Modifier.onFocusChanged { if (it.hasFocus) railFocus = null }, label = app.tvo.tv.PendingUpdate.progress.value?.let { "Téléchargement ${(it * 100).toInt()} %" } ?: "Mise à jour", icon = UpdateIcon, accent = true) { app.tvo.tv.PendingUpdate.go(ctxUp) }
            }
            if (!kidsOnly && Tvo.store.isAdmin(profile)) RailItem(Section.SETTINGS, current == Section.SETTINGS && (railFocus == null || railFocus == Section.SETTINGS), open, (if (current == Section.SETTINGS) Modifier.focusRequester(currentFr) else Modifier).onFocusChanged { if (it.hasFocus) railFocus = Section.SETTINGS }) { onSelect(Section.SETTINGS); scope.launch { delay(80); leave() } }
        }
    }
}

@Composable
private fun RailItem(s: Section?, on: Boolean, open: Boolean, modifier: Modifier, label: String = s?.label ?: "", icon: ImageVector? = s?.icon, accent: Boolean = false, onClick: () -> Unit) {
    Box(modifier.fillMaxWidth().height(50.dp)) {
        Surface(
            onClick = onClick,
            modifier = Modifier.align(Alignment.CenterStart).padding(start = 16.dp, end = 10.dp).let { if (open) it else it.size(52.dp, 46.dp) },
            shape = ClickableSurfaceDefaults.shape(SquircleShape(12.dp)),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.03f),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = if (on) Color.White.copy(alpha = 0.14f) else Color.Transparent,
                contentColor = if (on || accent) Color.White else Color(0xFFB4BCD2),
                focusedContainerColor = Color.White, focusedContentColor = Color.Black,
            ),
        ) {
            Row(Modifier.height(42.dp).padding(start = 14.dp, end = if (open) 16.dp else 14.dp), verticalAlignment = Alignment.CenterVertically) {
                when {
                    icon != null -> if (accent) Icon(icon, label, Modifier.size(24.dp), tint = TvoColors.Blue) else Icon(icon, label, Modifier.size(24.dp))
                    s != null && s.res != 0 -> Icon(painterResource(s.res), label, Modifier.size(24.dp))
                }
                if (open) Text(label, Modifier.padding(start = 14.dp), fontSize = 16.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun TopNav(current: Section, profile: Profile?, onSelect: (Section) -> Unit, onProfile: () -> Unit, hidden: Boolean = false, showLive: Boolean = true) {
    val ctxUp = androidx.compose.ui.platform.LocalContext.current
    val currentFr = remember { FocusRequester() }
    Row(
        Modifier.fillMaxWidth().height(NavBarHeight).alpha(if (hidden) 0f else 1f)
            .background(Brush.verticalGradient(0f to Color(0xF20A0F1E), 0.7f to Color(0x990A0F1E), 1f to Color.Transparent))
            .padding(horizontal = 48.dp).focusProperties { enter = { currentFr } },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        app.tvo.tv.ui.TvoLogo(Modifier.height(30.dp))
        Spacer(Modifier.width(34.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Section.entries.filter { it.inRail && (it != Section.LIVE || showLive) }.forEach { s ->
                val on = s == current
                Surface(
                    onClick = { onSelect(s) },
                    modifier = if (on) Modifier.focusRequester(currentFr) else Modifier,
                    shape = ClickableSurfaceDefaults.shape(SquircleShape(10.dp)),
                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = Color.Transparent,
                        contentColor = if (on) Color.White else TvoColors.Muted,
                        focusedContainerColor = Color.White, focusedContentColor = Color.Black,
                    ),
                ) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(s.label, fontSize = 16.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium)
                        Box(Modifier.padding(top = 3.dp).size(width = 18.dp, height = 3.dp).clip(SquircleShape(2.dp))
                            .background(if (on) TvoColors.Blue else Color.Transparent))
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        // Mise à jour pas encore installée : toujours accessible ici, même après « Plus tard »
        app.tvo.tv.PendingUpdate.release.value?.let { r ->
            if (r.versionCode > app.tvo.tv.BuildConfig.VERSION_CODE) {
                Surface(
                    onClick = { app.tvo.tv.PendingUpdate.go(ctxUp) },
                    shape = ClickableSurfaceDefaults.shape(SquircleShape(20.dp)),
                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
                    colors = ClickableSurfaceDefaults.colors(containerColor = Color(0xFF3D7CFF), contentColor = Color.White,
                        focusedContainerColor = Color.White, focusedContentColor = Color.Black),
                ) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.KeyboardArrowUp, null, Modifier.size(20.dp))
                        Text("Mise à jour", Modifier.padding(start = 6.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.width(12.dp))
            }
        }
        RoundIconButton(Icons.Default.Search, "Recherche", if (current == Section.SEARCH) Modifier.focusRequester(currentFr) else Modifier) { onSelect(Section.SEARCH) }
        Spacer(Modifier.width(10.dp))
        RoundIconButton(Icons.Default.Settings, "Réglages", if (current == Section.SETTINGS) Modifier.focusRequester(currentFr) else Modifier) { onSelect(Section.SETTINGS) }
        Spacer(Modifier.width(12.dp))
        if (profile != null) Surface(
            onClick = onProfile, modifier = Modifier.size(40.dp),
            shape = ClickableSurfaceDefaults.shape(SquircleShape(10.dp)),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
            colors = ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, focusedContainerColor = Color.Transparent),
            border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(2.dp, Color.White), shape = SquircleShape(10.dp))),
        ) { Avatar(profile.name, profile.color, 40.dp, icon = profile.icon) }
    }
}

@Composable
internal fun RoundIconButton(icon: ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick, modifier = modifier.size(40.dp),
        shape = ClickableSurfaceDefaults.shape(SquircleShape(6.dp)),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
        colors = ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, contentColor = TvoColors.Text,
            focusedContainerColor = Color.White, focusedContentColor = Color.Black),
    ) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(icon, label, Modifier.size(22.dp)) } }
}

/**
 * Écran « immersif » façon Netflix : grande image en fond qui suit la carte sélectionnée,
 * infos et boutons en haut, rangées de cartes paysage en dessous.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun Immersive(hero: List<MetaPreview>, nav: Nav, key: Any?, rows: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    var selected by remember(key) { mutableStateOf<MetaPreview?>(null) }
    var heroIndex by remember(hero) { mutableStateOf(0) }
    var mState by remember(key) { mutableStateOf<MetaPreview?>(null) }
    var logoState by remember(key) { mutableStateOf<String?>(null) }
    var logoDark by remember(key) { mutableStateOf(false) }
    val m = mState
    val logo = logoState
    val target = selected ?: hero.getOrNull(heroIndex)
    LaunchedEffect(hero, selected) { if (selected == null && hero.size > 1) while (true) { delay(9000); heroIndex = (heroIndex + 1) % hero.size } }
    val watchFr = remember(key) { FocusRequester() }
    val library by Tvo.store.library.collectAsState()
    var inRows by remember(key) { mutableStateOf(false) }
    var heroOn by remember(key) { mutableStateOf(false) }
    val ctxH = androidx.compose.ui.platform.LocalContext.current

    // Bannière fluide : on prépare TOUT (résumé, logo, image) avant de changer d'affiche, puis on change d'un seul coup.
    // Avant, le titre, le logo, le résumé et l'image arrivaient les uns après les autres : l'écran sautait.
    LaunchedEffect(target) {
        val t = target ?: return@LaunchedEffect
        if (mState == null) mState = t else delay(200)
        val special = t.type in listOf("tv", "channel", "genre", "platform", "collection", "person")
        val merged = kotlinx.coroutines.withTimeoutOrNull(3500) {
            var out = t
            if (!special && t.description.isNullOrBlank()) {
                val f = runCatching { Tvo.client.metaCache["${t.type}/${t.id}"]?.preview ?: Tvo.client.meta(Tvo.store.allowed(Tvo.store.addons.value), t.type, t.id)?.preview }.getOrNull()
                if (f != null) out = t.copy(description = f.description, genres = t.genres.ifEmpty { f.genres }, releaseInfo = t.releaseInfo ?: f.releaseInfo,
                    imdbRating = t.imdbRating ?: f.imdbRating, logo = t.logo ?: f.logo, background = t.background ?: f.background)
            } else if (t.type == "person") {
                runCatching { app.tvo.tv.data.Tmdb.person(t.id.removePrefix("person:")) }.getOrNull()?.let { pg ->
                    out = t.copy(description = pg.bio?.takeIf { it.isNotBlank() } ?: t.description, releaseInfo = "${pg.works.size} films et séries")
                }
            }
            out
        } ?: t
        val lg = merged.logo ?: if (!special && app.tvo.tv.data.Tmdb.enabled) kotlinx.coroutines.withTimeoutOrNull(2000) { runCatching { app.tvo.tv.data.Tmdb.logo(merged.type, merged.id) }.getOrNull() } else null
        // Images chargées en mémoire avant l'affichage
        kotlinx.coroutines.withTimeoutOrNull(2500) {
            val loader = coil.Coil.imageLoader(ctxH)
            listOfNotNull(heroImage(merged.background ?: merged.poster), lg).forEach { u -> runCatching { loader.execute(coil.request.ImageRequest.Builder(ctxH).data(u).build()) } }
        }
        val dk = lg != null && logoIsDark(ctxH, lg)
        mState = merged; logoState = lg; logoDark = dk
    }
    val navHidden = LocalNavHidden.current
    LaunchedEffect(inRows) { navHidden.value = inRows }
    // Quand l'affiche à la une arrive (changement de page), elle apparaît en fondu au lieu de surgir d'un coup
    val heroAlpha by androidx.compose.animation.core.animateFloatAsState(if (m != null) 1f else 0f, androidx.compose.animation.core.tween(520, easing = TvoEaseOut), label = "heroIn")
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = heroAlpha }) {
        if (m != null) {
            val tv = m.type == "tv" || m.type == "channel"
            // Grande image à droite, fondue vers la gauche (façon Nuvio / Netflix)
            // L'image s'efface en transparence vers la gauche et vers le bas : elle se fond dans le fond d'ambiance,
            // quelle que soit sa couleur (avant : un dégradé noir qui laissait un trait vertical net)
            Box(Modifier.fillMaxWidth(0.68f).fillMaxHeight(0.7f).align(Alignment.TopEnd)
                .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(Brush.horizontalGradient(0f to Color.Transparent, 0.42f to Color.Black.copy(alpha = 0.75f), 0.7f to Color.Black),
                        blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
                    drawRect(Brush.verticalGradient(0.55f to Color.Black, 1f to Color.Transparent),
                        blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
                }) {
                FbImage(heroImage(m.background ?: m.poster), m.id, false, null,
                    Modifier.fillMaxSize().let { if (tv) it.padding(60.dp) else it },
                    contentScale = if (tv) ContentScale.Fit else ContentScale.Crop, alignment = if (m.type == "person") Alignment.TopCenter else Alignment.Center)
            }
        }
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(start = 48.dp, top = if (inRows) 22.dp else NavBarHeight + 4.dp).width(470.dp).height(190.dp)) {
                if (m != null) {
                    var bannerLogoFail by remember(logo) { mutableStateOf(false) }
                    if (logo != null && m.type == "platform") Row(verticalAlignment = Alignment.CenterVertically) {
                        AsyncImage(logo, m.name, Modifier.size(72.dp).clip(SquircleShape(16.dp)), contentScale = ContentScale.Crop)
                        Spacer(Modifier.width(16.dp))
                        Text(m.name, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1)
                    }
                    else if (logo != null && !bannerLogoFail) AsyncImage(logo, m.name, Modifier.height(52.dp).fillMaxWidth(0.75f), contentScale = ContentScale.Fit, alignment = Alignment.BottomStart,
                        colorFilter = if (logoDark) WhiteLogoFilter else null, onError = { bannerLogoFail = true })
                    else StyledTitle(m.name, 34)
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (m.type == "genre") "Catégorie  •  Films et séries" else if (m.type == "platform") (if (m.id.startsWith("platform:comp:")) "Studio" else "Plateforme") + "  •  Films et séries" else if (m.type == "collection") "Saga  •  Tous les films" else if (m.type == "person") listOfNotNull("Acteur / actrice", m.releaseInfo).joinToString("  •  ")
                        else listOfNotNull(typeLabel(m.type, plural = false), m.genres.firstOrNull()?.let { genreLabel(it) }, m.releaseInfo).joinToString("  •  "),
                        fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TvoColors.Text.copy(alpha = 0.9f), maxLines = 1)
                        if (m.imdbRating != null) Text("★ ${m.imdbRating}", Modifier.padding(start = 12.dp), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TvoColors.Cyan)
                    }
                    if (!m.description.isNullOrBlank()) Text(m.description, Modifier.padding(top = 8.dp), fontSize = 13.sp,
                        color = TvoColors.Text.copy(alpha = 0.85f), maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 18.sp)
                    val inList = library.any { it.id == m.id }
                    if (!inRows) Row(Modifier.padding(top = 12.dp).onFocusChanged { heroOn = it.hasFocus }, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        BlueButton("Regarder", { nav.openMeta(m) }, filled = true, icon = Icons.Default.PlayArrow, modifier = Modifier.focusRequester(watchFr))
                        BlueButton(if (inList) "Dans ma liste" else "Ma liste", {
                            Tvo.store.toggleLibrary(app.tvo.tv.data.LibraryItem(m.id, m.type, m.name, m.poster, m.background))
                        }, filled = false, icon = if (inList) Icons.Default.Check else Icons.Default.Add)
                    }
                }
            }
            androidx.compose.runtime.CompositionLocalProvider(LocalSelect provides { selected = it }, androidx.compose.foundation.gestures.LocalBringIntoViewSpec provides RowTopSpec) {
                Box(Modifier.fillMaxWidth().weight(1f)) {
                    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
                    val upScope = rememberCoroutineScope()
                    val fm = androidx.compose.ui.platform.LocalFocusManager.current
                    val deepRows by remember { androidx.compose.runtime.derivedStateOf { listState.firstVisibleItemIndex > 1 } }
                    // Retour depuis une rangée du bas : on remonte en haut sur « Regarder » (comme Netflix) ; le Retour suivant garde son rôle
                    BackToTop(deepRows && inRows) {
                        // « Regarder » n'existe que hors des rangées : on le fait réapparaître d'abord, sinon la sélection restait perdue plus bas
                        listState.scrollToItem(0); inRows = false; androidx.compose.runtime.withFrameNanos { }; androidx.compose.runtime.withFrameNanos { }; runCatching { watchFr.requestFocus() } }
                    LazyColumn(
                        // Haut : remonte d'une seule rangée à la fois ; l'en-tête n'est atteint qu'en étant sur la première rangée
                        // Haut : la télécommande cherche d'abord normalement la rangée du dessus (fonctionne partout, même tout en bas).
                        // Seulement si rien n'est trouvé alors que la liste n'est pas en haut : on remonte d'une rangée, on attend
                        // que l'écran soit redessiné, puis on réessaie. Jamais de touche « avalée » sans effet.
                        Modifier.fillMaxSize().onFocusChanged { inRows = it.hasFocus }.onPreviewKeyEvent { e ->
                            if (e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown && e.key == androidx.compose.ui.input.key.Key.DirectionUp) {
                                if (fm.moveFocus(androidx.compose.ui.focus.FocusDirection.Up)) true
                                else if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
                                    upScope.launch {
                                        listState.scrollToItem((listState.firstVisibleItemIndex - 1).coerceAtLeast(0))
                                        androidx.compose.runtime.withFrameNanos { }
                                        androidx.compose.runtime.withFrameNanos { }
                                        fm.moveFocus(androidx.compose.ui.focus.FocusDirection.Up)
                                    }
                                    true
                                } else {
                                    // Tout en haut : rien au-dessus (le menu est à gauche), on remonte donc sur « Regarder » de l'affiche
                                    upScope.launch {
                                        inRows = false
                                        androidx.compose.runtime.withFrameNanos { }
                                        androidx.compose.runtime.withFrameNanos { }
                                        runCatching { watchFr.requestFocus() }
                                    }
                                    true
                                }
                            } else false
                        },
                        state = listState,
                        contentPadding = PaddingValues(top = 4.dp, bottom = 80.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        content = rows,
                    )
                    // Fondu doux en bas : seulement une fois la liste défilée — sur le premier écran,
                    // il recouvrirait la première rangée d'affiches (lot C : premier écran complet).
                    if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(70.dp)
                        .background(Brush.verticalGradient(0f to Color.Transparent, 1f to TvoColors.Bg.copy(alpha = 0.92f))))
                }
            }
        }
    }
    // Arrivée sur l'écran (ou retour d'une autre page) : la sélection va sur « Regarder ». On réessaie quelques fois,
    // le bouton n'étant pas toujours dessiné au premier essai (sinon plus rien n'était sélectionné au retour).
    val railOpenState = LocalRailOpen.current
    LaunchedEffect(key, m != null) {
        if (m != null) repeat(8) {
            if (railOpenState.value) return@LaunchedEffect
            delay(if (it == 0) 150 else 120)
            // Le Top 10 a déjà pris la sélection à l'ouverture : on ne la lui reprend pas (sinon elle sautait sans arrêt entre les deux)
            if (inRows || heroOn || FocusMemory.pending || app.tvo.tv.TvoKeys.topClaimed == app.tvo.tv.TvoKeys.pageStart) return@LaunchedEffect
            // Retour d'une fiche : si la sélection restaurée est déjà dans les rangées, ne pas la voler vers Regarder
            runCatching { watchFr.requestFocus() }
        }
    }
}

/** Bouton des grandes affiches (accueil, films, séries, Kids) : même forme et mêmes couleurs partout. Choisi = blanc. */
@Composable
fun BlueButton(text: String, onClick: () -> Unit, filled: Boolean, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val shape = RoundedCornerShape(50)
    Surface(
        onClick = onClick, modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(shape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (filled) TvoColors.Blue else Color.White.copy(alpha = 0.16f), contentColor = Color.White,
            focusedContainerColor = Color.White, focusedContentColor = Color.Black),
    ) {
        Row(Modifier.height(42.dp).padding(start = if (icon != null) 16.dp else 22.dp, end = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) { Icon(icon, null, Modifier.size(22.dp)); Spacer(Modifier.width(8.dp)) }
            Text(text, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

/** Raccourcis des pages Films et Séries : mêmes tuiles que l'accueil. */
@Composable
private fun ExploreTiles(type: String, nav: Nav) {
    val cats = if (type == "movie") listOf("now_playing" to "Au cinéma", "c_m_box" to "Box-office", "trending" to "Tendances", "recent_pop" to "Nouveautés", "top_rated" to "Les mieux notés", "upcoming" to "Bientôt")
        else listOf("latest_tv" to "Nouvelles séries", "trending" to "Tendances", "on_the_air" to "En cours", "f_s_mini" to "Mini-séries", "top_rated" to "Les mieux notées", "anime" to "Animés")
        // Box-office et mini-séries viennent du fichier en ligne : pas de tuile tant qu'il n'est pas chargé
        .filter { (id, _) -> id !in setOf("c_m_box", "f_s_mini") || app.tvo.tv.data.Tmdb.remoteName(id) != null }
    if (!app.tvo.tv.data.Tmdb.enabled) return
    val images = tileImages(type, cats)
    PanelSection("Explorer") {
        val rf = rememberRowFocus()
        LazyRow(Modifier.rowEnter(rf), contentPadding = PaddingValues(horizontal = 48.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(cats, key = { _, c -> c.first }) { i, c -> RowItem(rf, i) {
                GridTileView(GridTile(c.second, images[c.first]) { nav.openGenre(type, "cat:${c.first}") }, Modifier.width(156.dp))
            } }
        }
    }
}

/** « Selon ton humeur » : les moods en tuiles colorées ; chacun ouvre sa page complète. */
@Composable
private fun MoodTiles(type: String, nav: Nav) {
    val moods = remember(type, app.tvo.tv.data.Tmdb.remoteRev.intValue) { app.tvo.tv.data.Tmdb.moods(type) }
    if (moods.isEmpty() || !app.tvo.tv.data.Tmdb.enabled) return
    val images = tileImages(type, moods.map { it.id to it.label })
    PanelSection("Selon ton humeur") {
        val rf = rememberRowFocus()
        LazyRow(Modifier.rowEnter(rf), contentPadding = PaddingValues(horizontal = 48.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(moods, key = { _, m -> m.id }) { i, m -> RowItem(rf, i) {
                GridTileView(GridTile(m.label, images[m.id], emoji = m.emoji, tint = Color(m.color)) { nav.openGenre(type, "cat:${m.id}") }, Modifier.width(156.dp))
            } }
        }
    }
}

/** Une image différente par tuile (le même film est souvent premier partout). */
@Composable
private fun tileImages(type: String, cats: List<Pair<String, String>>): Map<String, String> {
    val images by produceState<Map<String, String>>(emptyMap(), type, cats, Tvo.refreshEpoch.intValue) {
        val used = HashSet<String>(); val out = HashMap<String, String>()
        for ((id, label) in cats) {
            val m = runCatching { app.tvo.tv.data.Tmdb.catalog(CatalogDef(type, id, label), emptyMap()) }.getOrDefault(emptyList()).firstOrNull { it.background != null && used.add(it.id) }
            if (m != null) { out[id] = m.background!!; value = HashMap(out) }
        }
    }
    return images
}

fun applyHome(rows: List<RowSource>, h: app.tvo.tv.data.HomeLayout): List<RowSource> =
    rows.filter { it.key !in h.hidden }.sortedBy { r -> h.order.indexOf(r.key).let { if (it < 0) Int.MAX_VALUE else it } }

data class RowSource(val key: String, val title: String, val addon: Addon, val cat: CatalogDef, val extra: Map<String, String> = emptyMap())

private val homeGenres = listOf("Action", "Comedy", "Animation", "Sci-Fi", "Horror", "Thriller", "Drama", "Documentary")
/** Profil enfant : seulement les catégories qui ont des titres adaptés (croisés avec « Famille »). */
/** Pages Films / Séries : toutes les catégories qui existent vraiment pour ce type, dans un ordre logique. */
private val movieGenres = listOf("Action", "Adventure", "Comedy", "Drama", "Thriller", "Horror", "Sci-Fi", "Fantasy", "Animation", "Family", "Crime", "Mystery", "Romance", "War", "History", "Western", "Documentary")
private val seriesGenres = listOf("Action", "Comedy", "Drama", "Crime", "Mystery", "Sci-Fi", "Animation", "Family", "Documentary", "War", "Western")
private val kidsGenres = listOf("Animation", "Comedy", "Family", "Adventure", "Fantasy")

fun buildRows(addons: List<Addon>, type: String?, kidsAllowed: Boolean = addons.isNotEmpty() && addons.all { a -> a.manifest.catalogs.all { it.id.startsWith("kids") } }): List<RowSource> {
    val rows = mutableListOf<RowSource>()
    addons.forEach { a ->
        a.manifest.catalogs.filter { !it.requiresExtra && !Regex("talk", RegexOption.IGNORE_CASE).containsMatchIn(it.id + " " + it.name) && (type == null || it.type == type) && it.id != "popular" && (kidsAllowed || !it.id.startsWith("kids")) }.forEach { c ->
            val title = when (a.manifest.id) {
                "com.linvo.cinemeta" -> catalogTitle(c.type, c.name)
                "tmdb", "tvo.freetv.fr" -> c.name
                else -> "${c.name} · ${a.manifest.name}"
            }
            rows += RowSource("${a.url}|${c.type}|${c.id}", title, a, c)
        }
    }
    // Ordre logique (voir Tmdb.rank) ; tri stable : les autres add-ons gardent leur place relative
    return rows.withIndex().sortedWith(compareBy({ app.tvo.tv.data.Tmdb.rank(it.value.cat.type, it.value.cat.id, it.value.extra.containsKey("genre")) }, { it.index })).map { it.value }
}

private const val ADDON_ROWS = 3
/** Rangées d'une page : sans les catalogues réservés aux tuiles, et pas plus de 3 rangées d'add-ons (le reste s'ouvre depuis Découvrir). Même règle dans app.js. */
fun pageRows(rows: List<RowSource>): List<RowSource> {
    var n = 0
    // Une rangée d'add-on qui porte le même nom qu'une autre (ou qu'une rangée TVO) fait double emploi
    fun same(r: RowSource) = r.cat.type + "|" + norm(r.cat.name)
    val names = rows.filter { it.addon.url == app.tvo.tv.data.Tmdb.URL && it.cat.id !in app.tvo.tv.data.Tmdb.noRow }.map(::same).toHashSet()
    return rows.filter { if (it.addon.url == app.tvo.tv.data.Tmdb.URL) it.cat.id !in app.tvo.tv.data.Tmdb.noRow else names.add(same(it)) && ++n <= ADDON_ROWS }
}

// Catégories en plus (même liste que sur mobile : MORE_ROWS et KIDS_MORE dans app.js)
private val MORE_MOVIES = listOf("Comedy" to "Comédies", "Action" to "Films d'action", "Adventure" to "Films d'aventure", "Sci-Fi" to "Science-fiction", "Fantasy" to "Films fantastiques",
    "Horror" to "Films d'horreur", "Thriller" to "Thrillers", "Romance" to "Films romantiques", "Family" to "Films en famille", "Animation" to "Films d'animation", "Documentary" to "Documentaires", "War" to "Films de guerre")
private val MORE_SERIES = listOf("Comedy" to "Séries comiques", "Action" to "Séries d'action", "Drama" to "Séries dramatiques", "Mystery" to "Séries à mystère", "Animation" to "Séries d'animation",
    "Family" to "Séries en famille", "Documentary" to "Séries documentaires à voir", "War" to "Séries de guerre", "Western" to "Westerns")
private val MORE_KIDS = listOf(Triple("kids_magic", "movie", "Magie et mondes imaginaires"), Triple("kids_tv_fun", "series", "Séries pour rire"), Triple("kids_music", "movie", "Films en musique"),
    Triple("kids_tv_adv", "series", "Séries d'aventure"), Triple("kids_classic", "movie", "Grands classiques"))
private fun moreRows(type: String?, kidsProfile: Boolean): List<RowSource> {
    if (!app.tvo.tv.data.Tmdb.enabled) return emptyList()
    val tmdb = app.tvo.tv.data.Tmdb.live()
    fun row(id: String, t: String, name: String) = RowSource("more|$t|$id", name, tmdb, app.tvo.tv.data.CatalogDef(t, id, name))
    return when {
        type == "kids" -> MORE_KIDS.map { (id, t, name) -> row(id, t, name) }
        kidsProfile -> emptyList()
        type == "movie" -> MORE_MOVIES.map { (g, name) -> row("gen_${g}_pop", "movie", name) }
        type == "series" -> MORE_SERIES.map { (g, name) -> row("gen_${g}_pop", "series", name) }
        else -> emptyList()
    }
}

@Composable
fun BrowseSection(type: String?, nav: Nav) {
    val store = Tvo.store
    LaunchedEffect(Unit) { if (type == null) app.tvo.tv.TvoKeys.pageStart = android.os.SystemClock.uptimeMillis() }
    LaunchedEffect(Unit) { app.tvo.tv.data.Sync.syncInBackground() } // récupère la position exacte venant des autres appareils
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val rawAddons by store.addons.collectAsState()
    val tmdbKey by store.tmdbKey.collectAsState()
    val prof by store.currentProfile.collectAsState()
    val catsRev = app.tvo.tv.data.Tmdb.remoteRev.intValue
    val addons = remember(rawAddons, tmdbKey, prof, catsRev) { app.tvo.tv.data.Tmdb.withTmdb(store.allowed(rawAddons), tmdbKey, prof?.kids == true) }
    val progress by store.progress.collectAsState()
    val library by store.library.collectAsState()
    val home by store.home.collectAsState()
    val kidsPage = type == "kids"
    var kidsFilter by remember { mutableStateOf("all") }
    val rows = remember(addons, type, home, kidsFilter) {
        if (kidsPage) buildRows(addons, null, true).filter { r ->
            r.cat.id.startsWith("kids") && (kidsFilter == "all" || KIDS_TILES.firstOrNull { it.key == kidsFilter }?.ids?.contains(r.cat.id) == true)
        }.let { if (kidsFilter == "all") pageRows(it) + moreRows(type, true) else it }
        else pageRows(applyHome(buildRows(addons, type), home)) + moreRows(type, prof?.kids == true)
    }
    val epoch = Tvo.refreshEpoch.intValue
    val kidsAny = kidsPage || prof?.kids == true
    // Films et Séries : les titres du Top 10, déjà en haut de la page, ne reviennent pas dans les rangées
    val seen = remember(rows, epoch) {
        SeenRows(rows.map { it.key }, if (rows.size <= 3) 1 else SeenRows.MIN,
            if (kidsAny || type == null || "top10" in home.hidden) null else suspend { app.tvo.tv.data.Tmdb.top10(type) })
    }
    val hidden = if (type == null) home.hidden else emptyList()
    // Page Kids : seulement les reprises du profil enfant. Ouverte depuis un profil adulte, elle ne montre rien de ce qu'il regarde
    val cont = kidsOnlyList(remember(progress, type, prof) { if (kidsPage && prof?.kids != true) emptyList() else store.continueWatching(progress).filter { kidsPage || type == null || it.type == type } }) { MetaPreview(it.metaId, it.type, it.name, it.poster, it.background) } // page Kids aussi : l'enfant reprend son film ou sa série
    val lib = kidsOnlyList(remember(library, progress, type) { if (kidsPage) emptyList() else app.tvo.tv.data.Started.myList(library, store.continueWatching(progress)).filter { type == null || it.type == type } }) { it.toPreview() }
    // En-tête : à l'allumage de la télé, la connexion n'est pas toujours prête. On réessaie (jusqu'à ~30 s)
    // et on passe aux rangées suivantes si la première ne répond pas, au lieu de laisser l'en-tête vide.
    val heroItems by produceState<List<MetaPreview>>(emptyList(), rows.firstOrNull()?.key, epoch) {
        val cands = rows.take(4)
        // Accueil : l'en-tête montre le Top 10 de la semaine (profil enfant : ses catalogues enfants)
        val top = type == null && prof?.kids != true && app.tvo.tv.data.Tmdb.enabled
        for (attempt in 0 until 6) {
            if (top) {
                val t = runCatching { app.tvo.tv.data.Tmdb.top10(null) }.getOrNull().orEmpty().filter { it.background != null || it.poster != null }
                if (t.size >= 3) { value = t.take(app.tvo.tv.data.Featured.HERO_MAX); return@produceState }
            }
            for (r in cands) {
                val got = runCatching { Tvo.client.catalog(r.addon, r.cat, r.extra) }.getOrNull().orEmpty()
                    .filter { it.background != null || it.poster != null }
                if (got.isNotEmpty()) { value = got.take(app.tvo.tv.data.Featured.HERO_MAX); return@produceState }
            }
            delay(2000L + attempt * 2000L)
        }
    }

    Immersive(heroItems, nav, key = type) {
        if (cont.isNotEmpty() && "continue" !in hidden) item(key = "continue") {
            val select = LocalSelect.current
            PanelSection(when (type) { "movie" -> "Films à terminer"; "series" -> "Séries à terminer"; else -> "Continuer à regarder" }) {
                val rf = rememberRowFocus()
                LazyRow(Modifier.rowEnter(rf), contentPadding = PaddingValues(horizontal = 48.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    itemsIndexed(cont, key = { ki, it -> "${it.metaId}#$ki" }) { idx, p -> RowItem(rf, idx) {
                        var menu by remember { mutableStateOf(false) }
                        ContinueMenuHost(p, menu, nav, ctx, scope) { menu = false }
                        WideCard(
                            image = p.background ?: p.poster,
                            title = p.name,
                            subtitle = app.tvo.tv.data.Started.label(p, fmtTime(p.position)),
                            progress = if (app.tvo.tv.data.Started.isNext(p)) null else p.fraction,
                            onClick = { resumeFast(ctx, scope, nav, p.type, p.metaId, p.videoId) },
                            onLongClick = { menu = true },
                            width = 216.dp,
                            showPlay = true,
                            onFocus = { select(MetaPreview(p.metaId, p.type, p.name, p.poster, p.background)) },
                        )
                    } }
                }
            }
        }
        if (lib.isNotEmpty() && "library" !in hidden) item(key = "library") { LandscapePanel("Ma liste", lib.map { it.toPreview() }, nav) }
        if (kidsPage) item(key = "kidstiles") { KidsTiles(kidsFilter) { kidsFilter = it } }
        // Profil enfant : pas de Top 10 ni de plateformes (titres pour adultes) ; sagas pour enfants seulement
        val kidsProf = prof?.kids == true
        val list = rows.distinctBy { it.key }
        fun catalogs(part: List<RowSource>) = items(part, key = { it.key }) { row -> CatalogRow(row, nav, seen) }
        if (type == "movie" || type == "series") {
            // Films et Séries : le plus intéressant d'abord (Top 10, puis les meilleurs catalogues) ; les raccourcis en tuiles sont glissés entre les rangées
            if (!kidsProf && "top10" !in hidden) item(key = "top10") { Top10Row(type, nav) }
            catalogs(list.take(3))
            if (!kidsProf) item(key = "explore") { ExploreTiles(type, nav) }
            catalogs(list.drop(3).take(3))
            if (!kidsProf) item(key = "moods") { MoodTiles(type, nav) }
            item(key = "genres") { GenreTiles(nav, type, all = true) { } }
            catalogs(list.drop(6).take(3))
            if (!kidsProf) item(key = "platforms") { PlatformTiles(nav, type) }
            if (type == "movie") item(key = "sagas") { SagaTiles(nav, kids = kidsProf) }
            catalogs(list.drop(9).take(3))
            if (!kidsProf) item(key = "studios") { StudioTiles(nav, type) }
            catalogs(list.drop(12))
        } else if (kidsPage) {
            catalogs(list.take(4))
            if (kidsFilter == "all" || kidsFilter == "sagas") item(key = "sagas") { SagaTiles(nav, kids = true) }
            catalogs(list.drop(4))
        } else {
            if (!kidsProf && "top10" !in hidden) item(key = "top10") { Top10Row(type, nav) }
            if ("genres" !in hidden) item(key = "genres") { GenreTiles(nav, type ?: "movie") { } }
            if (!kidsProf && "platforms" !in hidden) item(key = "platforms") { PlatformTiles(nav, type) }
            if (!kidsProf && "platforms" !in hidden) item(key = "studios") { StudioTiles(nav, type ?: "movie") }
            if ("collections" !in hidden) item(key = "sagas") { SagaTiles(nav, kids = kidsProf) }
            catalogs(list)
        }
        if (rows.isEmpty() && kidsFilter != "sagas") item { CenterMessage("Aucun catalogue", "Ajoute un add-on de catalogue dans Réglages.") }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
/** Petite icône devant chaque titre de rangée, cohérente avec le contenu. */
internal fun titleIcon(t: String): ImageVector? = when {
    t.startsWith("Continuer", ignoreCase = true) || t.endsWith("à terminer") -> Icons.Default.Refresh
    Regex("top 10|succès|cultes|pépites|mieux not|humeur", RegexOption.IGNORE_CASE).containsMatchIn(t) -> Icons.Default.Star
    Regex("halloween|no[eë]l|nouvel an|p[aâ]ques|valentin|vacances|ma liste", RegexOption.IGNORE_CASE).containsMatchIn(t) -> Icons.Default.Favorite
    Regex("saga|collection", RegexOption.IGNORE_CASE).containsMatchIn(t) -> Icons.Default.Menu
    Regex("cat[eé]gor|explorer", RegexOption.IGNORE_CASE).containsMatchIn(t) -> Icons.AutoMirrored.Filled.List
    Regex("mini", RegexOption.IGNORE_CASE).containsMatchIn(t) -> Icons.Default.DateRange
    Regex("^(Nouv|Dernier|Continuer|Actuellement|Bient)", RegexOption.IGNORE_CASE).containsMatchIn(t) -> Icons.Default.Notifications
    else -> Icons.Default.PlayArrow
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun PanelSection(title: String, action: (@Composable () -> Unit)? = null, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().height(36.dp).padding(start = 48.dp, end = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            titleIcon(title)?.let { Icon(it, null, Modifier.size(20.dp), tint = TvoColors.Cyan); Spacer(Modifier.width(10.dp)) }
            Text(title, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text, letterSpacing = (-0.2).sp)
            Spacer(Modifier.weight(1f))
            action?.invoke()
        }
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.gestures.LocalBringIntoViewSpec provides RowSideSpec) { content() }
    }
}

/** Rangée de grandes cartes paysage qui s'agrandissent au focus. */
@Composable
fun PortraitPanel(title: String, items: List<MetaPreview>, nav: Nav, onMore: (() -> Unit)? = null) {
    val select = LocalSelect.current
    PanelSection(title) {
        val rf = rememberRowFocus()
        LazyRow(Modifier.rowEnter(rf), contentPadding = PaddingValues(horizontal = 48.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            itemsIndexed(items, key = { ki, it -> "${it.id}#$ki" }) { i, m -> RowItem(rf, i) { PortraitCard(m, { nav.openMeta(m) }, onFocus = { select(m) }, width = 128.dp) } }
            if (onMore != null) item(key = "more") { RowItem(rf, items.size) { GlassMoreTile(128.dp, 192.dp, onMore) {
                Text("Voir tout  ›", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White) } } }
        }
    }
}

/** Même rangée en cartes paysage, à la taille de « Continuer à regarder ». */
@Composable
fun LandscapePanel(title: String, items: List<MetaPreview>, nav: Nav) {
    val select = LocalSelect.current
    PanelSection(title) {
        val rf = rememberRowFocus()
        LazyRow(Modifier.rowEnter(rf), contentPadding = PaddingValues(horizontal = 48.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            itemsIndexed(items, key = { ki, it -> "${it.id}#$ki" }) { i, m -> RowItem(rf, i) { LandscapeCard(m, { nav.openMeta(m) }, onFocus = { select(m) }, width = 216.dp) } }
        }
    }
}

/** Même place et même titre que la rangée remplie : rien ne bouge quand les affiches arrivent. */
@Composable
private fun LoadingPanel(title: String) = PanelSection(title) {
    Row(Modifier.padding(horizontal = 48.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        // La 1re affiche est sélectionnable : la flèche s'arrête sur la rangée au lieu de la sauter pendant le chargement
        repeat(6) { i ->
            var f by remember { mutableStateOf(false) }
            Box(Modifier.width(128.dp).height(192.dp).clip(SquircleShape(16.dp)).background(if (f) TvoColors.Surface2 else TvoColors.Surface)
                .then(if (i == 0) Modifier.onFocusChanged { f = it.isFocused }.focusable() else Modifier))
        }
    }
}

/**
 * Contenu des rangées d'une page. Règles communes avec le mobile (lazyRows dans app.js), à garder identiques :
 * un titre n'apparaît qu'une seule fois par page (la rangée la plus haute le garde), une saga au plus deux fois, les titres sans affiche sont écartés,
 * une rangée est complétée avec les pages suivantes, et une rangée trop courte n'est pas montrée.
 */
class SeenRows(private val order: List<String> = emptyList(), private val min: Int = MIN, private val top: (suspend () -> List<MetaPreview>)? = null) {
    companion object { const val MIN = 6; const val FULL = 20; const val PAGES = 4 }
    val byRow = HashMap<String, List<MetaPreview>>()
    private val seen = app.tvo.tv.data.Featured.Titles()
    private val sagas = HashMap<String, Int>()
    private fun took(m: MetaPreview) { seen.add(m); app.tvo.tv.data.Featured.sagaKey(m)?.let { sagas[it] = (sagas[it] ?: 0) + 1 } }
    private var topDone = top == null
    private val busy = HashMap<String, kotlinx.coroutines.CompletableDeferred<Unit>>()

    /** Titres de la rangée (vide : à cacher). Lève une erreur si la connexion a échoué : ce n'est pas une rangée vide. */
    suspend fun load(row: RowSource): List<MetaPreview> {
        byRow[row.key]?.let { return it }
        val turn = kotlinx.coroutines.CompletableDeferred<Unit>()
        busy[row.key] = turn
        try {
            val tmdb = row.addon.manifest.id == "tmdb"
            var all = Tvo.client.catalog(row.addon, row.cat, row.extra)
            // Les rangées du dessus choisissent d'abord ; au plus 4 s, pour qu'un catalogue lent ne bloque pas la page
            val me = order.indexOf(row.key)
            kotlinx.coroutines.withTimeoutOrNull(4_000) {
                if (!topDone) { top!!().forEach(::took); topDone = true }
                order.take(me.coerceAtLeast(0)).mapNotNull { busy[it] }.forEach { it.await() }
            }
            val raw = all.size
            val kids = app.tvo.tv.data.Tmdb.kidsNow || row.cat.id.startsWith("kids")
            // Une saga : un film par rangée et deux par page (Kids : deux par rangée)
            fun one(): List<MetaPreview> {
                val here = app.tvo.tv.data.Featured.Titles(); val inRow = HashMap<String, Int>()
                return all.filter { m ->
                    val k = app.tvo.tv.data.Featured.sagaKey(m); val n = inRow[k] ?: 0
                    if (m in seen || m in here || (k != null && (if (kids) n >= 2 else n >= 1 || (sagas[k] ?: 0) >= 2))) false
                    else { if (k != null) inRow[k] = n + 1; here.add(m); true }
                }
            }
            fun fresh() = one().let { l -> val p = l.filter { it.poster != null }; if (tmdb || p.size >= MIN) p else l }
            if (tmdb) {
                val step = if (row.cat.id.startsWith("ev_")) 60 else FULL
                var page = 1
                while (page < PAGES && raw > 0 && fresh().size < FULL) {
                    val more = runCatching { Tvo.client.catalog(row.addon, row.cat, row.extra + ("skip" to "${page * step}")) }
                        .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }.getOrDefault(emptyList())
                    if (more.isEmpty()) break
                    all = (all + more).distinctBy { it.id }; page++
                }
            }
            val f = fresh()
            val kept = if (if (tmdb) f.size >= min else f.size >= 4 || (raw < 4 && f.size == raw)) (if (tmdb) f.take(40) else f) else emptyList()
            kept.forEach(::took); byRow[row.key] = kept
            return kept
        } finally { busy.remove(row.key); turn.complete(Unit) }
    }
}

@Composable
private fun CatalogRow(row: RowSource, nav: Nav, seen: SeenRows = remember { SeenRows() }) {
    // Valeur de départ = rangée déjà chargée (sinon, en revenant dessus, elle redevenait « en chargement » un instant et la flèche la sautait)
    val state by produceState<List<MetaPreview>?>(seen.byRow[row.key], row.key, seen, Tvo.refreshEpoch.intValue) {
        // Panne de connexion : deux essais rapprochés, puis la rangée se cache et revient toute seule quand le catalogue répond
        for (pause in listOf(1_500L, 4_000L, 15_000L, 30_000L, 60_000L, 0L)) {
            try { value = seen.load(row); return@produceState }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { if (pause !in 1L..1_500L) value = emptyList() }
            delay(pause)
        }
    }
    // Si on était sur la rangée pendant son chargement, la sélection passe sur sa 1re affiche dès qu'elle arrive
    val fr = remember { androidx.compose.ui.focus.FocusRequester() }
    var hadFocus by remember { mutableStateOf(false) }
    // Rangée qui se révèle vide pendant qu'on est dessus : sa carte « en chargement » disparaît et la sélection se perdait
    // (plus aucune touche ne répondait). On garde un point d'appui d'un instant, puis on passe à la rangée voisine.
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val park = remember { androidx.compose.ui.focus.FocusRequester() }
    val emptyNow = state?.isEmpty() == true
    val parkWanted = remember(emptyNow) { emptyNow && hadFocus }
    var parkDone by remember(emptyNow) { mutableStateOf(false) }
    Box(Modifier.focusRequester(fr).onFocusChanged { hadFocus = it.hasFocus }.focusGroup()) {
        when {
            state == null -> LoadingPanel(row.title)
            state!!.isEmpty() -> if (parkWanted && !parkDone) Spacer(Modifier.height(1.dp).focusRequester(park).focusable()) else Spacer(Modifier.height(0.dp))
            else -> PortraitPanel(row.title, state!!, nav, if (row.addon.manifest.id != "tmdb" || row.extra.isNotEmpty()) null else {
            { ROW_TITLES[row.cat.id] = row.title; nav.openGenre(row.cat.type, "cat:${row.cat.id}") }
        })
        }
    }
    LaunchedEffect(parkWanted) {
        if (parkWanted) {
            androidx.compose.runtime.withFrameNanos { }
            runCatching { park.requestFocus() }
            androidx.compose.runtime.withFrameNanos { }
            if (!focusManager.moveFocus(androidx.compose.ui.focus.FocusDirection.Down)) focusManager.moveFocus(androidx.compose.ui.focus.FocusDirection.Up)
            parkDone = true
        }
    }
    LaunchedEffect(state != null && state!!.isNotEmpty()) { if (hadFocus && state?.isNotEmpty() == true) { androidx.compose.runtime.withFrameNanos { }; runCatching { fr.requestFocus() } } }
    // Réservoir des bandes-annonces automatiques : les titres chargés peuvent passer après 3 minutes calmes
}

/** Images des catégories (photos TMDB, visibles même sans clé). */
internal val GENRE_IMG = mapOf(
    "Action" to "/cKvDv2LpwVEqbdXWoQl4XgGN6le.jpg",
    "Adventure" to "/c7btGYblBnfAaw713WvFM0Kimc7.jpg",
    "Comedy" to "/sMmG82PtjK8A9rVc34gwKQtCm3A.jpg",
    "Drama" to "/bybAHw5fenKXRFI4phanPhpljlT.jpg",
    "Thriller" to "/yE766yhgg98tKwTKd8CyNvAtmn6.jpg",
    "Crime" to "/axRYPjeLD4zjJNaIw4TPopbKVfs.jpg",
    "Sci-Fi" to "/subj7knTn4DeS6KS7qI66EQKe9i.jpg",
    "Fantasy" to "/hofnlIyF6bePkgQOpcuRWLvzf15.jpg",
    "Horror" to "/3icyRAqgakNcQn6aDVz9libFmBA.jpg",
    "Romance" to "/sCzcYW9h55WcesOqA12cgEr9Exw.jpg",
    "Animation" to "/qjTqY5coNiz6sVtPng40IzltsoN.jpg",
    "Family" to "/rueyXwlewVPAP5NkqCUJx4RjhqB.jpg",
    "Mystery" to "/qqHFLg90IUSoTmSMpKOOW5RyqN3.jpg",
    "History" to "/neeNHeXjMF5fXoCJRsOmkNGC7q.jpg",
    "War" to "/zb6fM1CX41D9rF9hdgclu0peUmy.jpg",
    "Western" to "/2oZklIzUbvZXXzIFzv7Hi68d6xf.jpg",
    "Documentary" to "/dUbP1HNdI0aCq1zgRJw28PWSqmk.jpg",
)
/** Couleur de chaque catégorie (teinte du voile et du liseré). */
internal val GENRE_COLOR = mapOf(
    "Action" to 0xFFE5484D, "Adventure" to 0xFFF59E0B, "Comedy" to 0xFFFACC15, "Drama" to 0xFF8B5CF6, "Thriller" to 0xFF64748B,
    "Crime" to 0xFFB91C1C, "Sci-Fi" to 0xFF06B6D4, "Fantasy" to 0xFFA855F7, "Horror" to 0xFF7F1D1D, "Romance" to 0xFFEC4899,
    "Animation" to 0xFF22C55E, "Family" to 0xFF38BDF8, "Mystery" to 0xFF6366F1, "History" to 0xFFB45309, "War" to 0xFF65A30D,
    "Western" to 0xFFD97706, "Documentary" to 0xFF14B8A6,
)
internal const val TMDB_IMG = "https://image.tmdb.org/t/p/"
/** Image de fond de chaque plateforme (série populaire chez elle). */
internal val PROV_BG = mapOf(
    "8" to "/9P4IIMYY3HifqeruZq0ZZ9g7YUi.jpg",
    "337" to "/9zcbqSxdsRMZWHYtyCd1nXPr2xq.jpg",
    "119" to "/bq28ajZaoMyzEIm6REelqyqtEDZ.jpg",
    "381" to "/3ZIWMs9vRjuss8RJWn2ijGRuwtE.jpg",
    "350" to "/ixgFmf1X59PUZam2qbAfskx2gQr.jpg",
    "531" to "/zW0v2YT74C6tRafzqqBkfSqLAN0.jpg",
    "1899" to "/577eXC8wFQT0eUrJcgznSiFPRmk.jpg",
)

private val GENRE_TXT = mapOf(
    "Action" to "Poursuites, combats et héros : les films qui ne laissent pas souffler.",
    "Comedy" to "De quoi rire seul ou en famille : comédies françaises et internationales.",
    "Animation" to "Pixar, Disney, Ghibli et toutes les pépites animées, pour petits et grands.",
    "Sci-Fi" to "Voyages dans l'espace, futurs possibles et mondes imaginaires.",
    "Horror" to "Frissons garantis : épouvante, suspense et nuits blanches.",
    "Thriller" to "Tension, enquêtes et retournements jusqu'à la dernière minute.",
    "Drama" to "Des histoires fortes et émouvantes, portées par de grands acteurs.",
    "Documentary" to "Le monde réel raconté : nature, histoire, société, sport.",
)

private fun GenreTilesSelect(g: String, img: String?) = MetaPreview("genre:$g", "genre", genreLabel(g), null,
    img?.let { TMDB_IMG + "w1280" + it }, null, GENRE_TXT[g] ?: "Les meilleurs titres de la catégorie ${genreLabel(g)}.")

@Composable
private fun GenreTiles(nav: Nav, type: String = "movie", all: Boolean = false, onFocus: () -> Unit) {
    val select = LocalSelect.current
    val fresh by produceState<Map<String, String>>(emptyMap()) { value = if (app.tvo.tv.data.Tmdb.enabled) app.tvo.tv.data.Tmdb.genreBackdrops((homeGenres + kidsGenres + movieGenres + seriesGenres).distinct()) else emptyMap() }
    PanelSection("Catégories") {
        val rf = rememberRowFocus()
        val kidsProfile = Tvo.store.currentProfile.collectAsState().value?.kids == true
        // Profil enfant : catégories pour enfants seulement ; séries : pas d'« Aventure » ni « Fantastique » (n'existent pas en séries)
        val genres = if (kidsProfile) kidsGenres.filter { type != "series" || it in app.tvo.tv.data.Tmdb.TV_GENRES } else if (all) (if (type == "series") seriesGenres else movieGenres) else homeGenres
        LazyRow(Modifier.rowEnter(rf), contentPadding = PaddingValues(horizontal = 48.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            itemsIndexed(genres) { gi, g -> RowItem(rf, gi) {
                val shape = SquircleShape(12.dp)
                Surface(
                    onClick = { nav.openGenre(type, g) },
                    modifier = Modifier.width(240.dp).height(135.dp).onFocused { onFocus(); select(GenreTilesSelect(g, fresh[g] ?: GENRE_IMG[g])) },
                    shape = ClickableSurfaceDefaults.shape(shape),
                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
                    border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(3.dp, Color.White), shape = shape)),
                    colors = ClickableSurfaceDefaults.colors(containerColor = TvoColors.Surface, focusedContainerColor = TvoColors.Surface),
                ) {
                    val gc = Color(GENRE_COLOR[g] ?: 0xFF3D7CFF)
                    Box(Modifier.fillMaxSize().background(gc.copy(alpha = 0.35f))) {
                        (fresh[g] ?: GENRE_IMG[g])?.let { AsyncImage(TMDB_IMG + "w500" + it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = 0.85f) }
                        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.25f to Color.Transparent, 1f to Color(0xF2000000))))
                        Box(Modifier.fillMaxSize().background(Brush.linearGradient(0f to gc.copy(alpha = 0.55f), 0.6f to Color.Transparent)))
                        Column(Modifier.align(Alignment.BottomStart).padding(start = 14.dp, bottom = 12.dp, end = 10.dp)) {
                            Box(Modifier.width(28.dp).height(4.dp).clip(SquircleShape(2.dp)).background(gc))
                            Spacer(Modifier.height(6.dp))
                            Text(genreLabel(g), fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            } }
        }
    }
}

private class KidsTile(val key: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val color: Long, val ids: List<String>, val hint: String = "")
private val KIDS_TILES = listOf(
    KidsTile("all", "Tout", KidsIcons.Apps, 0L, emptyList(), "Tous les univers"),
    KidsTile("new", "Nouveautés", KidsIcons.Movie, 0xFFEF4444, listOf("kids_new"), "Fraîchement arrivés"),
    KidsTile("tiny", "Tout-petits", KidsIcons.Baby, 0xFFF59E0B, listOf("kids_tiny"), "Dès 2 ans"),
    KidsTile("anim", "Animation", KidsIcons.Palette, 0xFFA855F7, listOf("kids_anim", "kids_tv"), "Films et dessins animés"),
    KidsTile("fam", "En famille", KidsIcons.Home, 0xFF22C55E, listOf("kids", "kids_fun", "kids_adv"), "À regarder ensemble"),
    KidsTile("plat", "Disney · Netflix · Prime", KidsIcons.Castle, 0xFF0EA5E9, listOf("kids_disney", "kids_netflix", "kids_prime"), "Par plateforme"),
    KidsTile("sagas", "Sagas", KidsIcons.Star, 0xFFEC4899, listOf("none"), "Tous les épisodes"),
)

/** Tuiles thématiques de la page Kids : grosses bulles colorées, un appui filtre les rangées par thème. */
@Composable
private fun KidsTiles(selected: String, onPick: (String) -> Unit) {
    PanelSection("Que veux-tu regarder ?") {
        val rf = rememberRowFocus()
        LazyRow(Modifier.rowEnter(rf), contentPadding = PaddingValues(horizontal = 48.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            itemsIndexed(KIDS_TILES) { i, t -> RowItem(rf, i) {
                val shape = SquircleShape(26.dp)
                val c = if (t.color == 0L) TvoColors.Blue else Color(t.color)
                val on = t.key == selected
                Surface(
                    onClick = { onPick(t.key) },
                    modifier = Modifier.width(216.dp).height(152.dp),
                    shape = ClickableSurfaceDefaults.shape(shape),
                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
                    border = ClickableSurfaceDefaults.border(
                        border = if (on) Border(BorderStroke(3.dp, Color.White), shape = shape) else Border.None,
                        focusedBorder = Border(BorderStroke(3.dp, Color.White), shape = shape)),
                    colors = ClickableSurfaceDefaults.colors(containerColor = TvoColors.Surface, focusedContainerColor = TvoColors.Surface),
                ) {
                    Box(Modifier.fillMaxSize().background(Brush.linearGradient(
                        0f to c.copy(alpha = if (on) 1f else 0.78f), 1f to c.copy(alpha = if (on) 0.55f else 0.30f)))) {
                        // Grosse bulle claire en décor, en haut à droite
                        Box(Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 10.dp).size(64.dp).clip(RoundedCornerShape(50)).background(Color.White),
                            contentAlignment = Alignment.Center) { androidx.tv.material3.Icon(t.icon, null, Modifier.size(38.dp), tint = c) }
                        Column(Modifier.align(Alignment.BottomStart).padding(start = 16.dp, bottom = 14.dp, end = 12.dp)) {
                            Text(t.label, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 25.sp)
                            if (t.hint.isNotEmpty()) Text(t.hint, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (on) Text("✓", Modifier.align(Alignment.TopStart).padding(start = 14.dp, top = 10.dp).clip(RoundedCornerShape(50)).background(Color.White)
                            .padding(horizontal = 9.dp, vertical = 2.dp), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = c)
                    }
                }
            } }
        }
    }
}

@Composable
private fun SagaTiles(nav: Nav, kids: Boolean = false) {
    val select = LocalSelect.current
    val sagas by produceState<List<app.tvo.tv.data.Tmdb.Saga>>(emptyList()) { value = if (app.tvo.tv.data.Tmdb.enabled) (if (kids) app.tvo.tv.data.Tmdb.kidsSagas() else app.tvo.tv.data.Tmdb.sagas()) else emptyList() }
    if (sagas.isEmpty()) return
    PanelSection(if (kids) "Sagas pour enfants" else "Sagas et collections") {
        val rf = rememberRowFocus()
        LazyRow(Modifier.rowEnter(rf), contentPadding = PaddingValues(horizontal = 48.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            itemsIndexed(sagas, key = { ki, sg -> "${sg.id}#$ki" }) { i, sg -> RowItem(rf, i) {
                SagaTile(sg, onFocus = { select(MetaPreview("col:${sg.id}", "collection", sagaName(sg.name), null, sg.backdrop, null, "Tous les films de la saga, dans l'ordre de sortie.")) }) { nav.openGenre("movie", "col:${sg.id}") }
            } }
            item(key = "all-sagas") { RowItem(rf, sagas.size) { SagaMoreTile { nav.openGenre("movie", "sagas") } } }
        }
    }
}

@Composable
private fun PlatformTiles(nav: Nav, type: String? = null) {
    val select = LocalSelect.current
    val platforms = rememberAllPlatforms(true)
    val fresh by produceState<Map<String, String>>(emptyMap(), platforms) { value = if (app.tvo.tv.data.Tmdb.enabled) app.tvo.tv.data.Tmdb.providerBackdrops(platforms.map { it.first.first }) else emptyMap() }
    PanelSection("Plateformes") {
        val rf = rememberRowFocus()
        LazyRow(Modifier.rowEnter(rf), contentPadding = PaddingValues(horizontal = 48.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            itemsIndexed(platforms) { pi, (pl, logo) -> RowItem(rf, pi) {
                val (id, name, color) = pl
                val shape = SquircleShape(12.dp)
                Surface(
                    onClick = { nav.openGenre(type ?: "movie", "prov:$id") },
                    modifier = Modifier.width(250.dp).height(124.dp).onFocused {
                        select(MetaPreview("platform:$id", "platform", name, null, (fresh[id] ?: PROV_BG[id])?.let { TMDB_IMG + "w1280" + it }, TMDB_IMG + "w300" + logo,
                            "Les nouveautés films et séries disponibles sur $name, en France."))
                    },
                    shape = ClickableSurfaceDefaults.shape(shape),
                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
                    border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(3.dp, Color.White), shape = shape)),
                    colors = ClickableSurfaceDefaults.colors(containerColor = Color(color), focusedContainerColor = Color(color)),
                ) {
                    // Carte de marque : dégradé de la couleur de la plateforme, grand logo officiel, nom
                    val bc = Color(color)
                    Box(Modifier.fillMaxSize().background(Brush.linearGradient(0f to bc, 1f to bc.copy(alpha = 0.55f).compositeOver(Color(0xFF141414))))) {
                        (fresh[id] ?: PROV_BG[id])?.let { AsyncImage(TMDB_IMG + "w1280" + it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = 0.78f) }
                        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.4f to Color.Transparent, 1f to Color(0x99000000))))
                        Row(Modifier.align(Alignment.CenterStart).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            AsyncImage(TMDB_IMG + "w300" + logo, name, Modifier.size(76.dp).clip(SquircleShape(18.dp)).background(Color(0x33000000)).border(2.dp, Color(0x55FFFFFF), SquircleShape(18.dp)).padding(8.dp), contentScale = ContentScale.Fit)
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text(name, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(2.dp))
                                Text("Films et séries", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xCCFFFFFF))
                            }
                        }
                    }
                }
            } }
            item(key = "platforms-all") {
                GlassMoreTile(250.dp, 124.dp, { nav.openGenre(type ?: "movie", "platforms") }) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Toutes les plateformes", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Color.White, textAlign = TextAlign.Center)
                        Text("›", fontSize = 18.sp, color = Color.White.copy(alpha = 0.7f))
                    }
                }
            }
        }
    }
}

/** « Studios » : Disney, Pixar, Marvel, Warner… même place et même logique que les plateformes. */
@Composable
private fun StudioTiles(nav: Nav, type: String) {
    val select = LocalSelect.current
    val studios by produceState<List<app.tvo.tv.data.Tmdb.StudioRef>>(emptyList(), Tvo.refreshEpoch.intValue) { value = app.tvo.tv.data.Tmdb.studios() }
    if (studios.isEmpty()) return
    PanelSection("Studios") {
        val rf = rememberRowFocus()
        LazyRow(Modifier.rowEnter(rf), contentPadding = PaddingValues(horizontal = 48.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            itemsIndexed(studios.take(12), key = { _, s -> s.key }) { i, s -> RowItem(rf, i) {
                MakerTile(s.key, s.name, s.logo, type, onFocus = { img ->
                    select(MetaPreview("platform:${s.key}", "platform", s.name, null, img?.replace("/w780/", "/w1280/"), null, "Tous les films et séries du studio ${s.name}."))
                }) { nav.openGenre(type, "${s.key}:${s.name}") }
            } }
            item(key = "studios-all") {
                GlassMoreTile(250.dp, 120.dp, { nav.openGenre(type, "studios") }) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Tous les studios", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Color.White, textAlign = TextAlign.Center)
                        Text("›", fontSize = 18.sp, color = Color.White.copy(alpha = 0.7f))
                    }
                }
            }
        }
    }
}

@Composable
fun Backdrop(url: String?) {
    Box(Modifier.fillMaxSize()) {
        // Changement d'affiche : fondu enchaîné au lieu d'un remplacement sec
        androidx.compose.animation.Crossfade(url, Modifier.fillMaxWidth(0.78f).fillMaxHeight(0.72f).align(Alignment.TopEnd),
            animationSpec = androidx.compose.animation.core.tween(500), label = "backdrop") { u ->
            if (u != null) AsyncImage(u, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0.0f to TvoColors.Bg, 0.25f to TvoColors.Bg, 0.6f to Color(0x660B0B12), 1f to Color.Transparent)))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.0f to Color.Transparent, 0.45f to Color(0x990B0B12), 0.7f to TvoColors.Bg)))
    }
}

@Composable
fun HeroInfo(item: MetaPreview?, modifier: Modifier = Modifier) {
    Box(modifier.padding(start = 48.dp, top = 34.dp, end = 48.dp)) {
        AnimatedVisibility(item != null, enter = androidx.compose.animation.EnterTransition.None, exit = androidx.compose.animation.ExitTransition.None) {
            if (item != null) Column(Modifier.width(560.dp)) {
                if (item.logo != null) {
                    AsyncImage(item.logo, item.name, Modifier.height(80.dp).fillMaxWidth(0.8f), contentScale = ContentScale.Fit, alignment = Alignment.CenterStart)
                } else {
                    Text(item.name, fontSize = 36.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(10.dp))
                MetaLine(item.type, item.releaseInfo, item.imdbRating, item.genres, null)
                if (!item.description.isNullOrBlank()) {
                    Text(item.description, Modifier.padding(top = 10.dp), fontSize = 15.sp, color = TvoColors.Text.copy(alpha = 0.85f),
                        maxLines = 3, overflow = TextOverflow.Ellipsis, lineHeight = 21.sp)
                }
            }
        }
    }
}

@Composable
fun MetaLine(type: String, year: String?, rating: String?, genres: List<String>, runtime: String?) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(typeLabel(type, plural = false), Modifier.clip(SquircleShape(5.dp)).background(TvoColors.Accent)
            .padding(horizontal = 8.dp, vertical = 2.dp), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
        if (!year.isNullOrBlank()) Text(year, fontSize = 15.sp, color = TvoColors.Text)
        if (!rating.isNullOrBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Star, null, Modifier.size(16.dp), tint = TvoColors.Cyan)
            Text(" $rating", fontSize = 15.sp, color = TvoColors.Text)
        }
        if (!runtime.isNullOrBlank()) Text(runtime, fontSize = 15.sp, color = TvoColors.Text)
        if (genres.isNotEmpty()) Text(genres.take(3).joinToString(" · ") { genreLabel(it) }, fontSize = 15.sp, color = TvoColors.Muted, maxLines = 1)
    }
}


/** Live TV : rangées de chaînes (Freebox TV, listes M3U, add-ons de chaînes). */
@Composable
fun LiveSection(nav: Nav) {
    val raw0 by Tvo.store.addons.collectAsState()
    val raw = remember(raw0) { Tvo.store.allowed(raw0) }
    val rows = remember(raw) { buildRows(raw, "tv") + buildRows(raw, "channel") }
    val scope = rememberCoroutineScope()
    var msg by remember { mutableStateOf<String?>(null) }
    if (rows.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(top = NavBarHeight + 24.dp)) {
            Text("Live TV", Modifier.padding(start = 48.dp), fontSize = 30.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
            Text("Choisis des chaînes à ajouter : elles apparaîtront ici avec le programme en cours.", Modifier.padding(start = 48.dp, top = 6.dp, bottom = 8.dp), fontSize = 15.sp, color = TvoColors.Muted)
            LiveSuggestions()
        }
        return
    }
    val hero by produceState<List<MetaPreview>>(emptyList(), rows.firstOrNull()?.key, Tvo.refreshEpoch.intValue) {
        val r = rows.firstOrNull()
        value = r?.let { runCatching { Tvo.client.catalog(it.addon, it.cat, it.extra) }.getOrNull() }?.take(1) ?: emptyList()
    }
    Immersive(hero, nav, key = "live") {
        items(rows.distinctBy { it.key }, key = { it.key }) { row -> CatalogRow(row, nav) }
        item(key = "sugg") { PanelSection("Ajouter des chaînes") { LiveSuggestions() } }
    }
}


/** Listes de chaînes gratuites proposées (comme sur mobile), avec un visuel par liste. */
private val LIVE_SUGG = listOf(
    listOf("https://raw.githubusercontent.com/Free-TV/IPTV/master/playlists/playlist_france.m3u8", "TNT gratuite", "France TV, Arte, LCP, franceinfo…", "🇫🇷", "FF2F5BFF", "FFE11D48"),
    listOf("https://iptv-org.github.io/iptv/countries/fr.m3u", "France · chaînes libres", "Nationales, régionales et thématiques", "📺", "FF1D4ED8", "FF0EA5E9"),
    listOf("https://iptv-org.github.io/iptv/categories/news.m3u", "Info du monde", "Information en continu", "🌍", "FF0F766E", "FF22C55E"),
    listOf("https://iptv-org.github.io/iptv/categories/kids.m3u", "Enfants", "Dessins animés et jeunesse", "🧸", "FFF59E0B", "FFEC4899"),
    listOf("https://iptv-org.github.io/iptv/categories/music.m3u", "Musique", "Clips et concerts", "🎵", "FF7C3AED", "FFDB2777"),
    listOf("https://iptv-org.github.io/iptv/countries/be.m3u", "Belgique", "RTBF et chaînes belges", "🇧🇪", "FF111827", "FFEAB308"),
    listOf("https://iptv-org.github.io/iptv/countries/ch.m3u", "Suisse", "RTS et chaînes suisses", "🇨🇭", "FFDC2626", "FF7F1D1D"),
    listOf("http://mafreebox.freebox.fr/freeboxtv/playlist.m3u", "Freebox TV", "Abonnés Free, depuis le Wi-Fi de la Freebox", "📡", "FF991B1B", "FF111827"),
)

@Composable
private fun LiveSuggestions() {
    val addons by Tvo.store.addons.collectAsState()
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf<String?>(null) }
    var msg by remember { mutableStateOf<String?>(null) }
    Column {
        LazyRow(contentPadding = PaddingValues(horizontal = 48.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            items(LIVE_SUGG, key = { it[0] }) { sg ->
                val (url, name, desc, ic, c1) = sg; val c2 = sg[5]
                val added = addons.any { it.url.endsWith(url) }
                val shape = SquircleShape(16.dp)
                Surface(
                    onClick = {
                        if (added || busy != null) return@Surface
                        busy = url; msg = "Ajout de « $name »…"
                        scope.launch {
                            msg = runCatching { Tvo.client.install("m3u:$url") }.fold({ Tvo.store.addAddon(it); "« $name » ajoutée ✓" }, { "Impossible d'ajouter « $name » : ${it.message}" })
                            busy = null
                        }
                    },
                    modifier = Modifier.width(250.dp).height(140.dp),
                    shape = ClickableSurfaceDefaults.shape(shape),
                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
                    border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(3.dp, Color.White), shape = shape)),
                    colors = ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, focusedContainerColor = Color.Transparent),
                ) {
                    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(c1.toLong(16)), Color(c2.toLong(16))))).padding(14.dp)) {
                        Text(ic, fontSize = 28.sp)
                        Column(Modifier.align(Alignment.BottomStart)) {
                            Text(name, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(desc, fontSize = 12.sp, color = Color(0xDDFFFFFF), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(if (added) "✓ Ajoutée" else if (busy == url) "…" else "+ Ajouter", Modifier.align(Alignment.TopEnd).clip(SquircleShape(8.dp))
                            .background(if (added) Color(0x5522C55E) else Color(0x33FFFFFF)).padding(horizontal = 8.dp, vertical = 3.dp),
                            fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
        msg?.let { Text(it, Modifier.padding(start = 48.dp), fontSize = 14.sp, color = TvoColors.Cyan) }
    }
}


/** 4213000 ms → « 1:10:13 », 133000 → « 2:13 ». */
fun fmtTime(ms: Long): String { val t = ms / 1000; val h = t / 3600; val m = (t % 3600) / 60; val sec = t % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec) }


/** Top 10 de la semaine : affiches horizontales avec grands numéros (comme sur le téléphone). */
@Composable
private fun Top10Row(type: String?, nav: Nav) {
    val select = LocalSelect.current
    val items by produceState<List<MetaPreview>>(emptyList(), type, Tvo.refreshEpoch.intValue) { value = if (app.tvo.tv.data.Tmdb.enabled) app.tvo.tv.data.Tmdb.top10(type) else emptyList() }
    if (items.size < 3) return
    // Au démarrage, le Top 10 arrive après les autres rangées : le focus tombait donc sur les catégories.
    // Tant que la personne n'a touché aucune touche, on le ramène sur la 1re affiche du Top 10 dès qu'il est là.
    val topFr = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) {
        // Réessaie quelques secondes : tant que personne n'a touché la télécommande, le focus reste sur le Top 10 (jamais sur les catégories)
        repeat(12) {
            delay(250)
            if (app.tvo.tv.TvoKeys.topClaimed == app.tvo.tv.TvoKeys.pageStart) return@LaunchedEffect
            if (type == null && app.tvo.tv.TvoKeys.last < app.tvo.tv.TvoKeys.pageStart) {
                runCatching { topFr.requestFocus() }
                app.tvo.tv.TvoKeys.topClaimed = app.tvo.tv.TvoKeys.pageStart
            }
        }
    }
    PanelSection("Top 10 " + when (type) { "movie" -> "films de la semaine"; "series" -> "séries de la semaine"; else -> "de la semaine" }) {
        val rf = rememberRowFocus()
        LazyRow(Modifier.rowEnter(rf).focusRequester(topFr), contentPadding = PaddingValues(horizontal = 48.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            itemsIndexed(items, key = { ki, it -> "${it.id}#$ki" }) { i, m -> RowItem(rf, i) {
                Top10Card(m, i + 1, { nav.openMeta(m) }, onFocus = { select(m) })
            } }
        }
    }
}


/** Icône « Mise à jour » : flèche vers le bas dans un rond (comme un téléchargement). */
val UpdateIcon: ImageVector by lazy {
    ImageVector.Builder("update", 24.dp, 24.dp, 24f, 24f).addPath(
        androidx.compose.ui.graphics.vector.addPathNodes("M12,4c4.41,0 8,3.59 8,8s-3.59,8 -8,8s-8,-3.59 -8,-8S7.59,4 12,4M12,2C6.48,2 2,6.48 2,12c0,5.52 4.48,10 10,10c5.52,0 10,-4.48 10,-10C22,6.48 17.52,2 12,2L12,2zM13,12l0,-4h-2l0,4H8l4,4l4,-4H13z"),
        fill = androidx.compose.ui.graphics.SolidColor(Color.Black),
    ).build()
}
