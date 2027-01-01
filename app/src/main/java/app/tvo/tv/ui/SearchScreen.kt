package app.tvo.tv.ui

import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import app.tvo.tv.Tvo
import app.tvo.tv.data.CatalogDef
import app.tvo.tv.data.MetaPreview
import app.tvo.tv.data.Person
import app.tvo.tv.data.Tmdb
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Pertinence d'un titre : exact, début du titre, début d'un mot, contenu, puis le reste (0 = meilleur). */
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

/** Résultats sans doublon, du plus proche au moins proche ; les titres sans affiche passent à la fin.
 *  Un même titre donné par TMDB et par un catalogue IMDb ne sort qu'une fois, avec la fiche française de TMDB. */
private fun ranked(list: List<MetaPreview>, q: String): List<MetaPreview> {
    val all = list.distinctBy { it.type + it.id }
    fun name(m: MetaPreview) = m.type + "|" + norm(m.name) + "|" + m.releaseInfo?.take(4)
    val fromTmdb = all.filter { it.id.startsWith("tmdb:") }.mapTo(HashSet()) { name(it) }
    return all.filter { !(it.id.startsWith("tt") && name(it) in fromTmdb) }.withIndex()
        .sortedWith(compareBy({ it.value.poster == null }, { relevance(it.value.name, q) }, { it.index })).map { it.value }
}

/** Derniers résultats affichés : au retour d'une fiche, la page réapparaît telle quelle, sans nouvelle recherche. */
private object LastSearch {
    var key = ""
    var titles = emptyList<MetaPreview>()
    var people = emptyList<Person>()
    var sagas = emptyList<Tmdb.Saga>()
}

/** Nombre de recherches récentes gardées : ce qui tient à l'écran sans défiler. */
private const val RECENT_MAX = 6
/** Résultats montrés avant les acteurs et les sagas (deux lignes d'affiches). */
private const val TOP_RESULTS = 8
private const val POSTER_COLS = 4

/**
 * Recherche : le champ en haut sur toute la largeur ; OK dessus ouvre le clavier intégré de la télé,
 * et les résultats occupent tout le reste de la page, en affiches plus grandes.
 * Retour = d'abord le champ, puis quitter la page. Un vrai clavier branché à la télé écrit aussi dans le champ.
 */
