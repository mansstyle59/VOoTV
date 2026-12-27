package app.tvo.tv.ui

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import app.tvo.tv.Tvo
import app.tvo.tv.TvoKeys
import app.tvo.tv.data.MetaPreview
import kotlinx.coroutines.delay

/**
 * Bandes-annonces automatiques après inactivité (demande de Denis).
 *
 * Principe :
 * - Après 180 s sans touche de télécommande (TvoKeys.last, mis à jour dans MainActivity.dispatchKeyEvent),
 *   sur les pages de navigation seulement (accueil et ses sections — catalogues, Ma liste, recherche —,
 *   fiche film/série, page de genre, page acteur), TVO enchaîne en plein écran des bandes-annonces
 *   en faisant tourner les catégories : au cinéma, tendances du jour, tendances de la semaine (top 10), nouveautés (voir FreshReleases). Rien de prêt = rien ne démarre.
 *   À Noël s'ajoutent les films de Noël récents ; à Halloween, les films d'Halloween en affiche seulement.
 * - Pas de répétition : les titres déjà passés sont gardés en mémoire par profil (Store.idlePlayed), même après un arrêt de l'appli.
 *   Un titre ne revient que lorsque tous les autres sont passés, en commençant par le plus ancien.
 * - Film seulement au cinéma : pastille « Au cinéma » et « Pas encore disponible » à la place du bouton Regarder, impossible à choisir.
 * - Recherche de bande-annonce : Tmdb.trailerFamilyFr — français uniquement et tout public (voir FamilySafe).
 * - L'affiche du film couvre l'écran pendant que la vidéo charge (jamais d'écran noir). Une vidéo refusée ou trop lente est passée.
 * - Titre et aide affichés 8 s, puis l'image reste seule avec l'heure ; toute touche les fait revenir.
 * - Flèche droite ou bas : titre suivant ; gauche ou haut : titre précédent. OK affiche les boutons Regarder, Voir la fiche,
 *   Ma liste et Quitter (gauche et droite choisissent alors le bouton). Retour quitte toujours. MainActivity.dispatchKeyEvent intercepte les touches AVANT la page (voir IdleTrailerState) :
 *   la page derrière ne reçoit rien, le focus reste exactement à sa place.
 * - Jamais pendant une lecture : le lecteur est une autre activité, MainActivity passe en arrière-plan
 *   (IdleTrailerState.foreground = false) et le mode ne démarre pas / s'arrête.
 * - Profil enfant : seulement des films et dessins animés pour enfants. Autres profils : rien qui fait peur ni pour adultes non plus (FamilySafe).
 * - Jamais sur les écrans profils / code / démarrage (routes non autorisées).
 * - Réglage dans Réglages › Apparence : « Bandes-annonces automatiques », activé par défaut.
 */

