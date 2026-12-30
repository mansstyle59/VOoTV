package app.tvo.tv.ui

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.foundation.focusable

import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.foundation.layout.aspectRatio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import app.tvo.tv.data.MetaPreview
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import app.tvo.tv.Tvo
import app.tvo.tv.data.LibraryItem
import app.tvo.tv.data.MetaDetail
import app.tvo.tv.data.Progress
import app.tvo.tv.data.Video
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type

private sealed interface Load<out T> { data object Loading : Load<Nothing>; data object Failed : Load<Nothing>; data class Ok<T>(val v: T) : Load<T> }

@Composable
fun DetailScreen(type: String, id: String, nav: Nav) {
    val rawA by Tvo.store.addons.collectAsState()
    val addons = remember(rawA) { Tvo.store.allowed(rawA) }
    var refused by remember(type, id) { mutableStateOf(false) }
    val state by produceState<Load<MetaDetail>>(Load.Loading, type, id) {
        value = runCatching { Tvo.client.meta(addons, type, id) }.getOrNull()?.let {
            // Profil Kids : dernière barrière, quel que soit le chemin qui mène à la fiche
            refused = app.tvo.tv.data.Tmdb.kidsNow && !app.tvo.tv.data.Tmdb.kidsOk(it.preview)
            Load.Ok(it)
        } ?: Load.Failed
    }
    if (refused) CenterMessage("Pas pour ce profil", "Ce titre n'est pas classé pour les enfants de 8 ans et moins.")
    else when (val s = state) {
        Load.Loading -> CenterMessage("Chargement…")
        Load.Failed -> CenterMessage("Fiche introuvable", "Aucun add-on n'a pu fournir les informations de ce titre.")
        is Load.Ok -> DetailContent(s.v, nav)
    }
}