@OptIn(ExperimentalComposeUiApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun SearchSection(nav: Nav) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("all") }
    val profile = Tvo.store.currentProfile.value
    val kids = profile?.kids == true
    val rawAddons by Tvo.store.addons.collectAsState()
    val tmdbKey by Tvo.store.tmdbKey.collectAsState()
    val addons = remember(rawAddons, tmdbKey) { Tmdb.withTmdb(Tvo.store.allowed(rawAddons), tmdbKey, kids) }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    // Recherches récentes, gardées sur la télé et propres à chaque profil (un enfant ne voit pas celles des adultes)
    val prefs = remember { ctx.getSharedPreferences("tvo_ui", android.content.Context.MODE_PRIVATE) }
    val recentKey = "recent_search_${profile?.id}"
    var recents by remember(recentKey) {
        val saved = prefs.getString(recentKey, null) ?: if (kids) "" else prefs.getString("recent_search", "")
        mutableStateOf(saved.orEmpty().split('\n').filter { it.isNotBlank() }.take(RECENT_MAX))
    }
    fun saveRecents(l: List<String>) { recents = l; prefs.edit().putString(recentKey, l.joinToString("\n")).apply() }
    fun keepSearch() { val x = query.trim(); if (x.length >= 2) saveRecents((listOf(x) + recents.filter { !it.equals(x, true) }).take(RECENT_MAX)) }

    val q = norm(query)
    val active = q.length >= 2
    // Les résultats précédents restent affichés jusqu'à l'arrivée des nouveaux : la page ne clignote pas à chaque lettre
    val searchKey = "${profile?.id}|$q"
    val back = remember { active && LastSearch.key == searchKey }
    var doneFor by remember { mutableStateOf(if (back) q else null) }
    val searching = active && doneFor != q
    // Le réseau n'a pas répondu, même après un nouvel essai : on le dit, au lieu d'annoncer « aucun résultat »
    var failed by remember { mutableStateOf(false) }
    val titles by produceState(if (back) LastSearch.titles else emptyList(), q, addons) {
        if (active && LastSearch.key == searchKey) { value = LastSearch.titles; doneFor = q; return@produceState }
        if (!active) { value = emptyList(); doneFor = null; return@produceState }
        if (value.isNotEmpty() || doneFor != null) delay(300)
        var tries = 0
        while (true) {
            var down = false
            if (kids) {
                try { value = ranked(Tmdb.searchKids(query.trim()), q) }
                catch (e: CancellationException) { throw e } catch (e: Exception) { down = true }
            } else {
                val found = mutableListOf<MetaPreview>()
                var answered = false
                coroutineScope {
                    addons.forEach { a ->
                        a.manifest.catalogs.filter { it.supports("search") && it.onlyRequires("search") }.forEach { c ->
                            launch {
                                try { found += Tvo.client.catalog(a, c, mapOf("search" to query.trim())); answered = true }
                                catch (e: CancellationException) { throw e } catch (e: Exception) { down = true }
                                if (found.isNotEmpty()) value = ranked(found, q)
                            }
                        }
                    }
                }
                if (answered || !down) { value = ranked(found, q); down = false }
            }
            if (down && ++tries < 3) { delay(700L * tries); continue }
            if (down) value = emptyList()
            failed = down
            break
        }
        doneFor = q
    }
    val people by produceState(if (back) LastSearch.people else emptyList(), q) {
        if (active && LastSearch.key == searchKey) { value = LastSearch.people; return@produceState }
        if (!active || kids || !Tmdb.enabled) value = emptyList()
        else { delay(300); value = Tmdb.searchPeople(query.trim()).sortedBy { relevance(it.name, q) }.distinctBy { it.id } }
    }
    val sagas by produceState(if (back) LastSearch.sagas else emptyList(), q) {
        if (active && LastSearch.key == searchKey) { value = LastSearch.sagas; return@produceState }
        if (!active || kids || !Tmdb.enabled) value = emptyList()
        else { delay(300); value = Tmdb.searchSagas(query.trim()).sortedBy { relevance(it.name, q) }.distinctBy { it.id } }
    }
    LaunchedEffect(titles, people, sagas, doneFor, q) {
        if (active && doneFor == q && !failed) { LastSearch.key = searchKey; LastSearch.titles = titles; LastSearch.people = people; LastSearch.sagas = sagas }
    }
    // Avant de taper : des idées (profil enfant : seulement des titres pour enfants)
    val ideaMovies by produceState<List<MetaPreview>>(emptyList()) { value = ideas("movie", kids) }
    val ideaSeries by produceState<List<MetaPreview>>(emptyList()) { value = ideas("series", kids) }
    val ideaPeople by produceState<List<Person>>(emptyList()) { value = if (Tmdb.enabled && !kids) Tmdb.popularPeople().distinctBy { it.id }.take(20) else emptyList() }

    val movies = titles.filter { it.type == "movie" }
    val series = titles.filter { it.type == "series" }
    val total = titles.size + people.size + sagas.size
    val tabs = listOf(Triple("all", "Tout", total), Triple("movie", "Films", movies.size), Triple("series", "Séries", series.size),
        Triple("people", "Acteurs", people.size), Triple("saga", "Sagas", sagas.size)).filter { it.third > 0 }
    val nothingRight = if (active) total == 0 else recents.isEmpty() && ideaMovies.isEmpty() && ideaSeries.isEmpty() && ideaPeople.isEmpty()
    val f = if (tabs.any { it.first == filter }) filter else "all"
    val shown = when (f) { "movie" -> movies; "series" -> series; "people", "saga" -> emptyList(); else -> titles }

    // Mémoire du focus : on revient sur la dernière affiche choisie ; le champ ouvre le clavier intégré de la télé
    val cardsFocus = remember(q, f) { RowFocus() }
    val recentsFocus = remember { RowFocus() }
    var pageFocus by remember { mutableStateOf(false) }
    var fieldHasFocus by remember { mutableStateOf(false) }
    val fieldFr = remember { FocusRequester() }
    val clavier = LocalSoftwareKeyboardController.current
    val imeInsets = WindowInsets.ime
    val density = androidx.compose.ui.platform.LocalDensity.current
    var imeWanted by remember { mutableStateOf(false) }
    var imeOpen by remember { mutableStateOf(false) }
    var tfv by remember { mutableStateOf(TextFieldValue("", TextRange(0))) }
    fun toField() { runCatching { fieldFr.requestFocus() } }

    // Recherche relancée ou dictée : le premier résultat prend la sélection quand il arrive
    var jump by remember { mutableStateOf(false) }
    fun type(t: String) { jump = false; query = (query + t).trimStart().take(60) }
    fun relaunch(t: String) { query = t; jump = true }
    fun openKeyboard() {
        imeWanted = true
        runCatching { clavier?.show() }
    }
    // Le texte tapé ailleurs (recherche récente, dictée, clavier branché) se recopie dans le champ
    LaunchedEffect(query) { if (tfv.text != query) tfv = TextFieldValue(query, TextRange(query.length)) }
    BackHandler(enabled = imeWanted) { clavier?.hide() }
    BackHandler(enabled = pageFocus && !fieldHasFocus && !imeWanted) { toField() }
    // Suit l'ouverture réelle du clavier de la télé (il peut aussi s'ouvrir tout seul quand le champ prend la sélection)
    LaunchedEffect(Unit) {
        snapshotFlow { imeInsets.getBottom(density) }.collect { bottom ->
            imeOpen = bottom > 0
            if (imeWanted && bottom == 0) imeWanted = false
        }
    }
    LaunchedEffect(jump, doneFor, q) {
        if (!jump || doneFor != q) return@LaunchedEffect
        delay(200)
        jump = false
        if (titles.isNotEmpty()) runCatching { cardsFocus.reqs[0]?.requestFocus() }
    }
    val listen = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.takeIf { it.isNotBlank() }?.let { relaunch(it); keepSearch() }
    }
    val voice = remember {
        android.content.Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR").putExtra(RecognizerIntent.EXTRA_PROMPT, "Dis un titre ou un nom")
    }
    var canListen by remember { mutableStateOf(voice.resolveActivity(ctx.packageManager) != null) }

    Column(
        Modifier.fillMaxSize().padding(start = if (UiStyle.grid) 48.dp else 24.dp, end = 40.dp, top = 14.dp)
            .onFocusChanged { pageFocus = it.hasFocus }
            // Un vrai clavier branché à la télé écrit aussi dans le champ
            .onPreviewKeyEvent { e ->
                if (imeWanted || imeOpen || fieldHasFocus) return@onPreviewKeyEvent false
                val ch = e.nativeKeyEvent.unicodeChar
                when {
                    e.type != KeyEventType.KeyDown -> false
                    e.key == Key.Backspace -> { jump = false; query = query.dropLast(1); true }
                    e.key == Key.Spacebar -> { type(" "); true }
                    ch > 32 && e.key != Key.Enter && e.key != Key.NumPadEnter -> { type(String(Character.toChars(ch))); true }
                    else -> false
                }
            },
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SearchField(query, if (kids) "Un dessin animé ou un film" else "Un titre, un acteur ou une saga", when {
                !active -> null
                searching && total == 0 -> "Recherche…"
                total == 0 -> if (failed) "Pas de réponse" else "Aucun résultat"
                else -> "$total résultat${if (total > 1) "s" else ""}"
            }, Modifier.weight(1f).focusRequester(fieldFr).onFocusChanged { fieldHasFocus = it.hasFocus },
                tfv = tfv, onTextChange = { tfv = it; val t = it.text.take(60); if (t != query) { jump = false; query = t } },
                imeOpen = imeOpen, onOpenKeyboard = { openKeyboard() }, onSearchAction = { clavier?.hide(); jump = true })
            if (canListen) VoiceButton { if (runCatching { listen.launch(voice) }.isFailure) { canListen = false; toField() } }
        }
        Spacer(Modifier.height(14.dp))
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().fillMaxHeight()) {
                val gap = 14.dp
                // 4 dp de chaque côté : l'affiche choisie grandit un peu, son bord ne doit pas être coupé
                val card = (maxWidth - 8.dp - gap * (POSTER_COLS - 1)) / POSTER_COLS
                if (!active) SearchIdeas(nav, kids, recents, recentsFocus, ideaMovies, ideaSeries, ideaPeople, card,
                    onRelaunch = { relaunch(it) },
                    onDelete = { r ->
                        val left = recents.filter { it != r }
                        saveRecents(left)
                        if (left.isEmpty()) toField()
                    },
                    onClearAll = { toField(); saveRecents(emptyList()) })
                else Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (tabs.size > 2) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 4.dp, vertical = 3.dp)) {
                        items(tabs, key = { it.first }) { (k, label, n) -> Chip(if (k == "all") label else "$label ($n)", f == k, { filter = k }, big = true) }
                    }
                    when {
                        total > 0 -> SearchResults(nav, f, shown, people, sagas, card, cardsFocus, key = "$q|$f") { keepSearch() }
                        searching -> SearchMessage("Recherche de « ${query.trim()} »…", null)
                        failed -> SearchMessage("La recherche n'a pas répondu", "Vérifie la connexion de la télé, puis rouvre le clavier de la télé pour réessayer.")
                        else -> SearchMessage("Aucun résultat pour « ${query.trim()} »", "Vérifie l'orthographe, ou essaie seulement le début du titre.")
                    }
                }
            }
    }
    // Arrivée sur la page : le champ de recherche. Retour d'une fiche : l'affiche quittée reprend d'abord la sélection.
    LaunchedEffect(Unit) {
        delay(160)
        if (pageFocus) return@LaunchedEffect
        repeat(12) { if (FocusMemory.pending) delay(150) }
        delay(60)
        if (!pageFocus) toField()
    }
}