/** État partagé du mode, lu par MainActivity pour intercepter la touche qui arrête tout. */
object IdleTrailerState {
    var active by mutableStateOf(false)
    /** L'appli est au premier plan (faux quand le lecteur ou une autre appli est devant). */
    var foreground by mutableStateOf(true)
    /** Une vidéo lancée à la main est en cours dans la page (bande-annonce de la fiche) : le mode ne démarre pas. */
    var manualVideo by mutableStateOf(false)
    /** Incrémenté par MainActivity quand une touche doit arrêter le mode. */
    var stopRequests by mutableStateOf(0)
        private set
    fun requestStop() { stopRequests++ }
    /** Boutons affichés, bouton choisi, et moment de la dernière touche (les boutons se cachent après 10 s). */
    var menu by mutableStateOf(false)
    var choice by mutableStateOf(0)
    /** Film seulement au cinéma : le premier bouton (Regarder) ne peut pas être choisi. */
    var locked by mutableStateOf(false)
    private val first get() = if (locked) 1 else 0
    fun closeMenu() { menu = false; choice = first }
    /** Nouveau titre à l'écran : le bouton choisi reste possible. */
    fun showing(locked: Boolean) { this.locked = locked; choice = if (menu) choice.coerceAtLeast(first) else first }
    var touched by mutableStateOf(0L)
    /** Bouton validé : le numéro de l'action et un compteur pour la déclencher. */
    var actions by mutableStateOf(0)
        private set
    /** Changement de titre demandé aux flèches : sens (1 suivant, -1 précédent) et compteur pour le déclencher. */
    var direction = 1
        private set
    var moves by mutableStateOf(0)
        private set
    private fun move(d: Int) { direction = d; moves++ }
    val labels = listOf("Regarder", "Voir la fiche", "Ma liste", "Quitter")
    /** Une touche de la télécommande pendant une bande-annonce. Faux = touche laissée à la télé (volume, muet…). */
    fun onKey(code: Int, down: Boolean): Boolean {
        when (code) {
            android.view.KeyEvent.KEYCODE_VOLUME_UP, android.view.KeyEvent.KEYCODE_VOLUME_DOWN, android.view.KeyEvent.KEYCODE_VOLUME_MUTE, android.view.KeyEvent.KEYCODE_MUTE -> return false
        }
        if (!down) return true
        touched = android.os.SystemClock.uptimeMillis()
        when (code) {
            android.view.KeyEvent.KEYCODE_BACK, android.view.KeyEvent.KEYCODE_ESCAPE, android.view.KeyEvent.KEYCODE_MEDIA_STOP -> requestStop()
            android.view.KeyEvent.KEYCODE_DPAD_LEFT -> if (menu) choice = (choice - 1).coerceAtLeast(first) else move(-1)
            android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> if (menu) choice = (choice + 1).coerceAtMost(labels.lastIndex) else move(1)
            android.view.KeyEvent.KEYCODE_DPAD_DOWN, android.view.KeyEvent.KEYCODE_CHANNEL_DOWN, android.view.KeyEvent.KEYCODE_MEDIA_NEXT -> move(1)
            android.view.KeyEvent.KEYCODE_DPAD_UP, android.view.KeyEvent.KEYCODE_CHANNEL_UP, android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS -> move(-1)
            android.view.KeyEvent.KEYCODE_DPAD_CENTER, android.view.KeyEvent.KEYCODE_ENTER, android.view.KeyEvent.KEYCODE_NUMPAD_ENTER, android.view.KeyEvent.KEYCODE_BUTTON_A,
            android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, android.view.KeyEvent.KEYCODE_MEDIA_PLAY -> if (menu) actions++ else menu = true
            else -> menu = true
        }
        return true
    }
}

/** Titres déjà passés pendant cette veille, pour revenir en arrière avec la flèche gauche. */
internal class ShownList<T> {
    private val list = ArrayList<T>()
    private var at = -1
    fun clear() { list.clear(); at = -1 }
    fun previous(): T? = if (at > 0) list[--at] else null
    /** Le titre suivant déjà vu si on était revenu en arrière, sinon un nouveau. */
    fun next(fresh: () -> T?): T? = if (at < list.lastIndex) list[++at] else fresh()?.also { list.add(it); at = list.lastIndex }
}

private const val IDLE_MS = 180_000L
/** Durée d'une affiche seule (Halloween). */
private const val POSTER_MS = 15_000L
/** Temps d'affichage du titre et de l'aide avant de laisser l'image seule. */
private const val INFO_MS = 8_000L
/** Vidéo toujours pas lancée après ce délai (bloquée, connexion trop lente) : on passe à la suivante. */
private const val STUCK_MS = 20_000L
/** Une minute sans touche : on commence à vérifier les nouveautés, pour qu'elles soient prêtes à 3 minutes. */
private const val PREPARE_MS = 60_000L

