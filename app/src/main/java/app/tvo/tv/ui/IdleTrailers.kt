package app.tvo.tv.ui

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
 *   de nouveautés de l'année, sorties en VOD et disponibles tout de suite en VF (voir FreshReleases). Rien de prêt = rien ne démarre.
 *   À Noël s'ajoutent les films de Noël récents ; à Halloween, les films d'Halloween en affiche seulement.
 * - Recherche de bande-annonce : Tmdb.trailerFamilyFr — français uniquement et tout public (pas d'horreur, thriller, crime, guerre ; classification FR -10 maximum).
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

private const val IDLE_MS = 180_000L
/** Durée d'une affiche seule (Halloween). */
private const val POSTER_MS = 15_000L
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
    val tried = remember { linkedSetOf<String>() }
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

    /** Une nouveauté prête à regarder en VF, au hasard, pas encore passée ; une fois toutes vues, on recommence. Faux si rien à montrer. */
    fun playNext(): Boolean {
        val all = FreshReleases.ready()
        var pool = all.filter { it.item.id !in tried }
        if (pool.isEmpty()) { val last = tried.lastOrNull(); tried.clear(); pool = all.filter { all.size == 1 || it.item.id != last } }
        val r = pool.randomOrNull() ?: return false
        tried.add(r.item.id)
        current = r; showing++
        return true
    }

    // Bouton validé à la télécommande
    LaunchedEffect(actions) {
        if (actions == 0 || !IdleTrailerState.active) return@LaunchedEffect
        val t = current?.item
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
    // Changement de profil : le réservoir repart de zéro (add-ons et réglages peuvent changer)
    LaunchedEffect(profile?.id) { FreshReleases.clear() }

    // Enchaînement : au démarrage du mode et à la fin de chaque bande-annonce
    LaunchedEffect(chainTick) {
        if (chainTick == 0 || !IdleTrailerState.active) return@LaunchedEffect
        current = null
        val ok = playNext()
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
            // Rien de prêt : la page reste affichée, jamais un vieux titre ou un film sans VF à la place
            if (FreshReleases.ready().isEmpty()) continue
            tried.clear()
            IdleTrailerState.active = true
            chainTick++
        }
    }

    // Vérification des nouveautés en arrière-plan, seulement quand personne ne touche la télécommande
    LaunchedEffect(enabled, kids, routeOk, profile?.id, foreground, manualVideo) {
        if (!enabled || kids || !routeOk || profile == null || !foreground || manualVideo) return@LaunchedEffect
        fun calm() = android.os.SystemClock.uptimeMillis() - TvoKeys.last >= PREPARE_MS || IdleTrailerState.active
        while (true) {
            delay(5_000)
            if (!calm() || !app.tvo.tv.data.Tmdb.enabled) continue
            runCatching { FreshReleases.prepare(go = ::calm) }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
            // Assez de titres, ou tour terminé : on laisse les add-ons tranquilles un moment
            if (calm()) delay(if (FreshReleases.ready().size >= 12) 30 * 60_000L else 3 * 60_000L)
        }
    }

    val cur = current
    if (active && cur != null) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            // Plein écran, sans boucle : à la fin, on enchaîne sur une autre bande-annonce au hasard
            val key = cur.trailer
            if (key != null) androidx.compose.runtime.key(showing) { TrailerView(key, Modifier.fillMaxSize(), cover = true, loop = false, onLowQuality = { chainTick++ }, onEnded = { chainTick++ }) }
            else {
                // Affiche seule : elle change toutes les 15 s, sauf pendant que les boutons sont affichés
                LaunchedEffect(showing, IdleTrailerState.menu) { if (!IdleTrailerState.menu) { delay(POSTER_MS); chainTick++ } }
                Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xFF05070C), Color(0xFF1C1230)))))
            }
            IdleTrailerPanel(cur)
            if (key == null) coil.compose.AsyncImage(cur.item.poster?.replace(Regex("(image\\.tmdb\\.org/t/p/)w\\d+/"), "$1w780/"), null,
                Modifier.align(Alignment.BottomEnd).padding(end = 72.dp, bottom = 40.dp).height(400.dp).aspectRatio(2f / 3f).clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp)),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        }
    }
}

/** Titre du film et boutons, posés sur la bande-annonce. */
@Composable
internal fun IdleTrailerPanel(r: FreshReleases.Ready) {
    val m = r.item
    val poster = r.trailer == null
    val menu = IdleTrailerState.menu
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color(if (menu) 0xF205070C else 0xB305070C))))
        TopClock(Modifier.align(Alignment.TopEnd).padding(top = 28.dp, end = 48.dp))
        Column(Modifier.align(Alignment.BottomStart).padding(start = 48.dp, end = 48.dp, bottom = 40.dp)) {
            Text(when (r.event) { "christmas" -> "FILM DE NOËL"; "halloween" -> "HALLOWEEN"; else -> "NOUVEAUTÉ" } + "  •  DISPONIBLE EN VF", Modifier.padding(bottom = 4.dp), fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, color = TvoColors.Cyan)
            Text(m.name, fontSize = if (menu) 34.sp else 24.sp, lineHeight = if (menu) 38.sp else 28.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1)
            val facts = listOfNotNull(if (m.type == "series") "Série" else "Film", m.releaseInfo?.takeIf { it.isNotBlank() }, m.genres.take(2).joinToString(", ") { genreLabel(it) }.ifEmpty { null },
                m.imdbRating?.takeIf { it.isNotBlank() }?.let { "★ $it" }).joinToString("  ·  ")
            Text(facts, Modifier.padding(top = 4.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.88f), maxLines = 1)
            if (!menu) Text("Il te plaît ? Appuie sur OK", Modifier.padding(top = 10.dp), fontSize = 15.sp, color = Color.White.copy(alpha = 0.8f))
            else {
                if (!m.description.isNullOrBlank()) Text(m.description, Modifier.padding(top = 8.dp).widthIn(max = 560.dp), fontSize = 14.sp, lineHeight = 20.sp, color = Color.White.copy(alpha = 0.8f), maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IdleTrailerState.labels.forEachIndexed { i, name ->
                        val l = if (i == 2 && poster) "Film suivant" else name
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