private suspend fun ideas(type: String, kids: Boolean): List<MetaPreview> = when {
    !Tmdb.enabled -> emptyList()
    kids -> runCatching { Tmdb.catalog(CatalogDef(type, if (type == "movie") "kids_anim" else "kids_tv", ""), emptyMap()) }.getOrDefault(emptyList())
    else -> Tmdb.trending(type)
}

/** Le champ : un vrai champ de texte, habillé comme la barre. OK dessus ouvre le clavier intégré de la télé ;
 *  clavier fermé, les flèches ressortent du champ normalement. */
@Composable
private fun SearchField(query: String, hint: String, status: String?, modifier: Modifier,
                        tfv: TextFieldValue, onTextChange: (TextFieldValue) -> Unit,
                        imeOpen: Boolean, onOpenKeyboard: () -> Unit, onSearchAction: () -> Unit) {
    val shape = SquircleShape(16.dp)
    var focused by remember { mutableStateOf(false) }
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    BasicTextField(
        value = tfv,
        onValueChange = onTextChange,
        modifier = modifier.height(56.dp).clip(shape).background(TvoColors.Surface2)
            .border(if (focused) 3.dp else 2.dp, if (focused) Color.White else TvoColors.Blue, shape)
            .onFocusChanged { focused = it.hasFocus }
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown || imeOpen) return@onPreviewKeyEvent false
                when (e.key) {
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> { onOpenKeyboard(); true }
                    Key.DirectionLeft -> { focusManager.moveFocus(FocusDirection.Left); true }
                    Key.DirectionRight -> { focusManager.moveFocus(FocusDirection.Right); true }
                    Key.DirectionUp -> { focusManager.moveFocus(FocusDirection.Up); true }
                    Key.DirectionDown -> { focusManager.moveFocus(FocusDirection.Down); true }
                    else -> false
                }
            },
        textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(TvoColors.Blue),
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearchAction() }),
        decorationBox = { inner ->
            Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Search, null, Modifier.size(28.dp), tint = Color.White)
                Spacer(Modifier.width(14.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) Text(hint, fontSize = 22.sp, color = TvoColors.Muted, maxLines = 1)
                    inner()
                }
                if (status != null) {
                    Text(status, Modifier.padding(start = 16.dp), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TvoColors.Muted, maxLines = 1, softWrap = false)
                } else if (focused && !imeOpen) {
                    Text("OK : clavier de la télé", Modifier.padding(start = 16.dp), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TvoColors.Muted, maxLines = 1, softWrap = false)
                }
            }
        },
    )
}