@Composable
fun IdleTrailerHost(route: String?, onOpen: (MetaPreview) -> Unit = {}, onWatch: (MetaPreview) -> Unit = {}) {
    val store = Tvo.store
    val enabled by store.idleTrailers.collectAsState()
    val profile by store.currentProfile.collectAsState()
    val kids = profile?.kids == true
    val foreground = IdleTrailerState.foreground
    val routeOk = route != null && (route == "home" || route.startsWith("detail/") || route.startsWith("genre/") || route.startsWith("person/"))
    var current by remember { mutableStateOf<FreshReleases.Ready?>(null) }
    var showing by remember { mutableStateOf(0) } // numéro du titre affiché : relance la vidéo même si c'est le même titre
    var chainTick by remember { mutableStateOf(0) } // incrémenté pour demander la bande-annonce suivante
    var snoozeUntil by remember { mutableStateOf(0L) }
    var lastCat by remember { mutableStateOf<app.tvo.tv.data.IdleCat?>(null) } // la rotation reprend où elle s'était arrêtée
    val shown = remember { ShownList<FreshReleases.Ready>() }
    var note by remember { mutableStateOf<String?>(null) } // petit message quand il n'y a rien d'autre à montrer
    val active = IdleTrailerState.active
    val stops = IdleTrailerState.stopRequests
    val actions = IdleTrailerState.actions

    fun stop() {
        IdleTrailerState.active = false; IdleTrailerState.closeMenu()
        current = null; note = null
        shown.clear()
        // Le compteur repart de zéro : il faudra de nouveau 3 minutes calmes pour relancer le mode
        TvoKeys.last = android.os.SystemClock.uptimeMillis()
    }

    /** Un titre prêt et pas encore passé, dans la catégorie suivante ; une fois tous vus, le plus anciennement passé. Nul si rien à montrer. */
    fun fresh(): FreshReleases.Ready? {
        val r = app.tvo.tv.data.IdleMix.pick(FreshReleases.ready(), store.idlePlayed(), lastCat, { it.item.id }, { it.cat }) ?: return null
        lastCat = r.cat
        store.addIdlePlayed(r.item.id)
        android.util.Log.i("VEILLE", "PASSE ${r.cat} ${r.item.name} verrou=${r.locked}")
        return r
    }
    fun show(r: FreshReleases.Ready) { IdleTrailerState.showing(r.locked); current = r; note = null; showing++ }

    // Flèches : titre suivant ou précédent
    LaunchedEffect(IdleTrailerState.moves) {
        if (IdleTrailerState.moves == 0 || !IdleTrailerState.active) return@LaunchedEffect
        val r = if (IdleTrailerState.direction < 0) shown.previous() else shown.next(::fresh)
        if (r != null && r !== current) show(r)
        else { note = if (IdleTrailerState.direction < 0) "C'est la première bande-annonce" else "TVO cherche d'autres films, réessaie dans un instant"; delay(3_000); note = null }
    }
    // Bouton validé à la télécommande
    LaunchedEffect(actions) {
        if (actions == 0 || !IdleTrailerState.active) return@LaunchedEffect
        val t = current?.item
        android.util.Log.i("VEILLE", "ACTION ${IdleTrailerState.choice} ${IdleTrailerState.labels[IdleTrailerState.choice]} sur ${t?.name} verrou=${current?.locked}")
        if (IdleTrailerState.choice == 0 && current?.locked != false) return@LaunchedEffect // rien à lire
        when (IdleTrailerState.choice) {
            0 -> { stop(); if (t != null) onWatch(t) }
            1 -> { stop(); if (t != null) onOpen(t) }
            2 -> if (t != null) store.toggleLibrary(app.tvo.tv.data.LibraryItem(t.id, t.type, t.name, t.poster, t.background))
            else -> stop()
        }
    }
    // Sans nouvelle touche pendant 10 s, les boutons se cachent et la bande-annonce continue
    LaunchedEffect(IdleTrailerState.menu, IdleTrailerState.touched) { if (IdleTrailerState.menu) { delay(10_000); IdleTrailerState.closeMenu() } }
    // Arrêt demandé par une touche (MainActivity intercepte et consomme la touche)
    LaunchedEffect(stops) { if (stops > 0 && IdleTrailerState.active) stop() }
    // Arrêt si le contexte change pendant le mode : autre page, profil enfant, appli en arrière-plan, réglage coupé
    LaunchedEffect(route, kids, profile?.id, foreground, enabled) {
        if (IdleTrailerState.active && (!routeOk || profile == null || !foreground || !enabled)) stop()
    }
    val manualVideo = IdleTrailerState.manualVideo
    // Changement de profil : le réservoir repart de zéro (add-ons et réglages peuvent changer)
    LaunchedEffect(profile?.id) { FreshReleases.clear(); if (IdleTrailerState.active) stop() }

    // Enchaînement : au démarrage du mode et à la fin de chaque bande-annonce
    LaunchedEffect(chainTick) {
        if (chainTick == 0 || !IdleTrailerState.active) return@LaunchedEffect
        current = null
        val r = shown.next(::fresh)
        if (r != null) show(r) else if (IdleTrailerState.active) { stop(); snoozeUntil = android.os.SystemClock.uptimeMillis() + 60_000 }
    }

    // Surveillance de l'inactivité
    LaunchedEffect(enabled, kids, routeOk, profile?.id, foreground, manualVideo) {
        if (!enabled || !routeOk || profile == null || !foreground || manualVideo) return@LaunchedEffect
        while (true) {
            delay(4_000)
            if (IdleTrailerState.active) continue
            if (IdleTrailerState.manualVideo) { TvoKeys.last = android.os.SystemClock.uptimeMillis(); continue }
            val now = android.os.SystemClock.uptimeMillis()
            if (now < snoozeUntil) continue
            if (now - TvoKeys.last < IDLE_MS) continue
            if (!app.tvo.tv.data.Tmdb.enabled) { snoozeUntil = now + 60_000; continue }
            // Rien de prêt : la page reste affichée, jamais un vieux titre ou un film sans VF à la place
            if (FreshReleases.ready().isEmpty()) continue
            IdleTrailerState.active = true
            chainTick++
        }
    }

    // Vérification des nouveautés en arrière-plan, seulement quand personne ne touche la télécommande
    LaunchedEffect(enabled, kids, routeOk, profile?.id, foreground, manualVideo) {
        if (!enabled || !routeOk || profile == null || !foreground || manualVideo) return@LaunchedEffect
        fun calm() = android.os.SystemClock.uptimeMillis() - TvoKeys.last >= PREPARE_MS || IdleTrailerState.active
        while (true) {
            delay(5_000)
            if (!calm() || !app.tvo.tv.data.Tmdb.enabled) continue
            runCatching { FreshReleases.prepare(kidsOnly = kids, go = ::calm) }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
            // Stock fait, ou tour terminé : pause, puis on remplace les titres passés entre-temps (rien n'est redemandé si le stock est plein)
            if (calm()) delay(3 * 60_000L)
        }
    }

    val cur = current
    if (active && cur != null) {
        // Retour quitte aussi sur les télés où il n'arrive pas comme une touche ordinaire
        androidx.activity.compose.BackHandler { stop() }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            // Plein écran, sans boucle : à la fin, on enchaîne sur une autre bande-annonce au hasard
            val key = cur.trailer
            var playing by remember(showing) { mutableStateOf(false) }
            if (key != null) androidx.compose.runtime.key(showing) {
                // Un court instant avant de charger la vidéo : en appuyant plusieurs fois de suite, seule la dernière est chargée
                var load by remember { mutableStateOf(false) }
                var refused by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { delay(400); load = true }
                if (load) TrailerView(key, Modifier.fillMaxSize(), cover = true, loop = false, onPlaying = { playing = true }, onLowQuality = { chainTick++ }, onEnded = { if (playing) chainTick++ else refused = true })
                // Refusée par YouTube : l'affiche reste quelques secondes, puis titre suivant (pas de défilé trop rapide)
                LaunchedEffect(playing, refused) { if (!playing) { delay(if (refused) 4_000 else STUCK_MS); chainTick++ } }
                IdleBackdrop(cur.item, playing)
            }
            else {
                // Affiche seule : elle change toutes les 15 s, sauf pendant que les boutons sont affichés
                LaunchedEffect(showing, IdleTrailerState.menu) { if (!IdleTrailerState.menu) { delay(POSTER_MS); chainTick++ } }
                Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xFF05070C), Color(0xFF1C1230)))))
            }
            // Titre et aide : 8 s après le début de la vidéo ou la dernière touche, puis l'image reste seule
            var info by remember { mutableStateOf(true) }
            LaunchedEffect(showing, playing, IdleTrailerState.touched, IdleTrailerState.menu, note) {
                info = true
                if (playing && !IdleTrailerState.menu && note == null) { delay(INFO_MS); info = false }
            }
            val inList = store.library.collectAsState().value.any { it.id == cur.item.id }
            IdleTrailerPanel(cur, note, info, inList)
            if (key == null) coil.compose.AsyncImage(cur.item.poster?.replace(Regex("(image\\.tmdb\\.org/t/p/)w\\d+/"), "$1w780/"), null,
                Modifier.align(Alignment.BottomEnd).padding(end = 72.dp, bottom = 40.dp).height(400.dp).aspectRatio(2f / 3f).clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp)),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        }
    }
}