/** What "Play" should start: the episode in progress, the next one, or the first one. */
fun resumeTarget(meta: MetaDetail, progress: List<Progress>): Pair<String, Progress?> {
    val p = meta.preview
    if (p.type != "series" || meta.episodes.isEmpty()) {
        val vid = meta.defaultVideoId ?: meta.videos.singleOrNull()?.id ?: p.id
        return vid to progress.firstOrNull { it.videoId == vid }
    }
    val last = progress.filter { it.metaId == p.id }.maxByOrNull { it.updatedAt }
    val eps = meta.episodes
    if (last == null) return (eps.firstOrNull { (it.season ?: 0) > 0 } ?: eps.first()).id to null
    if (!last.finished) return last.videoId to last
    val idx = eps.indexOfFirst { it.id == last.videoId }
    val next = eps.getOrNull(idx + 1) ?: eps[idx.coerceAtLeast(0)]
    return next.id to progress.firstOrNull { it.videoId == next.id }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun DetailContent(meta: MetaDetail, nav: Nav) {
    val store = Tvo.store
    val p = meta.preview
    val library by store.library.collectAsState()
    val progress by store.progress.collectAsState()
    val inList = library.any { it.id == p.id }
    val (target, targetProgress) = remember(meta, progress) { resumeTarget(meta, progress) }
    val targetVideo = meta.videos.firstOrNull { it.id == target }
    val playLabel = when {
        targetProgress != null && !targetProgress.finished && targetProgress.fraction > 0.02f ->
            if (targetVideo?.season != null) "Reprendre S${targetVideo.season} : É${targetVideo.episode}" else "Reprendre"
        targetVideo?.season != null -> "Lecture S${targetVideo.season} : É${targetVideo.episode}"
        else -> "Lecture"
    }
    val seasons = remember(meta) { meta.episodes.mapNotNull { it.season }.distinct() }
    var season by androidx.compose.runtime.saveable.rememberSaveable(p.id) { mutableStateOf(targetVideo?.season ?: seasons.firstOrNull()) }
    val playFr = remember { FocusRequester() }
    // « Prochainement » : sortie à venir, ou aucune source dans les add-ons (une source bloquée pour la langue compte comme présente)
    var soon by remember(p.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(p.id, target, meta.extra["released"], meta.extra["status"]) {
        // 1) Sortie à venir : date exacte (TMDB), sinon statut « annoncé / en production », sinon année future
        val rel = meta.extra["released"]?.let { runCatching { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).parse(it) }.getOrNull() }
        if (rel != null && rel.time > System.currentTimeMillis() + 86_400_000L) {
            val days = ((rel.time - System.currentTimeMillis() + 86_399_999L) / 86_400_000L).toInt()
            soon = "Sortie le " + java.text.SimpleDateFormat("d MMMM yyyy", java.util.Locale.FRENCH).format(rel) +
                (if (days <= 1) " · demain" else if (days <= 60) " · dans $days jours" else ""); return@LaunchedEffect
        }
        if (rel == null && p.type == "movie" && meta.extra["status"] == "À VENIR") { soon = "Sortie à venir"; return@LaunchedEffect }
        val y = p.releaseInfo?.take(4)?.toIntOrNull()
        if (rel == null && y != null && y > java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)) { soon = "Sortie prévue en $y"; return@LaunchedEffect }
        // 2) Film sans aucune source dans les add-ons (identifiant de la vidéo, comme la page Sources)
        // Série : on regarde l'épisode proposé (les autres épisodes se choisissent dans la liste)
        val addons = Tvo.store.allowed(Tvo.store.addons.value)
        if (Tvo.client.streamAddonCount(addons, p.type, target) == 0) return@LaunchedEffect
        // Anticipation : l'épisode suivant est cherché en tâche de fond pendant qu'on lit la fiche
        if (p.type == "series") meta.videos.indexOfFirst { it.id == target }.takeIf { it >= 0 }?.let { i ->
            meta.videos.getOrNull(i + 1)?.let { Tvo.client.prefetchStreams(addons, p.type, it.id) }
        }
        var any = false
        Tvo.client.streams(addons, p.type, target).collect { if (it.items.isNotEmpty()) any = true }
        soon = if (any) null else if (p.type == "movie") "Pas encore disponible dans tes sources" else "Cet épisode n'a pas encore de source"
    }
    // Bande-annonce VF : jamais en fond de l'affiche ; le bouton la lance en plein écran avec le son (Retour = fermer).
    val trailer by produceState<String?>(null, p.id) { value = if (app.tvo.tv.data.Tmdb.enabled) app.tvo.tv.data.Tmdb.trailerVF(p.type, p.id) else null }
    var trailerMode by remember(p.id) { mutableStateOf(0) }
    var videoKey by remember(p.id) { mutableStateOf<String?>(null) }
    var tab by androidx.compose.runtime.saveable.rememberSaveable(p.id) { mutableStateOf(0) }
    val videos by produceState(emptyList<app.tvo.tv.data.Tmdb.TVideo>(), p.id) { value = if (app.tvo.tv.data.Tmdb.enabled) app.tvo.tv.data.Tmdb.videosFr(p.type, p.id) else emptyList() }
    val trailerWin = trailerMode == 2
    // Bande-annonce lancée à la main : le mode automatique (IdleTrailerHost) ne doit pas démarrer par-dessus
    LaunchedEffect(trailerWin) { IdleTrailerState.manualVideo = trailerWin }
    DisposableEffect(Unit) { onDispose { IdleTrailerState.manualVideo = false } }
    // Fiche laissée tranquille 5 minutes : la bande-annonce démarre toute seule en plein écran (Retour = fermer)
    // Si les bandes-annonces automatiques globales sont activées (par défaut), c'est IdleTrailerHost qui s'en charge
    // dès 3 minutes, avec des titres au hasard : ce minuteur-ci ne sert que si le mode global est désactivé.
    LaunchedEffect(p.id, trailer) {
        if (store.idleTrailers.value) return@LaunchedEffect
        if (trailer == null) return@LaunchedEffect
        val from = android.os.SystemClock.uptimeMillis()
        while (true) {
            delay(10_000)
            val idle = android.os.SystemClock.uptimeMillis() - maxOf(app.tvo.tv.TvoKeys.last, from)
            if (trailerMode == 0 && idle >= 300_000) { videoKey = null; trailerMode = 2; break }
        }
    }
    androidx.activity.compose.BackHandler(enabled = trailerMode != 0) { trailerMode = 0; videoKey = null }
    val similar by produceState(emptyList<MetaPreview>(), p.id) { value = if (app.tvo.tv.data.Tmdb.enabled) app.tvo.tv.data.Tmdb.similar(p.type, p.id, Tvo.store.currentProfile.value?.kids == true) else emptyList() }
    val saga by produceState<Pair<app.tvo.tv.data.Tmdb.Saga, List<MetaPreview>>?>(null, p.id) {
        value = if (p.type == "movie" && app.tvo.tv.data.Tmdb.enabled) app.tvo.tv.data.Tmdb.sagaOf(p.type, p.id) else null
    }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val logoDark by produceState(false, p.logo) { value = p.logo?.let { logoIsDark(ctx, it) } ?: false }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val mainState = androidx.compose.foundation.lazy.rememberLazyListState()
    // Le défilement est laissé à BringIntoView/à la navigation TV.
    // Ne pas forcer la remontée en haut au retour du focus : cela provoquait des sauts
    // et entrait en conflit avec le défilement automatique des éléments Compose.
    // Défilement de la page : quand le focus est sur les boutons du haut, la page ne bouge JAMAIS (cause du clignotement).
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    val cfg = androidx.compose.ui.platform.LocalConfiguration.current
    var heroMeasured by remember { mutableStateOf(0f) }
    val heroFullPx = maxOf((cfg.screenHeightDp - 72).coerceAtLeast(340) * density, heroMeasured)
    val widthPx = cfg.screenWidthDp * density
    // Deux « pages », comme Nuvio :
    //  - page 1 = la fiche (logo, boutons, infos) : tant qu'on est sur les boutons, la fiche est affichée en entier ;
    //  - page 2 = tout le reste : dès qu'on descend, le premier bloc (onglets ou épisodes) se cale en haut de l'écran,
    //    la fiche disparaît d'un coup ; ensuite on ne défile que du nécessaire ;
    //  - dans une rangée (défilement horizontal) : la carte se cale à gauche.
    val heroFocus = remember { java.util.concurrent.atomic.AtomicBoolean(true) }
    var onHero by androidx.compose.runtime.saveable.rememberSaveable(p.id) { mutableStateOf(true) }
    // Retour depuis les rangées du bas : on remonte d'abord sur « Regarder » ; un 2e Retour quitte la fiche
    androidx.activity.compose.BackHandler(enabled = !onHero && trailerMode == 0) {
        scope.launch { mainState.scrollToItem(0); delay(90); runCatching { playFr.requestFocus() } }
    }
    val pageSpec = remember(widthPx, density, mainState) {
        object : androidx.compose.foundation.gestures.BringIntoViewSpec {
            override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
                if (kotlin.math.abs(containerSize - widthPx) < 8f) return RowSideSpec.calculateScrollDistance(offset, size, containerSize)
                val items = mainState.layoutInfo.visibleItemsInfo
                if (heroFocus.get()) {
                    val hero = items.firstOrNull { it.index == 0 }
                    return hero?.offset?.toFloat() ?: (offset - 160f * density)
                }
                val top = 28f * density; val bottom = 40f * density
                val page2 = items.firstOrNull { it.index == 1 }
                var d = if (page2 != null) page2.offset - top else 0f
                val after = offset - d
                if (after + size > containerSize - bottom) d += (after + size) - (containerSize - bottom)
                else if (after < top) d += after - top
                return d
            }
        }
    }
    val screenH = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp
    // Hauteur du bloc d'infos : toujours assez courte pour que la 1re rangée reste visible (sinon elle n'est pas atteignable)
    // Série : saisons à droite et épisodes en bas, sur le même écran que le titre (maquette)
    val seriesLayout = p.type == "series" && seasons.isNotEmpty()
    val heroFull = if (seriesLayout) (screenH - 12).coerceAtLeast(380).dp else (screenH - 72).coerceAtLeast(340).dp
    var anyFocus by remember { mutableStateOf(false) }
    var opened by remember { mutableStateOf(!onHero) }
    Box(Modifier.fillMaxSize().onFocusChanged { anyFocus = it.hasFocus }) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        // Visuel plein écran (image fixe), voilé à gauche et en bas pour garder le texte lisible
        Box(Modifier.fillMaxSize()) {
            FbImage(p.background ?: p.poster, p.id, false, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(
                0.0f to Color.Black.copy(alpha = 0.94f), 0.5f to Color.Black.copy(alpha = 0.7f), 0.85f to Color.Transparent)))
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.0f to Color.Black.copy(alpha = 0.35f), 0.18f to Color.Transparent,
                0.55f to Color.Transparent, 0.8f to Color.Black.copy(alpha = 0.75f), 1f to Color.Black.copy(alpha = 0.92f))))
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(TvoColors.Blue.copy(alpha = 0.20f), Color.Transparent),
                center = androidx.compose.ui.geometry.Offset(0f, 1400f), radius = 1300f)))
        }
        // Pas de voile dynamique au changement de focus : il assombrissait toute la fiche
        // lorsque l'utilisateur descendait vers la distribution ou les rangées.
        // Le dégradé fixe de l'image au-dessus suffit à garder les textes lisibles.
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.gestures.LocalBringIntoViewSpec provides pageSpec) {
        LazyColumn(Modifier.fillMaxSize(), state = mainState, contentPadding = PaddingValues(top = 0.dp, bottom = 56.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item(key = "hero") {
        Box(Modifier.fillMaxWidth().heightIn(min = heroFull).onSizeChanged { heroMeasured = it.height.toFloat() }.padding(top = 28.dp, bottom = 8.dp).onFocusChanged { heroFocus.set(it.hasFocus); onHero = it.hasFocus }) {
                    Column(Modifier.padding(start = 48.dp).width(760.dp)) {
                        // Logo manquant ou cassé : le titre du film en texte stylé à la place
                        var logoFail by remember(p.logo) { mutableStateOf(false) }
                        if (p.logo != null && !logoFail) AsyncImage(p.logo, p.name, Modifier.height(96.dp).fillMaxWidth(0.9f), contentScale = ContentScale.Fit, alignment = Alignment.CenterStart,
                            colorFilter = if (logoDark) WhiteLogoFilter else null, onError = { logoFail = true })
                        else StyledTitle(p.name, 48)
                        Spacer(Modifier.height(6.dp))
                        // Boutons d'abord (pilule « Regarder » + boutons ronds), comme sur la maquette
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (soon != null) SoonButton(soon!!, Modifier.focusRequester(playFr)) { android.widget.Toast.makeText(ctx, soon + ". Reviens bientôt !", android.widget.Toast.LENGTH_LONG).show() }
                            else PillButton(if (targetProgress != null && !targetProgress.finished && targetProgress.fraction > 0.02f) "Reprendre" else "Regarder", {
                                if (targetProgress != null && !targetProgress.finished && targetProgress.fraction > 0.02f) resumeFast(ctx, scope, nav, p.type, p.id, target)
                                else nav.openStreams(p.type, p.id, target)
                            }, Modifier.focusRequester(playFr))
                            RoundButton(if (inList) Icons.Default.Check else Icons.Default.Add) {
                                store.toggleLibrary(LibraryItem(p.id, p.type, p.name, p.poster, p.background))
                                android.widget.Toast.makeText(ctx, if (inList) removedLabel(p.id) else "Ajouté à ma liste", android.widget.Toast.LENGTH_SHORT).show()
                            }
                            if (p.type == "movie") {
                                val seen = targetProgress?.finished == true
                                RoundButton(Icons.Default.CheckCircle, active = seen) {
                                    val pid = store.currentProfile.value?.id
                                    if (pid != null) store.saveProgress(pid, Progress(target, p.id, p.type, p.name, p.poster, p.background,
                                        position = if (seen) 0 else 1, duration = 1, updatedAt = System.currentTimeMillis()))
                                    android.widget.Toast.makeText(ctx, if (seen) "Marqué non vu" else "Marqué comme vu", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                            // Bande-annonce : plein écran avec le son (Retour pour fermer)
                            if (trailer != null) RoundButton(TvIcon) { videoKey = null; trailerMode = 2 }
                        }
                        val tm = meta.extra["tmdb"]
                        val dl = meta.extra["date"] ?: p.releaseInfo
                        val shadow = androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Color(0x99000000), androidx.compose.ui.geometry.Offset(0f, 2f), 6f))
                        if (!seriesLayout) {
                            // Ligne 1 : notes, année, durée, classification, tout au même endroit et sur la même ligne
                            androidx.compose.foundation.layout.FlowRow(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (tm != null) RatingTag("TMDB", Color(0xFF0D253F), Color(0xFF90CEA1), tm.substringBefore(","))
                                if (!p.imdbRating.isNullOrBlank()) RatingTag("IMDb", Color(0xFFF5C518), Color.Black, p.imdbRating)
                                if (dl != null) InfoPill(dl, strong = true)
                                meta.runtime?.takeIf { it.isNotBlank() }?.let { InfoPill(it) }
                                val tag = listOfNotNull(meta.extra["cert"], meta.extra["statusFr"]?.uppercase()).joinToString("  |  ")
                                if (tag.isNotBlank()) Text(tag, Modifier.border(1.5.dp, Color.White.copy(alpha = 0.7f), SquircleShape(8.dp)).padding(horizontal = 10.dp, vertical = 3.dp),
                                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                            }
                            // Ligne 2 : genres
                            if (p.genres.isNotEmpty()) androidx.compose.foundation.layout.FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                p.genres.take(4).forEach { InfoPill(genreLabel(it)) }
                            }
                        }
                        if (!p.description.isNullOrBlank()) Text(p.description, Modifier.padding(top = 16.dp).widthIn(max = if (seriesLayout) 650.dp else 760.dp), fontSize = 17.sp,
                            color = Color.White.copy(alpha = 0.95f), maxLines = if (seriesLayout) 3 else 4, overflow = TextOverflow.Ellipsis, lineHeight = 25.sp, style = shadow)
                        if (p.description.isNullOrBlank() && !app.tvo.tv.data.Tmdb.enabled) Text("Ajoute ta clé TMDB (Réglages) pour les résumés en français.", Modifier.padding(top = 10.dp), fontSize = 13.sp, color = TvoColors.Cyan)
                        if (seriesLayout) {
                            if (p.genres.isNotEmpty() || dl != null) Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                p.genres.take(3).forEach { InfoPill(genreLabel(it)) }
                                if (dl != null) InfoPill(dl, strong = true)
                            }
                        } else {
                            // Bas de fiche : réalisateur, pays et langue en texte discret
                            if (meta.director.isNotEmpty()) Row(Modifier.padding(top = 14.dp).clip(RoundedCornerShape(14.dp)).background(Color(0x66141B2E))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                androidx.tv.material3.Icon(Icons.Default.Person, null, Modifier.size(22.dp), tint = TvoColors.Muted)
                                Column {
                                    Text(if (p.type == "series") "Création" else "Réalisation", fontSize = 12.sp, color = TvoColors.Muted)
                                    Text(meta.director.joinToString(", "), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            val info = listOfNotNull(meta.extra["countryName"] ?: meta.extra["country"], meta.extra["lang"]?.uppercase()).joinToString("   •   ")
                            if (info.isNotBlank()) Text(info, Modifier.padding(top = 4.dp), fontSize = 14.sp, color = Color.White.copy(alpha = 0.6f), style = shadow)
                        }
                        if (targetProgress != null && !targetProgress.finished && targetProgress.fraction > 0.02f) {
                            val left = ((targetProgress.duration - targetProgress.position) / 60000).coerceAtLeast(1)
                            Text("Il reste $left min", Modifier.padding(top = 4.dp), fontSize = 12.sp, color = TvoColors.Muted)
                        }
                    }
                    if (seriesLayout) {
                        // Saisons à droite : la saison choisie est blanche et soulignée d'un trait, les autres estompées
                        // En arrivant dans la liste, on tombe sur la saison affichée (pas sur la plus proche à l'écran)
                        val seasonReqs = remember(seasons) { seasons.associateWith { FocusRequester() } }
                        val epCount = remember(meta) { meta.episodes.groupBy { it.season }.mapValues { e -> e.value.distinctBy { it.id }.size } }
                        Column(Modifier.align(Alignment.TopEnd).padding(top = 56.dp, end = 52.dp).width(230.dp), horizontalAlignment = Alignment.End) {
                            Text(if (seasons.size > 1) "${seasons.count { it != 0 }} SAISONS" else "SAISON", Modifier.padding(end = 12.dp, bottom = 6.dp),
                                fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, color = Color.White.copy(alpha = 0.55f))
                            LazyColumn(Modifier.heightIn(max = 260.dp).fillMaxWidth()
                                .focusProperties { enter = { seasonReqs[season] ?: FocusRequester.Default } }.focusGroup(),
                                horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                items(seasons) { s -> Box(Modifier.focusRequester(seasonReqs.getValue(s))) {
                                    SeasonLabel(if (s == 0) "Bonus" else "Saison %02d".format(s), s == season, epCount[s] ?: 0) { season = s }
                                } }
                            }
                        }
                        // Épisodes de la saison en bas de l'écran
                        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth()) {
                            val eps = meta.episodes.filter { it.season == season }.distinctBy { it.id }
                            val startIndex = eps.indexOfFirst { it.id == target }.coerceAtLeast(0)
                            val listState = rememberLazyListState(startIndex)
                            val fr = remember { FocusRequester() }
                            val epReqs = remember(season, eps.size) { List(eps.size) { FocusRequester() } }
                            var epAt by remember(season) { mutableStateOf(-1) }
                            // Passage d'une saison à l'autre depuis la rangée : « first » = 1er épisode, « last » = dernier
                            var jump by remember { mutableStateOf<String?>(null) }
                            LaunchedEffect(season, jump) {
                                val j = jump ?: return@LaunchedEffect
                                val idx = if (j == "last") eps.lastIndex else 0
                                if (idx >= 0) { listState.scrollToItem(idx); delay(60); runCatching { epReqs[idx].requestFocus() } }
                                jump = null
                            }
                            // Autre saison choisie à droite : la rangée repart de son 1er épisode (elle restait décalée au milieu)
                            var shownSeason by remember { mutableStateOf(season) }
                            LaunchedEffect(season) { if (shownSeason != season) { shownSeason = season; if (jump == null) listState.scrollToItem(0) } }
                            val si = seasons.indexOf(season)
                            Text(listOfNotNull(if (season == 0) "Bonus" else "Saison $season", "${eps.size} épisode${if (eps.size > 1) "s" else ""}").joinToString("  ·  "),
                                Modifier.padding(start = 50.dp), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.8f))
                            LazyRow(Modifier.focusProperties { enter = {
                                // On arrive sur l'épisode déjà choisi, sinon sur le premier affiché (pas sur le plus proche à l'écran)
                                val vis = listState.layoutInfo.visibleItemsInfo.filter { it.offset >= -4 }.map { it.index }
                                val want = if (epAt in vis) epAt else if (startIndex in vis) startIndex else vis.firstOrNull()
                                want?.let { epReqs.getOrNull(it) } ?: FocusRequester.Default
                            } }.onPreviewKeyEvent { e ->
                                if (e.type != androidx.compose.ui.input.key.KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                when {
                                    e.key == androidx.compose.ui.input.key.Key.DirectionRight && epAt == eps.lastIndex && si in 0 until seasons.lastIndex -> { season = seasons[si + 1]; jump = "first"; true }
                                    e.key == androidx.compose.ui.input.key.Key.DirectionLeft && epAt == 0 && si > 0 -> { season = seasons[si - 1]; jump = "last"; true }
                                    else -> false
                                }
                            }, state = listState, contentPadding = PaddingValues(horizontal = 48.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                itemsIndexed(eps, key = { ki, it -> "${it.id}#$ki" }) { i, v -> Box((if (i == startIndex) Modifier.focusRequester(fr) else Modifier).focusRequester(epReqs[i])
                                    .onFocusChanged { if (it.hasFocus) epAt = i }.focusGroup()) {
                                    EpisodeTile(v, p.background ?: p.poster, progress.firstOrNull { it.videoId == v.id }) { nav.openStreams(p.type, p.id, v.id) }
                                } }
                            }
                        }
                    }
        }
        }
            if (seasons.isNotEmpty() && !seriesLayout) {
                item(key = "epsTitle") { DetailHeading("Épisodes") }
                item {
                    val fr = remember { FocusRequester() }
                    LazyRow(Modifier, contentPadding = PaddingValues(horizontal = 48.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        itemsIndexed(seasons) { i, s -> Box(if (i == 0) Modifier.focusRequester(fr).focusGroup() else Modifier) { Chip(if (s == 0) "Bonus" else "Saison $s", s == season, { season = s }) } }
                    }
                }
                item {
                    val eps = meta.episodes.filter { it.season == season }.distinctBy { it.id }
                    val startIndex = eps.indexOfFirst { it.id == target }.coerceAtLeast(0)
                    val listState = rememberLazyListState(startIndex)
                    val fr = remember { FocusRequester() }
                    LazyRow(Modifier, state = listState, contentPadding = PaddingValues(horizontal = 48.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        itemsIndexed(eps, key = { ki, it -> "${it.id}#$ki" }) { i, v -> Box(if (i == startIndex) Modifier.focusRequester(fr).focusGroup() else Modifier) { EpisodeCard(v, p.background ?: p.poster, progress.firstOrNull { it.videoId == v.id }) { nav.openStreams(p.type, p.id, v.id) } } }
                    }
                    val current = eps.getOrNull(startIndex)
                    if (current?.overview != null) Text(current.overview, Modifier.padding(start = 48.dp, top = 4.dp).width(700.dp),
                        fontSize = 14.sp, color = TvoColors.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            // Onglets façon Nuvio : un seul titre cliquable par contenu ; choisir un onglet change la rangée du dessous
            val tabsAvail = listOfNotNull(
                if (meta.people.isNotEmpty()) 0 to (if (p.type == "series") "Création et distribution" else "Réalisation et distribution") else null,
                if (similar.isNotEmpty()) 1 to "Similaires" else null,
                if (videos.isNotEmpty()) 2 to "Bande-annonce" else null,
            )
            if (tabsAvail.isNotEmpty()) item(key = "tabs") {
                if (tabsAvail.none { it.first == tab }) tab = tabsAvail.first().first
                // En arrivant sur les onglets (par le haut ou le bas), on retombe toujours sur l'onglet choisi : jamais de changement surprise
                val tabReqs = remember(tabsAvail.size) { List(tabsAvail.size) { FocusRequester() } }
                val sel = tabsAvail.indexOfFirst { it.first == tab }.coerceAtLeast(0)
                Row(Modifier.padding(start = 42.dp, top = 6.dp).focusProperties { enter = { tabReqs[sel] } }.focusGroup(), verticalAlignment = Alignment.CenterVertically) {
                    tabsAvail.forEachIndexed { i, (k, label) ->
                        if (i > 0) Box(Modifier.padding(horizontal = 8.dp).width(1.5.dp).height(22.dp).background(Color.White.copy(alpha = 0.4f)))
                        TabLabel(label, tab == k, { tab = k }, Modifier.focusRequester(tabReqs[i]).onFocusChanged { if (it.isFocused) tab = k })
                    }
                }
            }
            if (tabsAvail.isNotEmpty()) item(key = "tabContent") {
                // Hauteur réservée identique pour tous les onglets : la page ne bouge pas quand on change d'onglet
                Box(Modifier.fillMaxWidth().heightIn(min = 236.dp)) {
                if (tab == 0 && meta.people.isNotEmpty()) run {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val rf = rememberRowFocus()
                    val people = meta.people.distinctBy { it.id }
                    var allCast by remember(p.id) { mutableStateOf(false) }
                    val shown = if (allCast) people else people.take(10)
                    LazyRow(Modifier.rowEnter(rf), contentPadding = PaddingValues(horizontal = 48.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        itemsIndexed(shown, key = { ki, it -> "${it.id}#$ki" }) { i, person -> RowItem(rf, i) { PersonBubble(person) { nav.openPerson(person.id) } } }
                        if (!allCast && people.size > shown.size) item(key = "allcast") {
                            RowItem(rf, shown.size) { CastAllTile(people.size) { allCast = true } }
                        }
                    }
                }
            }
                if (tab == 1 && similar.isNotEmpty()) run {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val rf = rememberRowFocus()
                    LazyRow(Modifier.rowEnter(rf), contentPadding = PaddingValues(horizontal = 48.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        itemsIndexed(similar.distinctBy { it.id }, key = { ki, it -> "${it.id}#$ki" }) { i, m -> RowItem(rf, i) { PosterCard(m, { nav.openMeta(m) }, width = 136.dp) } }
                    }
                }
            }
            // Vidéos en français par type (bandes-annonces, teasers, extraits…) : OK = plein écran avec le son
                if (tab == 2 && videos.isNotEmpty()) run {
                val types = VTYPES.keys.filter { t -> videos.any { it.type == t } }
                var cur by remember(videos) { mutableStateOf(types.firstOrNull() ?: "Trailer") }
                var lang by remember(videos) { mutableStateOf("all") }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.padding(start = 48.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (types.size > 1) types.forEach { t -> Chip(VTYPES[t] ?: t, t == cur, { cur = t }) }
                        if (types.size > 1) Box(Modifier.padding(horizontal = 6.dp).width(1.dp).height(22.dp).background(Color.White.copy(alpha = 0.3f)))
                        LANGS.forEach { (k, l) -> Chip(l, lang == k, { lang = k }) }
                    }
                    val list = videos.filter { it.type == cur && (lang == "all" || videoLang(it.name) == lang) }
                    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.gestures.LocalBringIntoViewSpec provides RowSideSpec) {
                        val rf = rememberRowFocus()
                        LazyRow(Modifier.rowEnter(rf), contentPadding = PaddingValues(horizontal = 48.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            itemsIndexed(list, key = { ki, v -> "${v.key}#$ki" }) { i, v -> RowItem(rf, i) {
                                Column(Modifier.width(260.dp)) {
                                    WideCard(image = "https://i.ytimg.com/vi/${v.key}/hqdefault.jpg", title = v.name, subtitle = v.year ?: "", progress = null,
                                        onClick = { videoKey = v.key; trailerMode = 2 }, width = 260.dp, showPlay = true)
                                    Text(v.name, Modifier.padding(top = 6.dp), fontSize = 13.sp, color = TvoColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            } }
                        }
                    }
                }
            }
                }
            }
            // Productions : studios (et chaîne pour une série), avec leur logo ; OK ouvre leurs films et séries
            val makers = if (Tvo.store.currentProfile.value?.kids == true) emptyList() else meta.extra["companies"].orEmpty().split(";;").map { it.split("|") }.filter { it.size == 3 }
            if (makers.isNotEmpty()) item(key = "makers") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DetailHeading(if (makers.any { it[0].startsWith("net:") }) "Chaînes et productions" else "Productions")
                    val rf = rememberRowFocus()
                    LazyRow(Modifier.rowEnter(rf), contentPadding = PaddingValues(horizontal = 48.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        itemsIndexed(makers, key = { _, m -> m[0] }) { i, m -> RowItem(rf, i) { MakerTile(m[0], m[1], m[2], p.type) { nav.openGenre(p.type, "${m[0]}:${m[1]}") } } }
                    }
                }
            }
            saga?.let { sg -> item(key = "saga") {
                val nm = sg.first.name.replace(" - Saga", "").replace(" Collection", "").trim()
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    DetailHeading("$nm - Saga")
                    val rf = rememberRowFocus()
                    LazyRow(Modifier.rowEnter(rf), contentPadding = PaddingValues(horizontal = 48.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        itemsIndexed(sg.second.distinctBy { it.id }, key = { ki, m -> "${m.id}#$ki" }) { i, m -> RowItem(rf, i) {
                            Column(Modifier.width(280.dp)) {
                                WideCard(image = m.background ?: m.poster, title = m.name,
                                    subtitle = listOfNotNull("SAGA ${i + 1}/${sg.second.size}", m.genres.firstOrNull()?.let { genreLabel(it) }, m.imdbRating?.let { "★ $it" }, m.releaseInfo).joinToString(" • "),
                                    progress = null, onClick = { nav.openMeta(m) }, width = 280.dp)
                                Text(m.name + (m.releaseInfo?.let { " ($it)" } ?: ""), Modifier.padding(top = 6.dp), fontSize = 13.sp, color = TvoColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        } }
                    }
                }
            } }
        }
        }
        // Petite flèche discrète, au centre en bas : il y a la distribution, les similaires et la bande-annonce en dessous
        val moreBelow = meta.extra["companies"] != null || meta.people.isNotEmpty() || similar.isNotEmpty() || videos.isNotEmpty()
        if (onHero && moreBelow && trailerMode == 0) {
            val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "more")
            val dyState = t.animateFloat(0f, 5f, androidx.compose.animation.core.infiniteRepeatable(
                androidx.compose.animation.core.tween(900, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                androidx.compose.animation.core.RepeatMode.Reverse), label = "dy")
            androidx.compose.foundation.Canvas(Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp).offset { androidx.compose.ui.unit.IntOffset(0, (dyState.value * density).toInt()) }.size(width = 30.dp, height = 16.dp)) {
                val w = 3.dp.toPx()
                drawLine(Color.White.copy(alpha = 0.6f), androidx.compose.ui.geometry.Offset(w, w), androidx.compose.ui.geometry.Offset(size.width / 2f, size.height - w), w, androidx.compose.ui.graphics.StrokeCap.Round)
                drawLine(Color.White.copy(alpha = 0.6f), androidx.compose.ui.geometry.Offset(size.width - w, w), androidx.compose.ui.geometry.Offset(size.width / 2f, size.height - w), w, androidx.compose.ui.graphics.StrokeCap.Round)
            }
        }
    }
    // Bande-annonce plein écran avec le son. Retour pour fermer ; à la fin, retour automatique à la fiche.
    val fullKey = videoKey ?: trailer
    if (trailerWin && fullKey != null) Box(Modifier.fillMaxSize().background(Color.Black)) {
        TrailerView(fullKey, Modifier.fillMaxSize(), cover = false, loop = false, onEnded = { trailerMode = 0; videoKey = null })
        var hint by remember { mutableStateOf(true) }
        LaunchedEffect(Unit) { delay(3500); hint = false }
        if (hint) Text("Bande-annonce VF · ${p.name}  —  Retour pour fermer", Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp)
            .clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 18.dp, vertical = 8.dp), fontSize = 15.sp, color = Color.White)
    }
    }
    // La sélection va toujours quelque part : « Regarder » à l'ouverture, et aussi si elle s'est perdue (retour d'une page, rangée rechargée…)
    val winFocused = androidx.compose.ui.platform.LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(anyFocus, winFocused, trailerMode) {
        if (anyFocus || !winFocused || trailerMode != 0) return@LaunchedEffect
        delay(if (opened) 600 else 100)
        repeat(6) { opened = true; if (onHero || it > 0) mainState.scrollToItem(0); runCatching { playFr.requestFocus() }; delay(250) }
    }
}

/** Saison dans la liste de droite (fiche série) : choisir une saison au focus, sans clic. */
@Composable
private fun SeasonLabel(text: String, on: Boolean, count: Int = 0, onPick: () -> Unit) {
    androidx.tv.material3.Surface(
        onClick = onPick,
        modifier = Modifier.onFocusChanged { if (it.isFocused) onPick() },
        shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(SquircleShape(10.dp)),
        scale = androidx.tv.material3.ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
        colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, contentColor = if (on) Color.White else Color.White.copy(alpha = 0.38f),
            focusedContainerColor = Color.White.copy(alpha = 0.14f), focusedContentColor = Color.White),
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.End) {
                Text(text, fontSize = if (on) 22.sp else 19.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold, letterSpacing = 0.5.sp)
                if (count > 0) Text("$count épisode${if (count > 1) "s" else ""}", fontSize = 12.sp, color = androidx.tv.material3.LocalContentColor.current.copy(alpha = 0.7f))
            }
            Box(Modifier.padding(start = 12.dp).width(28.dp).height(2.dp).background(if (on) TvoColors.Blue else Color.Transparent))
        }
    }
}

/** Épisode en bas de la fiche série : vignette paysage, « ÉP 1 » en bas à droite, lecture au centre quand on le choisit. */
@Composable
private fun EpisodeTile(v: Video, fallback: String?, pr: Progress?, onClick: () -> Unit) {
    val shape = SquircleShape(12.dp)
    var focused by remember { mutableStateOf(false) }
    Column(Modifier.width(220.dp)) {
        androidx.tv.material3.Surface(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).onFocusChanged { focused = it.isFocused },
            shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(shape),
            scale = androidx.tv.material3.ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
            border = androidx.tv.material3.ClickableSurfaceDefaults.border(focusedBorder = androidx.tv.material3.Border(androidx.compose.foundation.BorderStroke(3.dp, Color.White), shape = shape)),
            colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(containerColor = TvoColors.Surface, focusedContainerColor = TvoColors.Surface),
        ) {
            Box(Modifier.fillMaxSize()) {
                FbImage(v.thumbnail ?: fallback, v.id, false, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color(0xD9000000))))
                Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(30.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.6f))
                    .border(1.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                    androidx.tv.material3.Icon(Icons.Default.PlayArrow, null, Modifier.size(16.dp), tint = Color.White)
                }
                v.runtime?.let { Text("$it min", Modifier.align(Alignment.BottomStart).padding(start = 10.dp, bottom = 8.dp), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White,
                    style = androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Color(0xAA000000), androidx.compose.ui.geometry.Offset(0f, 2f), 8f))) }
                if (pr != null && !pr.finished && pr.fraction >= 0.02f) Text("En cours", Modifier.align(Alignment.TopEnd).padding(8.dp).clip(SquircleShape(6.dp))
                    .background(Color(0xB8000000)).padding(horizontal = 6.dp, vertical = 1.dp), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                if (pr?.finished == true) Text("VU", Modifier.align(Alignment.TopStart).padding(8.dp).clip(SquircleShape(6.dp)).background(TvoColors.Blue).padding(horizontal = 6.dp, vertical = 1.dp),
                    fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text("ÉP ${v.episode ?: "?"}", Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = 6.dp), fontSize = 20.sp, fontWeight = FontWeight.Black, color = Color.White,
                    style = androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Color(0xAA000000), androidx.compose.ui.geometry.Offset(0f, 2f), 8f)))
                val f = pr?.fraction ?: 0f
                if (f > 0.02f && pr?.finished != true) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp).background(Color.White.copy(alpha = 0.25f))) {
                    Box(Modifier.fillMaxWidth(f.coerceIn(0f, 1f)).fillMaxHeight().background(TvoColors.Blue))
                }
            }
        }
        Text(v.title.ifBlank { "Épisode ${v.episode ?: ""}" }, Modifier.padding(top = 6.dp, start = 2.dp), fontSize = 13.sp, color = if (focused) Color.White else TvoColors.Muted,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun EpisodeCard(v: Video, fallback: String?, pr: Progress?, onClick: () -> Unit) {
    Column(Modifier.width(260.dp)) {
        WideCard(
            image = v.thumbnail ?: fallback,
            fallbackImage = fallback,
            title = "É${v.episode ?: "?"} · ${v.title.ifBlank { "Épisode ${v.episode ?: ""}" }}",
            subtitle = v.released?.take(10)?.let { d -> d.split("-").takeIf { it.size == 3 }?.let { "${it[2]}/${it[1]}/${it[0]}" } },
            progress = pr?.fraction,
            onClick = onClick,
            width = 260.dp,
            badge = if (pr?.finished == true) "VU" else null,
        )
    }
}


/**
 * Photo d'une personne. [face] : cadrage automatique sur le visage fourni par TMDB (petits ronds) ; s'il échoue, la photo simple.
 * Sans photo, ou si elle ne se charge pas : une silhouette sur fond bleu nuit, jamais un rond vide ou cassé. Même règle dans app.js (faceHTML).
 */
@Composable
fun PersonPhoto(url: String?, name: String, face: Boolean) {
    var step by remember(url) { mutableStateOf(0) }
    val src = when { url == null -> null; face && step == 0 -> url.replace(Regex("/t/p/w\\d+/"), "/t/p/w180_and_h180_face/"); step <= 1 -> url; else -> null }
    Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF22325C), Color(0xFF131D38))))) {
        androidx.tv.material3.Icon(KidsIcons.Person, null, Modifier.align(Alignment.BottomCenter).fillMaxWidth(0.92f).aspectRatio(1f), tint = Color(0xFF8296C2))
        if (src != null) AsyncImage(src, name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter, onError = { step = if (face && step == 0) 1 else 2 })
    }
}