/** Bouton « Dicter » : la recherche vocale de la télé, juste à côté du champ. */
@Composable
private fun VoiceButton(onClick: () -> Unit) {
    val shape = SquircleShape(16.dp)
    Surface(
        onClick = onClick, modifier = Modifier.height(56.dp),
        shape = ClickableSurfaceDefaults.shape(shape),
        colors = ClickableSurfaceDefaults.colors(containerColor = TvoColors.Surface2, contentColor = Color.White, focusedContainerColor = Color.White, focusedContentColor = Color.Black),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
    ) {
        Row(Modifier.fillMaxHeight().padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Dicter", fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun SearchMessage(title: String, body: String?) {
    Column(Modifier.padding(start = 4.dp, top = 8.dp)) {
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (body != null) Text(body, Modifier.padding(top = 6.dp), fontSize = 16.sp, color = TvoColors.Muted)
    }
}

private val fullLine: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }

/** Rien de tapé : les recherches récentes, puis des idées. */
@OptIn(ExperimentalComposeUiApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun SearchIdeas(nav: Nav, kids: Boolean, recents: List<String>, rf: RowFocus, movies: List<MetaPreview>, series: List<MetaPreview>, people: List<Person>, card: Dp,
                        onRelaunch: (String) -> Unit, onDelete: (String) -> Unit, onClearAll: () -> Unit) {
    // Depuis le clavier, Droite arrive sur la première recherche récente, jamais sur « Tout effacer »
    val first = remember { FocusRequester() }
    var firstShown by remember { mutableStateOf(false) }
    CompositionLocalProvider(androidx.compose.foundation.gestures.LocalBringIntoViewSpec provides GridCenterSpec) {
        LazyVerticalGrid(GridCells.Fixed(1), Modifier.fillMaxSize().focusProperties { enter = { if (firstShown) first else FocusRequester.Default } }, contentPadding = PaddingValues(start = 4.dp, end = 4.dp, top = 2.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (recents.isNotEmpty()) item(key = "recents") {
                DisposableEffect(Unit) { firstShown = true; onDispose { firstShown = false } }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        SectionTitle("Recherches récentes", Modifier.weight(1f))
                        SmallAction(Icons.Default.Delete, "Tout effacer", onClearAll)
                    }
                    recents.chunked(2).forEachIndexed { r, pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            pair.forEachIndexed { c, t -> Box(Modifier.weight(1f)) { RecentRow(t, rf, r * 2 + c, if (r + c == 0) Modifier.focusRequester(first) else Modifier, { onRelaunch(t) }, { onDelete(t) }) } }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            if (movies.isNotEmpty()) item(key = "movies") { IdeaRow(if (kids) "Films d'animation" else "Films tendance", movies, card, nav) }
            if (series.isNotEmpty()) item(key = "series") { IdeaRow(if (kids) "Dessins animés" else "Séries tendance", series, card, nav) }
            if (people.isNotEmpty()) item(key = "people") { PeopleRow("Acteurs et actrices du moment", people) { nav.openPerson(it.id) } }
        }
    }
}

/** Une recherche récente : OK la relance, la croix juste à droite l'efface. Après un effacement, la sélection passe à la croix voisine. */
@Composable
private fun RecentRow(text: String, rf: RowFocus, i: Int, modifier: Modifier, onRelaunch: () -> Unit, onDelete: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Surface(
            onClick = onRelaunch, modifier = modifier.weight(1f).height(44.dp),
            shape = ClickableSurfaceDefaults.shape(SquircleShape(12.dp)), scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
            colors = ClickableSurfaceDefaults.colors(containerColor = TvoColors.Surface2, contentColor = Color.White, focusedContainerColor = Color.White, focusedContentColor = Color.Black),
        ) {
            Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Refresh, null, Modifier.size(18.dp))
                Text(text, Modifier.padding(start = 10.dp), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        RowItem(rf, i) {
            Surface(
                onClick = onDelete, modifier = Modifier.size(44.dp),
                shape = ClickableSurfaceDefaults.shape(SquircleShape(12.dp)), scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
                colors = ClickableSurfaceDefaults.colors(containerColor = TvoColors.Surface2, contentColor = TvoColors.Muted, focusedContainerColor = Color.White, focusedContentColor = Color.Black),
            ) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(Icons.Default.Close, "Effacer « $text »", Modifier.size(20.dp)) } }
        }
    }
}

@Composable
private fun SmallAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick, modifier = Modifier.height(38.dp),
        shape = ClickableSurfaceDefaults.shape(SquircleShape(12.dp)), scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
        border = ClickableSurfaceDefaults.border(border = Border(BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)), shape = SquircleShape(12.dp))),
        colors = ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, contentColor = Color.White, focusedContainerColor = Color.White, focusedContentColor = Color.Black),
    ) {
        Row(Modifier.fillMaxHeight().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(18.dp))
            Text(label, Modifier.padding(start = 8.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun IdeaRow(title: String, list: List<MetaPreview>, card: Dp, nav: Nav) {
    val rf = rememberRowFocus()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionTitle(title)
        LazyRow(Modifier.rowEnter(rf), contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            items(list.size, key = { list[it].id + "#" + it }) { i -> RowItem(rf, i) { PortraitCard(list[i], { nav.openMeta(list[i]) }, width = card) } }
        }
    }
}

@Composable
private fun PeopleRow(title: String, list: List<Person>, onOpen: (Person) -> Unit) {
    val rf = rememberRowFocus()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionTitle(title)
        LazyRow(Modifier.rowEnter(rf), contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            items(list.size, key = { list[it].id }) { i -> RowItem(rf, i) { PersonBubble(list[i]) { onOpen(list[i]) } } }
        }
    }
}

/** Les résultats : d'abord les titres les plus proches, puis les acteurs et les sagas, puis les autres titres. */
@OptIn(ExperimentalComposeUiApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun SearchResults(nav: Nav, filter: String, titles: List<MetaPreview>, people: List<Person>, sagas: List<Tmdb.Saga>, card: Dp, rf: RowFocus, key: String, onOpened: () -> Unit) {
    val state = rememberLazyGridState()
    // Nouvelle recherche : on repart du haut. Retour d'une fiche : la page reste où elle était.
    var shownKey by rememberSaveable { mutableStateOf(key) }
    LaunchedEffect(key) { if (shownKey != key) { shownKey = key; runCatching { state.scrollToItem(0) } } }
    val showPeople = (filter == "all" || filter == "people") && people.isNotEmpty()
    val showSagas = (filter == "all" || filter == "saga") && sagas.isNotEmpty()
    val top = if (showPeople || showSagas) minOf(TOP_RESULTS, titles.size) else titles.size
    val title = when (filter) { "movie" -> "Films"; "series" -> "Séries"; else -> "Films et séries" }
    CompositionLocalProvider(androidx.compose.foundation.gestures.LocalBringIntoViewSpec provides GridCenterSpec) {
        LazyVerticalGrid(GridCells.Fixed(POSTER_COLS), Modifier.fillMaxSize().focusProperties {
            // En arrivant sur les résultats : la dernière affiche choisie, sinon la première
            enter = { rf.reqs[rf.last] ?: rf.reqs.entries.minByOrNull { it.key }?.value ?: FocusRequester.Default }
        }, state,
            contentPadding = PaddingValues(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            fun cards(from: Int, to: Int) = items(to - from, key = { titles[from + it].let { m -> m.type + m.id } }) { n ->
                val i = from + n
                RowItem(rf, i) { PortraitCard(titles[i], { onOpened(); nav.openMeta(titles[i]) }, width = card) }
            }
            if (titles.isNotEmpty()) {
                item(span = fullLine, key = "titres") { SectionTitle(title) }
                cards(0, top)
            }
            if (showPeople) item(span = fullLine, key = "people") { PeopleRow("Acteurs et actrices", people) { onOpened(); nav.openPerson(it.id) } }
            if (showSagas) item(span = fullLine, key = "sagas") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionTitle("Sagas et collections")
                    LazyRow(contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(sagas, key = { it.id }) { sg -> Box(Modifier.restoreFocus("saga", sg.id.toString())) { SagaTile(sg) { FocusMemory.remember("saga", sg.id.toString()); onOpened(); nav.openGenre("movie", "col:${sg.id}") } } }
                    }
                }
            }
            if (top < titles.size) {
                item(span = fullLine, key = "autres") { SectionTitle("Autres titres") }
                cards(top, titles.size)
            }
        }
    }
}