/** Image du film par-dessus la vidéo, le temps qu'elle démarre : zoom très lent, puis fondu (qui cache aussi le bandeau YouTube du début). */
@Composable
internal fun IdleBackdrop(m: MetaPreview, playing: Boolean) {
    val veil by animateFloatAsState(if (playing) 0f else 1f, tween(900, delayMillis = if (playing) 1_300 else 0), label = "affiche")
    val zoom = remember { Animatable(1f) }
    LaunchedEffect(Unit) { zoom.animateTo(1.07f, tween(STUCK_MS.toInt(), easing = LinearEasing)) }
    if (veil > 0f) Box(Modifier.fillMaxSize().graphicsLayer { alpha = veil }.background(Color(0xFF05070C))) {
        coil.compose.AsyncImage(heroImage(m.background ?: m.poster), null, Modifier.fillMaxSize().graphicsLayer { scaleX = zoom.value; scaleY = zoom.value }, contentScale = androidx.compose.ui.layout.ContentScale.Crop)
    }
}

/** Titre du film, aide et boutons, posés sur la bande-annonce. [info] faux : l'image reste seule, avec l'heure. */
@Composable
internal fun IdleTrailerPanel(r: FreshReleases.Ready, note: String? = null, info: Boolean = true, inList: Boolean = false) {
    val m = r.item
    val menu = IdleTrailerState.menu
    val seen by animateFloatAsState(if (info || menu) 1f else 0f, tween(if (info || menu) 220 else 700), label = "infos")
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = seen }.background(Brush.verticalGradient(0.42f to Color.Transparent, 1f to Color(if (menu) 0xF505070C else 0xD905070C))))
        // L'heure reste, sur un léger voile pour se lire aussi sur une image claire
        Box(Modifier.align(Alignment.TopEnd).size(width = 380.dp, height = 170.dp).background(Brush.radialGradient(listOf(Color(0x8C000000), Color.Transparent), center = androidx.compose.ui.geometry.Offset(Float.POSITIVE_INFINITY, 0f))))
        TopClock(Modifier.align(Alignment.TopEnd).padding(top = 28.dp, end = 48.dp))
        Column(Modifier.align(Alignment.BottomStart).graphicsLayer { alpha = seen; translationY = (1f - seen) * 20f }.padding(start = 48.dp, end = if (r.trailer == null) 380.dp else 48.dp, bottom = 38.dp)) {
            if (r.locked) Row(Modifier.padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Au cinéma", Modifier.background(TvoColors.Cyan, RoundedCornerShape(7.dp)).padding(horizontal = 10.dp, vertical = 3.dp), fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                Text("Pas encore disponible", Modifier.padding(start = 10.dp), fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
            else Text(idleLabel(r) + "  ·  Disponible en VF", fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold, color = TvoColors.Cyan)
            Text(m.name, Modifier.padding(top = 2.dp), fontSize = if (m.name.length > 30) 30.sp else 40.sp, lineHeight = 46.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val facts = listOfNotNull(if (m.type == "series") "Série" else "Film", m.genres.take(3).joinToString(", ") { genreLabel(it) }.ifEmpty { null }, m.releaseInfo?.takeIf { it.isNotBlank() },
                m.imdbRating?.takeIf { it.isNotBlank() }?.let { "★ $it" }).joinToString("  ·  ")
            Text(facts, Modifier.padding(top = 2.dp), fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.92f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (menu) {
                if (!m.description.isNullOrBlank()) Text(m.description, Modifier.padding(top = 8.dp).widthIn(max = 620.dp), fontSize = 15.sp, lineHeight = 21.sp, color = Color.White.copy(alpha = 0.85f), maxLines = 3, overflow = TextOverflow.Ellipsis)
                Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IdleTrailerState.labels.forEachIndexed { i, name ->
                        // Film seulement au cinéma : une mention, pas un bouton (les flèches passent à côté)
                        if (i == 0 && r.locked) {
                            Box(Modifier.height(46.dp).padding(end = 10.dp), contentAlignment = Alignment.Center) {
                                Text("Pas encore disponible", fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.7f), maxLines = 1)
                            }
                        } else {
                            val on = i == IdleTrailerState.choice
                            val icon = when (i) { 0 -> Icons.Default.PlayArrow; 2 -> if (inList) Icons.Default.Check else Icons.Default.Add; else -> null }
                            Row(Modifier.height(46.dp).background(if (on) Color.White else Color.White.copy(alpha = 0.2f), RoundedCornerShape(50)).padding(horizontal = 22.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                if (icon != null) androidx.tv.material3.Icon(icon, null, Modifier.padding(end = 8.dp).size(20.dp), tint = if (on) Color.Black else Color.White)
                                Text(if (i == 2 && inList) "Dans ma liste" else name, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold, color = if (on) Color.Black else Color.White, maxLines = 1)
                            }
                        }
                    }
                }
            } else if (note != null) Text(note, Modifier.padding(top = 14.dp), fontSize = 16.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            else Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                KeyHint("◀ ▶", "Changer"); KeyHint("OK", "Choisir ce film"); KeyHint("Retour", "Quitter")
            }
        }
    }
}

/** D'où vient le titre affiché. */
internal fun idleLabel(r: FreshReleases.Ready): String = when {
    r.event == "christmas" -> "Film de Noël"
    r.event == "halloween" -> "Halloween"
    r.cat == app.tvo.tv.data.IdleCat.CINEMA -> "Au cinéma"
    r.cat == app.tvo.tv.data.IdleCat.TREND_DAY -> "Tendance du jour"
    r.cat == app.tvo.tv.data.IdleCat.TREND_WEEK -> if (r.rank != null) "Top 10 de la semaine  ·  N° ${r.rank}" else "Tendance de la semaine"
    else -> "Nouveauté"
}

/** Aide de la télécommande : la touche dans un cadre, puis ce qu'elle fait. */
@Composable
private fun KeyHint(key: String, what: String) = Row(verticalAlignment = Alignment.CenterVertically) {
    Text(key, Modifier.background(Color.White.copy(alpha = 0.22f), RoundedCornerShape(7.dp)).padding(horizontal = 9.dp, vertical = 3.dp), fontSize = 13.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
    Text(what, Modifier.padding(start = 8.dp), fontSize = 15.sp, lineHeight = 20.sp, color = Color.White.copy(alpha = 0.92f))
}
