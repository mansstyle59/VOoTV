package app.tvo.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
 *   choisies au hasard parmi les titres déjà chargés à l'écran (TrailerPool), sinon parmi les tendances TMDB.
 * - Recherche de bande-annonce : Tmdb.trailerFamilyFr — français uniquement et tout public (pas d'horreur, thriller, crime, guerre ; classification FR -10 maximum).
 *   Un titre sans bande-annonce est sauté ; jamais d'écran noir bloqué : après 6 échecs, le mode s'arrête
 *   et réessaie au plus tôt 1 minute plus tard.
 * - Une touche n'arrête plus la bande-annonce : elle affiche les boutons Regarder, Voir la fiche, Suivante et Quitter.
 *   Retour quitte. MainActivity.dispatchKeyEvent intercepte les touches AVANT la page (voir IdleTrailerState) :
 *   la page derrière ne reçoit rien, le focus reste exactement à sa place.
 * - Jamais pendant une lecture : le lecteur est une autre activité, MainActivity passe en arrière-plan
 *   (IdleTrailerState.foreground = false) et le mode ne démarre pas / s'arrête.
 * - Jamais en profil enfant, ni sur les écrans profils / code / démarrage (routes non autorisées).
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
    var touched by mutableStateOf(0L)
    /** Bouton validé : le numéro de l'action et un compteur pour la déclencher. */
    var actions by mutableStateOf(0)
        private set
    val labels = listOf("Regarder", "Voir la fiche", "Bande-annonce suivante", "Quitter")
    /** Une touche de la télécommande pendant une bande-annonce. Faux = touche laissée à la télé (volume, muet…). */
    fun onKey(code: Int, down: Boolean): Boolean {
        when (code) {
            android.view.KeyEvent.KEYCODE_VOLUME_UP, android.view.KeyEvent.KEYCODE_VOLUME_DOWN, android.view.KeyEvent.KEYCODE_VOLUME_MUTE, android.view.KeyEvent.KEYCODE_MUTE -> return false
        }
        if (!down) return true
        touched = android.os.SystemClock.uptimeMillis()
        when (code) {
            android.view.KeyEvent.KEYCODE_BACK, android.view.KeyEvent.KEYCODE_ESCAPE, android.view.KeyEvent.KEYCODE_MEDIA_STOP -> requestStop()
            android.view.KeyEvent.KEYCODE_DPAD_LEFT -> if (menu) choice = (choice - 1).coerceAtLeast(0) else menu = true
            android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> if (menu) choice = (choice + 1).coerceAtMost(labels.lastIndex) else menu = true
            android.view.KeyEvent.KEYCODE_DPAD_CENTER, android.view.KeyEvent.KEYCODE_ENTER, android.view.KeyEvent.KEYCODE_NUMPAD_ENTER, android.view.KeyEvent.KEYCODE_BUTTON_A,
            android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, android.view.KeyEvent.KEYCODE_MEDIA_PLAY -> if (menu) actions++ else menu = true
            else -> menu = true
        }
        return true
    }
}

/** Titres déjà chargés par les écrans (rangées de l'accueil, fiche, genres) : le réservoir du mode. */
object TrailerPool {
    private val items = LinkedHashMap<String, MetaPreview>()
    @Synchronized fun add(list: Collection<MetaPreview>) {
        for (m in list) items[m.type + "|" + m.id] = m
        while (items.size > 150) items.remove(items.keys.first())
    }
    @Synchronized fun snapshot(): List<MetaPreview> = items.values.toList()
    @Synchronized fun clear() { items.clear() }
}

private const val IDLE_MS = 180_000L

