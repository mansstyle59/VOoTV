package app.tvo.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
 * - La moindre touche arrête tout : MainActivity.dispatchKeyEvent intercepte la touche AVANT la page
 *   (voir IdleTrailerState) — la page derrière ne reçoit rien, le focus reste exactement à sa place.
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
    /** Incrémenté quand OK est pressé pendant une bande-annonce : on ouvre la fiche du titre pour pouvoir le regarder. */
    var openRequests by mutableStateOf(0)
        private set
    fun requestOpen() { openRequests++ }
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
fun IdleTrailerHost(route: String?, onOpen: (MetaPreview) -> Unit = {}) {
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
    val opens = IdleTrailerState.openRequests

    fun stop() {
        IdleTrailerState.active = false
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

    // OK pendant une bande-annonce : le mode s'arrête et la fiche du titre s'ouvre (bouton Regarder dedans)
    LaunchedEffect(opens) { if (opens > 0 && IdleTrailerState.active) { val t = current?.first; stop(); if (t != null) onOpen(t) } }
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
            Column(Modifier.align(Alignment.BottomStart).padding(start = 48.dp, bottom = 40.dp)) {
                Text(cur.first.name, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text("Bande-annonce · une touche pour revenir", fontSize = 15.sp, color = Color(0xFFB9C0CF))
                // OK = ouvrir la fiche (avec « Regarder »)
                Text("▶  OK : voir la fiche et regarder", Modifier.padding(top = 12.dp).background(Color(0xFF1F7AE0), androidx.compose.foundation.shape.RoundedCornerShape(10.dp)).padding(horizontal = 16.dp, vertical = 9.dp),
                    fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            }
        }
    }
}