@Composable
fun PersonBubble(person: app.tvo.tv.data.Person, onFocus: () -> Unit = {}, onClick: () -> Unit) {
    Column(Modifier.width(120.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        androidx.tv.material3.Surface(
            onClick = { FocusMemory.remember("person", person.id); onClick() }, modifier = Modifier.size(112.dp).restoreFocus("person", person.id).onFocusChanged { if (it.isFocused) onFocus() },
            shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(androidx.compose.foundation.shape.CircleShape),
            scale = androidx.tv.material3.ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
            border = androidx.tv.material3.ClickableSurfaceDefaults.border(focusedBorder = androidx.tv.material3.Border(
                androidx.compose.foundation.BorderStroke(3.dp, Color.White), shape = androidx.compose.foundation.shape.CircleShape),
                border = androidx.tv.material3.Border(androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)), shape = androidx.compose.foundation.shape.CircleShape)),
            colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(containerColor = TvoColors.Surface2, focusedContainerColor = TvoColors.Surface2),
        ) {
            PersonPhoto(person.photo, person.name, face = true)
        }
        Text(person.name, Modifier.padding(top = 8.dp), fontSize = 14.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, color = TvoColors.Text, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        person.role?.let { Text(it, fontSize = 12.sp, color = TvoColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

/**
 * Page d'un acteur ou d'une actrice : à gauche, un panneau fixe (portrait, nom, repères) toujours visible pendant le défilement ;
 * à droite, la biographie, « Connu pour », « Prochainement », les partenaires à l'écran et toute la filmographie (avec le rôle joué).
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun PersonScreen(id: String, nav: Nav) {
    val profile by Tvo.store.currentProfile.collectAsState()
    val kids = profile?.kids == true
    var tick by remember { mutableStateOf(0) }
    // null : en cours ; Result vide : page introuvable (réseau)
    val page by produceState<Result<app.tvo.tv.data.Tmdb.PersonPage?>?>(null, id, kids, tick) { value = null; value = Result.success(app.tvo.tv.data.Tmdb.person(id, kids)) }
    val p = (page ?: return CenterMessage("Chargement…")).getOrNull() ?: return PersonMissing { tick++ }
    val partners by produceState<List<app.tvo.tv.data.Person>>(emptyList(), p) { value = runCatching { app.tvo.tv.data.Tmdb.partners(p) }.getOrDefault(emptyList()) }
    val progress by Tvo.store.progress.collectAsState()
    val seen = remember(progress) { progress.filter { it.type == "movie" && it.finished }.map { it.metaId }.toSet() }
    val heroFr = remember { FocusRequester() }
    val knownFr = remember { FocusRequester() }
    val bioFr = remember { FocusRequester() }
    var kind by rememberSaveable { mutableStateOf("all") }
    var sort by rememberSaveable { mutableStateOf("new") }
    var bioOpen by remember { mutableStateOf(false) }
    if (bioOpen && p.bio != null) BioDialog(p.name, p.bio) { bioOpen = false }
    val works = remember(p, kind, sort) {
        val f = p.works.filter { kind == "all" || it.type == kind || (kind == "dir" && it.id in p.directed) }
        val y = { m: app.tvo.tv.data.MetaPreview -> m.releaseInfo?.take(4)?.toIntOrNull() ?: 0 }
        when (sort) { "new" -> f.sortedByDescending(y); "old" -> f.filter { y(it) > 0 }.sortedBy(y) + f.filter { y(it) == 0 }; else -> f }
    }
    val hasKnown = p.knownFor.size >= 3
    val firstFr = if (hasKnown) knownFr else if (p.works.isEmpty() && p.bio != null) bioFr else heroFr
    val grid = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val deep by remember { androidx.compose.runtime.derivedStateOf { grid.firstVisibleItemIndex > 6 } }
    // Filmographie longue : Retour remonte en haut, le Retour suivant quitte la page
    BackToTop(deep) { grid.scrollToItem(0); androidx.compose.runtime.withFrameNanos { }; androidx.compose.runtime.withFrameNanos { }; runCatching { firstFr.requestFocus() } }
    // Sélection sur la biographie ou « Connu pour » : page tout en haut. On attend la fin du défilement automatique, sinon les deux se battent.
    var top by remember { mutableStateOf(0) }
    LaunchedEffect(top) { if (top > 0) { kotlinx.coroutines.delay(16); runCatching { grid.animateScrollToItem(0) } } }
    val full: androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope.() -> androidx.compose.foundation.lazy.grid.GridItemSpan = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }
    var pageFocus by remember { mutableStateOf(false) }
    var visited by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.fillMaxSize().onFocusChanged { pageFocus = it.hasFocus }.imageBackdrop(TvoColors.Glow, p.backdrop)) {
    PersonPanel(p, seen, heroFr) { nav.openMeta(it) }
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.gestures.LocalBringIntoViewSpec provides GridCenterSpec) {
    androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
        state = grid,
        columns = androidx.compose.foundation.lazy.grid.GridCells.FixedSize(GridCardWidth),
        modifier = Modifier.weight(1f).fillMaxHeight(),
        contentPadding = PaddingValues(start = 14.dp, end = 40.dp, top = 32.dp, bottom = 48.dp), // 5 affiches par ligne à côté du panneau
        horizontalArrangement = Arrangement.spacedBy(GridGap),
        verticalArrangement = Arrangement.spacedBy(GridRowGap),
    ) {
        if (p.bio != null) item(key = "bio", span = full) {
            Row(Modifier.fillMaxWidth().onFocusChanged { if (it.hasFocus) top++ }, horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(p.bio, Modifier.weight(1f), fontSize = 15.sp, lineHeight = 21.sp, color = Color.White.copy(alpha = 0.88f), maxLines = 3, overflow = TextOverflow.Ellipsis)
                TvoButton("Biographie", { bioOpen = true }, Modifier.focusRequester(bioFr))
            }
        }
        if (hasKnown) item(key = "known", span = full) {
            PersonRow("Connu pour", Modifier.onFocusChanged { if (it.hasFocus) top++ }) {
                items(p.knownFor.size, key = { p.knownFor[it].id }) { i -> val m = p.knownFor[i]
                    LandscapeCard(m, { nav.openMeta(m) }, if (i == 0) Modifier.focusRequester(knownFr) else Modifier, width = 216.dp, sub = listOfNotNull(m.releaseInfo, p.roles[m.id] ?: "Réalisation".takeIf { m.id in p.directed }).joinToString("  ·  "), seen = m.id in seen) }
            }
        }
        if (p.soon.isNotEmpty()) item(key = "soon", span = full) {
            PersonRow("Prochainement") {
                items(p.soon.size, key = { p.soon[it].id }) { i -> val m = p.soon[i]
                    LandscapeCard(m, { nav.openMeta(m) }, width = 216.dp, sub = listOfNotNull(m.releaseInfo, p.roles[m.id]).joinToString("  ·  ")) }
            }
        }
        if (partners.isNotEmpty()) item(key = "partners", span = full) {
            PersonRow("Partenaires à l'écran") { items(partners.size, key = { partners[it].id }) { i -> PersonBubble(partners[i]) { nav.openPerson(partners[i].id) } } }
        }
        if (p.works.isNotEmpty()) item(key = "filters", span = full) {
            Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PersonTitle("Filmographie")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    val n = { k: String -> p.works.count { it.type == k } }
                    Chip("Tout (${p.works.size})", kind == "all", { kind = "all" }, big = true)
                    if (n("movie") > 0 && n("series") > 0) { Chip("Films (${n("movie")})", kind == "movie", { kind = "movie" }, big = true); Chip("Séries (${n("series")})", kind == "series", { kind = "series" }, big = true) }
                    val nd = p.works.count { it.id in p.directed }
                    if (nd > 0) Chip("Réalisation (${nd})", kind == "dir", { kind = "dir" }, big = true)
                    Box(Modifier.padding(horizontal = 6.dp).width(1.dp).height(24.dp).background(Color.White.copy(alpha = 0.25f)))
                    Chip(when (sort) { "new" -> "Tri : récents"; "old" -> "Tri : anciens"; else -> "Tri : populaires" }, false, { sort = when (sort) { "new" -> "old"; "old" -> "pop"; else -> "new" } }, big = true)
                }
            }
        }
        items(works.size, key = { "w" + works[it].id }) { i -> val m = works[i]
            PortraitCard(m, { nav.openMeta(m) }, width = GridCardWidth, sub = p.roles[m.id] ?: "Réalisation".takeIf { m.id in p.directed }, seen = m.id in seen) }
        if (p.works.isEmpty() && p.soon.isEmpty()) item(key = "none", span = full) { Text(if (kids) "Aucun titre pour enfants avec cette personne." else "Aucun film ni série trouvé.", Modifier.padding(top = 10.dp), fontSize = 17.sp, color = TvoColors.Muted) }
    }
    }
    }
    // À l'ouverture : premier film de « Connu pour » (sinon les boutons). Au retour d'une fiche, la carte quittée reprend la sélection.
    LaunchedEffect(p) {
        kotlinx.coroutines.delay(120)
        if (visited) repeat(8) { if (FocusMemory.pending) kotlinx.coroutines.delay(150) }
        visited = true
        if (!pageFocus) runCatching { firstFr.requestFocus() }
    }
}

/** Panneau fixe de la page d'une personne : il ne défile jamais, la photo et le nom restent toujours à l'écran. */
@Composable
private fun PersonPanel(p: app.tvo.tv.data.Tmdb.PersonPage, seen: Set<String>, fr: FocusRequester, open: (app.tvo.tv.data.MetaPreview) -> Unit) {
    Column(Modifier.width(238.dp).fillMaxHeight().padding(start = 46.dp, top = 32.dp, bottom = 20.dp)) {
        Box(Modifier.size(width = 164.dp, height = 236.dp).clip(SquircleShape(18.dp))) { PersonPhoto(p.photo, p.name, face = false) }
        p.job?.let { Text(it, Modifier.padding(top = 10.dp), fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold, color = TvoColors.Cyan, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        Text(p.name, Modifier.padding(top = 2.dp), fontSize = 23.sp, lineHeight = 27.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
        p.facts.take(3).forEach { Text(it, Modifier.padding(top = 2.dp), fontSize = 13.sp, lineHeight = 17.sp, color = Color.White.copy(alpha = 0.88f), maxLines = 1, overflow = TextOverflow.Ellipsis) }
        val nSeen = p.works.count { it.id in seen }
        Text(listOfNotNull(nbLabel(p.works.count { it.type == "movie" }, "film"), nbLabel(p.works.count { it.type == "series" }, "série"), if (nSeen > 0) "$nSeen vu" + (if (nSeen > 1) "s" else "") else null).joinToString("  ·  "),
            Modifier.padding(top = 4.dp), fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
        // Au hasard parmi les titres les plus connus, pas encore vus si possible
        val pool = p.knownFor.ifEmpty { p.works }.let { l -> l.filter { it.id !in seen }.ifEmpty { l } }
        if (pool.isNotEmpty()) TvoButton("Au hasard", { open(pool.random()) }, Modifier.padding(top = 12.dp).width(164.dp).focusRequester(fr), primary = true)
    }
}

private fun nbLabel(n: Int, one: String) = if (n == 0) null else "$n $one" + if (n > 1) "s" else ""

@Composable
private fun PersonTitle(t: String) = Text(t, fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun PersonRow(title: String, modifier: Modifier = Modifier, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PersonTitle(title)
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.gestures.LocalBringIntoViewSpec provides RowSideSpec) {
            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp), content = content)
        }
    }
}

@Composable
private fun PersonMissing(retry: () -> Unit) {
    val fr = remember { FocusRequester() }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Cette page ne s'ouvre pas", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
        Text("Vérifie la connexion internet, puis réessaie.", Modifier.padding(top = 8.dp, bottom = 22.dp), fontSize = 17.sp, color = TvoColors.Muted)
        TvoButton("Réessayer", retry, Modifier.focusRequester(fr), primary = true)
    }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(80); runCatching { fr.requestFocus() } }
}

/** Biographie complète : haut et bas pour lire, OK ou Retour pour fermer. */
@Composable
private fun BioDialog(name: String, bio: String, onClose: () -> Unit) {
    val scroll = androidx.compose.foundation.rememberScrollState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val fr = remember { FocusRequester() }
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color(0xF50B0B10)).onPreviewKeyEvent { e ->
            val n = e.nativeKeyEvent; val down = n.action == android.view.KeyEvent.ACTION_DOWN
            when (n.keyCode) {
                android.view.KeyEvent.KEYCODE_DPAD_DOWN -> { if (down) scope.launch { scroll.animateScrollBy(260f) }; true }
                android.view.KeyEvent.KEYCODE_DPAD_UP -> { if (down) scope.launch { scroll.animateScrollBy(-260f) }; true }
                android.view.KeyEvent.KEYCODE_DPAD_CENTER, android.view.KeyEvent.KEYCODE_ENTER, android.view.KeyEvent.KEYCODE_NUMPAD_ENTER -> { if (down && n.repeatCount == 0) onClose(); true }
                else -> false
            }
        }.focusRequester(fr).focusable().padding(horizontal = 130.dp, vertical = 44.dp)) {
            Text(name, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Text(bio, Modifier.padding(top = 14.dp).weight(1f, fill = false).verticalScroll(scroll), fontSize = 19.sp, lineHeight = 30.sp, color = Color.White.copy(alpha = 0.92f))
            Text((if (scroll.maxValue > 0) "▲ ▼ Lire la suite  ·  " else "") + "Retour : fermer", Modifier.padding(top = 16.dp), fontSize = 14.sp, color = TvoColors.Muted)
        }
    }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(60); runCatching { fr.requestFocus() } }
}