@Composable
fun IdleTrailerHost(route: String?, onOpen: (MetaPreview) -> Unit = {}, onWatch: (MetaPreview) -> Unit = {}) {
    val store = Tvo.store
    val enabled by store.idleTrailers.collectAsState()
    val profile by store.currentProfile.collectAsState()
    val kids = profile?.kids == true
    val foreground = IdleTrailerState.foreground
    val routeOk = route != null && (route == "home" || route.startsWith("detail/") || route.startsWith("genre/") || route.startsWith("person/"))
    var current by remember { mutableStateOf<Pair<MetaPreview, String>?>(null) } // titre + clé YouTube
    var chainTick by remember { mutableStateOf(0) } // incrémenté pour demander la bande-annonce suivante
    var snoozeUntil by remember { mutableStateOf(0L) }
    val tried = remember { mutableSetOf<String>() }
    val active = IdleTrailerState.active
    val stops = IdleTrailerState.stopRequests
    val actions = IdleTrailerState.actions

    fun stop() {
        IdleTrailerState.active = false; IdleTrailerState.menu = false; IdleTrailerState.choice = 0
        current = null
        tried.clear()
        // Le compteur repart de zéro : il faudra de nouveau 3 minutes calmes pour relancer le mode
        TvoKeys.last = android.os.SystemClock.uptimeMillis()
    }

    /** Choisit un titre au hasard pas encore essayé et démarre sa bande-annonce. Faux si rien à montrer. */
    suspend fun playNext(): Boolean {
        var pool = TrailerPool.snapshot().filter { (it.type + "|" + it.id) !in tried }
        if (pool.size < 3) {
            // Réservoir presque vide (ex. fiche ouverte directement) : on complète avec les tendances
            val extra = runCatching { app.tvo.tv.data.Tmdb.trending("movie") + app.tvo.tv.data.Tmdb.trending("series") }.getOrDefault(emptyList())
            TrailerPool.add(extra)
            pool = TrailerPool.snapshot().filter { (it.type + "|" + it.id) !in tried }
        }
        var attempts = 0
        // Plutôt des films (2 films pour 1 série), tirés au hasard
        val movies = pool.filter { it.type == "movie" }.shuffled(); val shows = pool.filter { it.type != "movie" }.shuffled()
        val ordered = buildList { var i = 0; var j = 0; while (i < movies.size || j < shows.size) { repeat(2) { if (i < movies.size) add(movies[i++]) }; if (j < shows.size) add(shows[j++]) } }
        for (m in ordered) {
            if (attempts >= 14) break
            tried.add(m.type + "|" + m.id); attempts++
            // Tout public et en français seulement (des enfants passent devant la télé)
            val key = runCatching { app.tvo.tv.data.Tmdb.trailerFamilyFr(m.type, m.id) }.getOrNull() ?: continue
            current = m to key
            return true
        }
        return false
    }

    // Bouton validé à la télécommande
    LaunchedEffect(actions) {
        if (actions == 0 || !IdleTrailerState.active) return@LaunchedEffect
        val t = current?.first
        when (IdleTrailerState.choice) {
            0 -> { stop(); if (t != null) onWatch(t) }
            1 -> { stop(); if (t != null) onOpen(t) }
            2 -> { IdleTrailerState.menu = false; IdleTrailerState.choice = 0; chainTick++ }
            else -> stop()
        }
    }
    // Sans nouvelle touche pendant 10 s, les boutons se cachent et la bande-annonce continue
    LaunchedEffect(IdleTrailerState.menu, IdleTrailerState.touched) { if (IdleTrailerState.menu) { delay(10_000); IdleTrailerState.menu = false; IdleTrailerState.choice = 0 } }
    // Arrêt demandé par une touche (MainActivity intercepte et consomme la touche)
    LaunchedEffect(stops) { if (stops > 0 && IdleTrailerState.active) stop() }
    // Arrêt si le contexte change pendant le mode : autre page, profil enfant, appli en arrière-plan, réglage coupé
    LaunchedEffect(route, kids, profile?.id, foreground, enabled) {
        if (IdleTrailerState.active && (!routeOk || kids || profile == null || !foreground || !enabled)) stop()
    }
    val manualVideo = IdleTrailerState.manualVideo
    // Changement de profil : le réservoir ne mélange pas les titres d'un autre profil (enfant notamment)
    LaunchedEffect(profile?.id) { TrailerPool.clear() }

    // Enchaînement : au démarrage du mode et à la fin de chaque bande-annonce
    LaunchedEffect(chainTick) {
        if (chainTick == 0 || !IdleTrailerState.active) return@LaunchedEffect
        current = null
        val ok = runCatching { playNext() }.getOrDefault(false)
        if (!ok && IdleTrailerState.active) { stop(); snoozeUntil = android.os.SystemClock.uptimeMillis() + 60_000 }
    }

    // Surveillance de l'inactivité
    LaunchedEffect(enabled, kids, routeOk, profile?.id, foreground, manualVideo) {
        if (!enabled || kids || !routeOk || profile == null || !foreground || manualVideo) return@LaunchedEffect
        while (true) {
            delay(4_000)
            if (IdleTrailerState.active) continue
            if (IdleTrailerState.manualVideo) { TvoKeys.last = android.os.SystemClock.uptimeMillis(); continue }
            val now = android.os.SystemClock.uptimeMillis()
            if (now < snoozeUntil) continue
            if (now - TvoKeys.last < IDLE_MS) continue
            if (!app.tvo.tv.data.Tmdb.enabled) { snoozeUntil = now + 60_000; continue }
            tried.clear()
            IdleTrailerState.active = true
            chainTick++
        }
    }

    val cur = current
    if (active && cur != null) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            // Plein écran, sans boucle : à la fin, on enchaîne sur une autre bande-annonce au hasard
            TrailerView(cur.second, Modifier.fillMaxSize(), cover = true, loop = false, onEnded = { chainTick++ })
            IdleTrailerPanel(cur.first)
        }
    }
}

/** Titre du film et boutons, posés sur la bande-annonce. */
@Composable
internal fun IdleTrailerPanel(m: MetaPreview) {
    val menu = IdleTrailerState.menu
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color(if (menu) 0xF205070C else 0xB305070C))))
        TopClock(Modifier.align(Alignment.TopEnd).padding(top = 28.dp, end = 48.dp))
        Column(Modifier.align(Alignment.BottomStart).padding(start = 48.dp, end = 48.dp, bottom = 40.dp)) {
            Text(m.name, fontSize = if (menu) 34.sp else 24.sp, lineHeight = if (menu) 38.sp else 28.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1)
            val facts = listOfNotNull(if (m.type == "series") "Série" else "Film", m.releaseInfo?.takeIf { it.isNotBlank() }, m.genres.take(2).joinToString(", ") { genreLabel(it) }.ifEmpty { null },
                m.imdbRating?.takeIf { it.isNotBlank() }?.let { "★ $it" }).joinToString("  ·  ")
            Text(facts, Modifier.padding(top = 4.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.88f), maxLines = 1)
            if (!menu) Text("Il te plaît ? Appuie sur OK", Modifier.padding(top = 10.dp), fontSize = 15.sp, color = Color.White.copy(alpha = 0.8f))
            else {
                if (!m.description.isNullOrBlank()) Text(m.description, Modifier.padding(top = 8.dp).widthIn(max = 560.dp), fontSize = 14.sp, lineHeight = 20.sp, color = Color.White.copy(alpha = 0.8f), maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IdleTrailerState.labels.forEachIndexed { i, l ->
                        val on = i == IdleTrailerState.choice
                        Row(Modifier.height(44.dp).background(if (on) Color.White else if (i == 0) TvoColors.Blue else Color.White.copy(alpha = 0.18f), androidx.compose.foundation.shape.RoundedCornerShape(50)).padding(horizontal = 22.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            if (i == 0) androidx.tv.material3.Icon(androidx.compose.material.icons.Icons.Default.PlayArrow, null, Modifier.padding(end = 8.dp), tint = if (on) Color.Black else Color.White)
                            Text(l, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold, color = if (on) Color.Black else Color.White, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