@Composable
private fun PillButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(50)
    // Bouton principal : couleur du profil (texte blanc) ; au focus il devient blanc avec un liseré de la couleur du profil
    androidx.tv.material3.Button(
        onClick = onClick, modifier = modifier.height(48.dp), shape = androidx.tv.material3.ButtonDefaults.shape(shape),
        contentPadding = PaddingValues(horizontal = 26.dp),
        colors = androidx.tv.material3.ButtonDefaults.colors(containerColor = TvoColors.Blue, contentColor = Color.White, focusedContainerColor = Color.White, focusedContentColor = Color.Black),
        scale = androidx.tv.material3.ButtonDefaults.scale(focusedScale = 1.06f),
        border = androidx.tv.material3.ButtonDefaults.border(focusedBorder = androidx.tv.material3.Border(androidx.compose.foundation.BorderStroke(0.dp, Color.Transparent), shape = shape)),
    ) {
        androidx.tv.material3.Icon(androidx.compose.material.icons.Icons.Filled.PlayArrow, null, Modifier.size(22.dp))
        androidx.compose.foundation.layout.Spacer(Modifier.width(8.dp))
        Text(text, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun RoundButton(icon: androidx.compose.ui.graphics.vector.ImageVector, active: Boolean = false, onClick: () -> Unit) {
    val shape = SquircleShape(14.dp)
    androidx.tv.material3.Button(
        onClick = onClick, modifier = Modifier.size(48.dp), shape = androidx.tv.material3.ButtonDefaults.shape(shape),
        contentPadding = PaddingValues(0.dp),
        colors = androidx.tv.material3.ButtonDefaults.colors(containerColor = if (active) TvoColors.Blue else Color.Transparent, contentColor = Color.White, focusedContainerColor = Color.White, focusedContentColor = Color.Black),
        scale = androidx.tv.material3.ButtonDefaults.scale(focusedScale = 1.08f),
        border = androidx.tv.material3.ButtonDefaults.border(
            border = if (active) androidx.tv.material3.Border.None else androidx.tv.material3.Border(androidx.compose.foundation.BorderStroke(1.5.dp, Color.White.copy(alpha = 0.55f)), shape = shape),
            focusedBorder = androidx.tv.material3.Border(androidx.compose.foundation.BorderStroke(3.dp, Color.White), shape = shape)),
    ) { androidx.compose.foundation.layout.Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { androidx.tv.material3.Icon(icon, null, Modifier.size(22.dp)) } }
}

@Composable
private fun Badge(text: String) {
    Text(text, Modifier.border(1.dp, Color.White.copy(alpha = 0.6f), SquircleShape(4.dp)).padding(horizontal = 6.dp, vertical = 1.dp),
        fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
}

@Composable
private fun TabLabel(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    androidx.tv.material3.Surface(
        onClick = onClick, modifier = modifier, shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(SquircleShape(6.dp)),
        colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, focusedContainerColor = Color.White.copy(alpha = 0.14f)),
        scale = androidx.tv.material3.ClickableSurfaceDefaults.scale(focusedScale = 1f),
    ) {
        Column(Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
            Text(text, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = if (selected) Color.White else Color.White.copy(alpha = 0.6f))
            Box(Modifier.padding(top = 3.dp).width(30.dp).height(3.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(50)).background(if (selected) TvoColors.Blue else Color.Transparent))
        }
    }
}

/** Icône « télé » (la bibliothèque d'icônes de base n'en a pas). */
private val TvIcon: androidx.compose.ui.graphics.vector.ImageVector by lazy {
    androidx.compose.ui.graphics.vector.ImageVector.Builder("Tv", 24.dp, 24.dp, 24f, 24f).addPath(
        androidx.compose.ui.graphics.vector.PathParser().parsePathString(
            "M21,3H3C1.9,3 1,3.9 1,5v12c0,1.1 0.9,2 2,2h5v2h8v-2h5c1.1,0 1.99,-0.9 1.99,-2L23,5c0,-1.1 -0.9,-2 -2,-2zM21,17H3V5h18v12z"
        ).toNodes(),
        fill = androidx.compose.ui.graphics.SolidColor(Color.White),
    ).build()
}

/** Types de vidéos TMDB, dans l'ordre d'affichage, avec leur nom en français. */
private val VTYPES = linkedMapOf("Trailer" to "Bandes-annonces", "Teaser" to "Teasers", "Clip" to "Extraits", "Featurette" to "Making-of",
    "Behind the Scenes" to "Coulisses", "Bloopers" to "Bêtisier", "Opening Credits" to "Génériques")

/** Petite pastille d'information (genre, année, durée…) en verre dépoli, lisible sur toutes les images. */
@Composable
private fun InfoPill(text: String, strong: Boolean = false) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(50)
    Text(text, Modifier.clip(shape).background(Color.White.copy(alpha = if (strong) 0.20f else 0.11f)).border(1.dp, Color.White.copy(alpha = 0.16f), shape)
        .padding(horizontal = 12.dp, vertical = 5.dp), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1)
}

/** Titre de section de la fiche : barre de couleur + texte. */
/** Studio ou chaîne, même famille que les cartes « Plateformes » : image d'un de ses titres, logo sur sa plaque, nom et nombre de titres. */
@Composable
internal fun MakerTile(key: String, name: String, logo: String, type: String, modifier: Modifier = Modifier.width(264.dp), onFocus: (String?) -> Unit = {}, onClick: () -> Unit) {
    val shape = SquircleShape(16.dp)
    val net = key.startsWith("net:")
    val look by produceState<app.tvo.tv.data.Tmdb.PageLook?>(null, key, type) { value = app.tvo.tv.data.Tmdb.pageLook(key.replace(":", "_"), if (net) "series" else type) }
    androidx.tv.material3.Surface(onClick = { FocusMemory.remember("maker", name); onClick() },
        modifier = modifier.height(120.dp).restoreFocus("maker", name).onFocusChanged { if (it.isFocused) onFocus(look?.image) },
        shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(shape), scale = androidx.tv.material3.ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
        colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(containerColor = Color(0xFF1B1E29), focusedContainerColor = Color(0xFF1B1E29), contentColor = Color.White, focusedContentColor = Color.White),
        border = androidx.tv.material3.ClickableSurfaceDefaults.border(
            border = androidx.tv.material3.Border(androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)), shape = shape),
            focusedBorder = androidx.tv.material3.Border(androidx.compose.foundation.BorderStroke(3.dp, Color.White), shape = shape))) {
        Box(Modifier.fillMaxSize()) {
            look?.image?.let { AsyncImage(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = 0.22f) }
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color(0xF2141B2E), 0.6f to Color(0xE6141B2E), 1f to Color(0xCC141B2E))))
            Row(Modifier.fillMaxSize().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                if (logo.isNotEmpty()) { LogoPlaque(logo, name, Modifier.width(104.dp).height(68.dp)); Spacer(Modifier.width(14.dp)) }
                Column(Modifier.weight(1f)) {
                    Text(name, fontSize = 16.sp, lineHeight = 19.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val n = look?.count ?: 0
                    Text(when { n <= 0 -> if (net) "Chaîne" else "Studio"; net || type == "series" -> "$n série${if (n > 1) "s" else ""}"; else -> "$n film${if (n > 1) "s" else ""}" },
                        Modifier.padding(top = 4.dp), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color(0xCCFFFFFF), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun DetailHeading(text: String) {
    Row(Modifier.padding(start = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(4.dp).height(20.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(50)).background(TvoColors.Blue))
        Spacer(Modifier.width(10.dp))
        Text(text, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
    }
}

/** Note avec pastille de la source (TMDB, IMDb…), lisible sur l'image de fond. */
@Composable
private fun RatingTag(src: String, bg: Color, fg: Color, value: String) {
    Row(Modifier.width(168.dp).height(44.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.10f))
        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp)).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        androidx.tv.material3.Icon(Icons.Default.Star, null, Modifier.size(18.dp), tint = Color(0xFFF5C518))
        Text(src, Modifier.width(56.dp).clip(SquircleShape(4.dp)).background(bg).padding(vertical = 2.dp), fontSize = 12.sp, fontWeight = FontWeight.Black, color = fg,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Text(value, Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = androidx.compose.ui.text.style.TextAlign.End)
    }
}

/** Dernière tuile de la rangée de casting : déplie la liste complète. */
@Composable
private fun CastAllTile(count: Int, onClick: () -> Unit) {
    androidx.tv.material3.Surface(
        onClick = onClick, modifier = Modifier.size(112.dp),
        shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(androidx.compose.foundation.shape.CircleShape),
        scale = androidx.tv.material3.ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
        border = androidx.tv.material3.ClickableSurfaceDefaults.border(focusedBorder = androidx.tv.material3.Border(
            androidx.compose.foundation.BorderStroke(3.dp, Color.White), shape = androidx.compose.foundation.shape.CircleShape)),
        colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(containerColor = TvoColors.Surface2, focusedContainerColor = TvoColors.Surface2),
    ) {
        Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            androidx.tv.material3.Icon(Icons.Default.Add, null, Modifier.size(24.dp), tint = TvoColors.Text)
            Text("Tout le casting", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TvoColors.Text, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Text("$count personnes", fontSize = 12.sp, color = TvoColors.Muted, maxLines = 1)
        }
    }
}

/** Langue d'une bande-annonce d'après son titre : VOSTFR si le titre l'indique, sinon VF. */
private val LANGS = listOf("all" to "Toutes", "vf" to "VF", "vostfr" to "VOSTFR")
private fun videoLang(name: String?): String =
    if (name != null && Regex("(?i)vostfr|sous-titr|subtitle").containsMatchIn(name)) "vostfr" else "vf"


/** Bouton « Prochainement » (ambre) à la place de « Regarder » quand le titre n'a pas encore de source. */
@Composable
private fun SoonButton(why: String, modifier: Modifier, onClick: () -> Unit) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(50)
    androidx.tv.material3.Surface(onClick = onClick, modifier = modifier.height(52.dp),
        shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(shape),
        scale = androidx.tv.material3.ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
        border = androidx.tv.material3.ClickableSurfaceDefaults.border(
            border = androidx.tv.material3.Border(androidx.compose.foundation.BorderStroke(1.5.dp, Color(0x80F59E0B)), shape = shape),
            focusedBorder = androidx.tv.material3.Border(androidx.compose.foundation.BorderStroke(3.dp, Color.White), shape = shape)),
        colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(containerColor = Color(0x38F59E0B), contentColor = Color(0xFFFBBF24),
            focusedContainerColor = Color(0xFFF59E0B), focusedContentColor = Color(0xFF111111))) {
        Row(Modifier.padding(horizontal = 26.dp).fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
            androidx.tv.material3.Icon(androidx.compose.material.icons.Icons.Default.DateRange, null, Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Column {
                Text("PROCHAINEMENT", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                Text(why.substringBefore(" · "), fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            why.substringAfter(" · ", "").takeIf { it.isNotEmpty() }?.let { c ->
                Spacer(Modifier.width(12.dp))
                Text(c.replaceFirstChar { it.uppercase() }, Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(50)).background(Color(0xFFF59E0B)).padding(horizontal = 10.dp, vertical = 3.dp),
                    fontSize = 13.sp, fontWeight = FontWeight.Black, color = Color(0xFF1A1100))
            }
        }
    }
}
