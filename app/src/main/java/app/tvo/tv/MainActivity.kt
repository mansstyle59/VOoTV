package app.tvo.tv

import app.tvo.tv.ui.QuickMenu
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.layout.heightIn
import androidx.lifecycle.lifecycleScope
import android.net.Uri
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.foundation.focusable
import kotlinx.coroutines.flow.first
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import app.tvo.tv.data.Updater
import app.tvo.tv.ui.AddonAddScreen
import app.tvo.tv.ui.DetailScreen
import app.tvo.tv.ui.GenreScreen
import app.tvo.tv.ui.HomeScreen
import app.tvo.tv.ui.Nav
import app.tvo.tv.ui.ProfileEditScreen
import app.tvo.tv.ui.ProfilesScreen
import app.tvo.tv.ui.StreamsScreen
import app.tvo.tv.ui.TvoButton
import app.tvo.tv.ui.TvoColors
import app.tvo.tv.ui.TvoTheme
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Dernière touche de télécommande pressée (pour savoir si la personne a déjà bougé dans la page). */
object TvoKeys { @Volatile var last = 0L; @Volatile var pageStart = 0L; @Volatile var topClaimed = -1L }

class MainActivity : ComponentActivity() {
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        // Bande-annonce automatique en cours : les touches commandent ses boutons (Regarder, fiche, suivante, quitter)
        // et n'atteignent jamais la page derrière. Le volume reste à la télé.
        if (app.tvo.tv.ui.IdleTrailerState.active) {
            val first = event.action == android.view.KeyEvent.ACTION_DOWN && event.repeatCount == 0
            if (app.tvo.tv.ui.IdleTrailerState.onKey(event.keyCode, first)) return true
        }
        if (event.action == android.view.KeyEvent.ACTION_DOWN) TvoKeys.last = android.os.SystemClock.uptimeMillis()
        // Retour maintenu : seul le premier appui compte (sinon les répétitions enchaînent plusieurs retours, voire quittent l'appli)
        if (event.keyCode == android.view.KeyEvent.KEYCODE_BACK && event.action == android.view.KeyEvent.ACTION_DOWN && event.repeatCount > 0) return true
        return super.dispatchKeyEvent(event)
    }

    private var lastCheck = System.currentTimeMillis()
    private var leftAt = 0L
    override fun onStop() { super.onStop(); leftAt = System.currentTimeMillis(); app.tvo.tv.ui.IdleTrailerState.foreground = false }
    private var freshDay = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date())
    private var dayWatch: kotlinx.coroutines.Job? = null
    override fun onResume() {
        super.onResume()
        app.tvo.tv.ui.IdleTrailerState.foreground = true
        // Télé restée allumée sur TVO toute la nuit : au changement de jour, les catalogues se rechargent tout seuls
        if (dayWatch == null) dayWatch = lifecycleScope.launch {
            while (true) {
                kotlinx.coroutines.delay(15 * 60_000L)
                val d = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date())
                if (d != freshDay) { freshDay = d; Tvo.client.clearCaches(); Tvo.refreshEpoch.intValue++ }
            }
        }
        // Absent depuis plus d'une heure : on vide les caches et les catalogues se rechargent tout seuls (dernières nouveautés)
        // Ou si on a changé de jour (télé restée allumée sur TVO) : catalogues du jour
        val day = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date())
        if ((leftAt > 0 && System.currentTimeMillis() - leftAt > 60 * 60_000) || day != freshDay) { freshDay = day; Tvo.client.clearCaches(); Tvo.refreshEpoch.intValue++ }
        app.tvo.tv.data.Sync.syncInBackground()
        // Retour dans l'appli : nouvelle recherche de mise à jour (au plus une fois toutes les 20 minutes).
        // Pas de fenêtre en cours d'utilisation : seul le bouton « Mise à jour » de l'accueil apparaît.
        if (System.currentTimeMillis() - lastCheck > 20 * 60_000 && PendingUpdate.release.value == null) {
            lastCheck = System.currentTimeMillis()
            lifecycleScope.launch { Updater.check()?.let { PendingUpdate.found(this@MainActivity, it) } }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Tvo.init(application)
        TvoKeys.last = android.os.SystemClock.uptimeMillis() // le compteur d'inactivité démarre à l'ouverture
        val crashFile = java.io.File(filesDir, "crash.txt")
        val lastCrash = runCatching { crashFile.takeIf { it.exists() }?.readText() }.getOrNull()
        if (lastCrash != null) runCatching { crashFile.delete() }
        // Version de TEST uniquement (debug) : ouvre directement une fiche, sans connexion ni profil, pour les tests automatiques
        val testTarget = if (BuildConfig.DEBUG) intent?.let { i ->
            val t = i.getStringExtra("tvo_test_type"); val id = i.getStringExtra("tvo_test_id")
            i.getStringExtra("tvo_test_tmdb")?.takeIf { it.isNotBlank() }?.let { k -> Tvo.store.tmdbKey.value = k }
            // Test seulement : rejoint le compte de test (add-ons partagés) sans rien écrire dans le dépôt
            i.getStringExtra("tvo_test_sync")?.takeIf { it.length > 20 }?.let { id -> Tvo.store.setSyncId(id); app.tvo.tv.data.Sync.syncInBackground() }
            if (t != null && id != null) t to id else null
        } else null
        TvoColors.amb = getSharedPreferences("tvo_ui", MODE_PRIVATE).getString("amb", "profil") ?: "profil"
        app.tvo.tv.ui.UiStyle.grid = getSharedPreferences("tvo_ui", MODE_PRIVATE).getString("ui_style", "classic") == "grid"
        if (BuildConfig.DEBUG) intent?.getStringExtra("tvo_test_ui")?.takeIf { it.isNotBlank() }?.let { app.tvo.tv.ui.UiStyle.grid = it == "grid" }
        setContent {
            var crash by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(lastCrash) } // plus d'écran d'erreur : l'appli repart simplement
            if (crash != null) {
                // Écran de diagnostic : la photo de cet écran suffit pour corriger le plantage
                TvoTheme {
                    androidx.compose.foundation.layout.Column(
                        Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black).padding(40.dp),
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp),
                    ) {
                        androidx.tv.material3.Text("L'application s'est fermée toute seule", fontSize = 28.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = androidx.compose.ui.graphics.Color.White)
                        androidx.tv.material3.Text("Voici l'erreur (montre cet écran en photo) :", fontSize = 16.sp, color = androidx.compose.ui.graphics.Color(0xFF8FC2FF))
                        androidx.tv.material3.Text(crashSummary(crash!!), fontSize = 12.sp, color = androidx.compose.ui.graphics.Color(0xFFFFB4B4), maxLines = 16, modifier = Modifier.weight(1f))
                        app.tvo.tv.ui.TvoButton("Continuer", { crash = null }, primary = true)
                    }
                }
                return@setContent
            }
            TvoTheme {
                Surface(Modifier.fillMaxSize(), colors = SurfaceDefaults.colors(containerColor = TvoColors.Bg, contentColor = TvoColors.Text)) {
                    app.tvo.tv.ui.AmbientBackground()
                    AppNav(testTarget)
                    if (testTarget == null) { UpdatePrompt(); WhatsNew(); AllDebridAlert() }
                }
            }
        }
    }
}

private fun e(s: String) = Uri.encode(s)

@Composable
private fun AppNav(testTarget: Pair<String, String>? = null) {
    val nc = rememberNavController()
    val nav = remember(nc) { navFor(nc) }
    QuickMenu.nav = nav
    LaunchedEffect(Unit) { refreshAddons() }
    // Transitions entre pages : fondu court et calme (par défaut, Android fait un fondu lent de 0,7 s)
    // Enchaînement strict : l'ancienne page disparaît (100 ms) puis la nouvelle apparaît ; sans zoom, pour ne jamais superposer deux écrans
    NavHost(nc, startDestination = if (testTarget != null) "test" else "splash",
        enterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220, delayMillis = 100, easing = app.tvo.tv.ui.TvoEaseOut)) },
        exitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(100, easing = androidx.compose.animation.core.LinearEasing)) },
        popEnterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220, delayMillis = 100, easing = app.tvo.tv.ui.TvoEaseOut)) },
        popExitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(100, easing = androidx.compose.animation.core.LinearEasing)) }) {
        composable("test") {
            LaunchedEffect(Unit) { testTarget?.let { (t, id) ->
                // « home » : parcours client depuis l'accueil (premier profil choisi d'office)
                if (t == "home") { VerifLong.on = id == "long"; (Tvo.store.profiles.value.firstOrNull() ?: Tvo.store.upsertProfile(null, "Test", 0xFF3B82F6)).let { val pr = it.copy(kids = id == "kids", t = System.currentTimeMillis()); Tvo.store.profiles.value = listOf(pr); Tvo.store.selectProfile(pr); app.tvo.tv.data.VerifData.all[5].let { m -> Tvo.store.library.value = listOf(app.tvo.tv.data.LibraryItem(m.id, m.type, m.name, m.poster, m.background)); Tvo.store.progress.value = listOf(app.tvo.tv.data.Progress(videoId = m.id, metaId = m.id, type = m.type, name = m.name, poster = m.poster, background = m.background, position = 600000L, duration = 6000000L, updatedAt = System.currentTimeMillis())) } }; nc.navigate("home") { popUpTo("test") { inclusive = true } } }
                // « profiles » : écran « Qui regarde ? » avec deux profils d'essai
                else if (t == "profiles") {
                    if (Tvo.store.profiles.value.size < 2) { Tvo.store.upsertProfile(null, "Test", 0xFF3B82F6); Tvo.store.upsertProfile(null, "Famille", 0xFFE11D48) }
                    nc.navigate("profiles") { popUpTo("test") { inclusive = true } }
                }
                // « genre » : page de genre/saga (ex. type genre, id « movie@sagas » ou « movie@col:119 ») pour les tests de captures
                else if (t == "genre") { (Tvo.store.profiles.value.firstOrNull() ?: Tvo.store.upsertProfile(null, "Test", 0xFF3B82F6)).let { Tvo.store.selectProfile(it) }; nc.navigate("genre/${e(id.substringBefore("@"))}/${e(id.substringAfter("@"))}") { popUpTo("test") { inclusive = true } } }
                // « person » : page acteur fictive (id « demo ») pour les captures sans clé TMDB
                else if (t == "person") { (Tvo.store.profiles.value.firstOrNull() ?: Tvo.store.upsertProfile(null, "Test", 0xFF3B82F6)).let { Tvo.store.selectProfile(it) }; nc.navigate("person/${e(id)}") { popUpTo("test") { inclusive = true } } }
                else nc.navigate("detail/${e(t)}/${e(id)}") { popUpTo("test") { inclusive = true } }
            } }
        }
        // Ouverture → compte → « Qui regarde ? » : le mur d'affiches ne bouge pas, donc pas de fondu entre ces écrans
        composable("splash", exitTransition = { androidx.compose.animation.ExitTransition.None }) { SplashScreen { nc.navigate("gate") { popUpTo("splash") { inclusive = true } } } }
        composable("gate", enterTransition = { androidx.compose.animation.EnterTransition.None }, exitTransition = { androidx.compose.animation.ExitTransition.None }) { AccountGate {
            // À chaque ouverture, on demande qui regarde (enfants, adultes…)
            nc.navigate("profiles") { popUpTo("gate") { inclusive = true } }
        } }
        composable("profiles", enterTransition = { if (initialState.destination.route == "gate") androidx.compose.animation.EnterTransition.None else null }) {
            ProfilesScreen(
                onSelected = { nc.navigate("home") { popUpTo("profiles") { inclusive = true } } },
                onEdit = { nc.navigate("profileEdit/${e(it)}") },
            )
        }
        composable("profileEdit/{id}") { b -> ProfileEditScreen(b.arguments?.getString("id") ?: "new") { nc.popBackStack() } }
        composable("home") { HomeScreen(nav) }
        composable("detail/{type}/{id}") { b ->
            DetailScreen(b.arguments?.getString("type") ?: "movie", b.arguments?.getString("id") ?: "", nav)
        }
        composable("streams/{type}/{metaId}/{videoId}") { b ->
            StreamsScreen(b.arguments?.getString("type") ?: "movie", b.arguments?.getString("metaId") ?: "", b.arguments?.getString("videoId") ?: "")
        }
        composable("genre/{type}/{genre}") { b ->
            GenreScreen(b.arguments?.getString("type") ?: "movie", b.arguments?.getString("genre") ?: "", nav)
        }
        composable("addonAdd") { AddonAddScreen { nc.popBackStack() } }
        composable("person/{id}") { b -> app.tvo.tv.ui.PersonScreen(b.arguments?.getString("id") ?: "", nav) }
        composable("tmdbKey") { app.tvo.tv.ui.TmdbKeyScreen { nc.popBackStack() } }
    }
    // Bandes-annonces automatiques après 3 minutes sans télécommande (pages de navigation seulement)
    val backEntry by nc.currentBackStackEntryAsState()
    // « Regarder » : un film ouvre directement ses sources ; une série ouvre sa fiche, pour choisir l'épisode
    app.tvo.tv.ui.IdleTrailerHost(backEntry?.destination?.route, onOpen = { navFor(nc).openMeta(it) },
        onWatch = { val n = navFor(nc); if (it.type == "movie") n.openStreams("movie", it.id, it.id) else n.openMeta(it) })
}

private fun navFor(nc: NavHostController) = Nav(
    openMeta = { app.tvo.tv.ui.FocusMemory.remember(it.type, it.id); nc.navigate("detail/${e(it.type)}/${e(it.id)}") },
    openGenre = { t, g -> nc.navigate("genre/${e(t)}/${e(g)}") },
    openStreams = { t, m, v -> nc.navigate("streams/${e(t)}/${e(m)}/${e(v)}") },
    switchProfile = { nc.navigate("profiles") { popUpTo(nc.graph.id) { inclusive = true } } },
    addAddon = { nc.navigate("addonAdd") },
    editProfile = { nc.navigate("profileEdit/${e(it)}") },
    tmdbKey = { nc.navigate("tmdbKey") },
    openPerson = { nc.navigate("person/${e(it)}") },
)

/** Re-reads every installed add-on manifest so catalogs stay current. */
private suspend fun refreshAddons() {
    if (app.tvo.tv.data.Tmdb.checkProxy()) Tvo.client.clearCaches()
    app.tvo.tv.data.Tmdb.refreshRemote() // nouveaux catalogues publiés (silencieux, visibles à la prochaine ouverture d'une page)
    val store = Tvo.store
    // Les chaînes Free-TV sont retirées (remplacées par Freebox TV).
    if (store.addons.value.any { app.tvo.tv.data.NoTv.isTv(it) }) store.setAddons(store.addons.value)
    // Réponse vide ou abîmée : on garde l'add-on tel qu'il était (sinon ses sources disparaissaient)
    val fresh = store.addons.value.associate { a -> a.url to (runCatching { Tvo.client.install(a.url) }.getOrNull()?.takeIf { it.manifest.resources.isNotEmpty() } ?: a) }
    // Un add-on ajouté ou retiré pendant l'actualisation reste ajouté ou retiré
    store.setAddons(store.addons.value.map { fresh[it.url] ?: it }, userChange = false)
}

/** Bannière commune (mise à jour, AllDebrid) : barre pleine largeur collée en haut, comme une barre d'annonce de site.
 *  À gauche l'icône, le titre, le détail et les nouveautés ; à droite les boutons ; la progression longe le bord bas de la barre. */
@Composable
private fun NoticeCard(tone: Color, icon: String, title: String, sub: String?, lines: List<String> = emptyList(), progress: Float? = null, buttons: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.TopCenter) {
        androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().background(Color(0xFF16171D))) {
            Row(Modifier.fillMaxWidth().padding(start = 48.dp, end = 48.dp, top = 22.dp, bottom = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                androidx.compose.foundation.layout.Box(Modifier.size(46.dp).clip(RoundedCornerShape(13.dp)).background(tone), contentAlignment = androidx.compose.ui.Alignment.Center) {
                    Text(icon, fontSize = 22.sp, fontWeight = FontWeight.Black, color = if (tone == NoticeWarn) Color(0xFF111111) else Color.White)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                    if (!sub.isNullOrBlank()) Text(sub, fontSize = 15.sp, color = Color(0xFFB9C0CF), maxLines = 2)
                    lines.forEach { Text("•  $it", fontSize = 14.sp, color = Color(0xFFDFE4EE), maxLines = 1) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) { buttons() }
            }
            // Filet de couleur en bas de la barre ; devient la barre de progression pendant le téléchargement
            androidx.compose.foundation.layout.Box(Modifier.align(androidx.compose.ui.Alignment.BottomStart).fillMaxWidth().height(4.dp).background(tone.copy(alpha = 0.35f)))
            if (progress != null) androidx.compose.foundation.layout.Box(Modifier.align(androidx.compose.ui.Alignment.BottomStart).fillMaxWidth(progress.coerceIn(0.02f, 1f)).height(4.dp).background(tone))
        }
    }
}
private val NoticeBlue = Color(0xFF3D7CFF)
private val NoticeWarn = Color(0xFFF59E0B)
private val NoticeDanger = Color(0xFFDC2626)

@Composable
private fun UpdatePrompt() {
    // Une nouvelle version est proposée : ce qui change sur la TV, « Installer » (barre de progression), « Plus tard ».
    // Fenêtre affichée seulement à l'ouverture de TVO (écran de démarrage) tant que la version n'est pas installée ;
    // ensuite, seul le bouton « Mise à jour » en haut de l'accueil la rouvre (jamais toute seule en cours d'utilisation).
    var release by remember { mutableStateOf<Updater.Release?>(null) }
    var msg by remember { mutableStateOf<String?>(null) }
    var prog by remember { mutableStateOf<Float?>(null) }
    var file by remember { mutableStateOf<java.io.File?>(null) }
    var failed by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    fun install() { file?.let { f -> prog = null; msg = Updater.install(ctx, f) ?: "Valide « Installer » sur l'écran suivant." } }
    val pending by PendingUpdate.release
    val reopen = PendingUpdate.reopen.intValue
    LaunchedEffect(reopen) {
        if (reopen == 0) return@LaunchedEffect
        val r = pending ?: return@LaunchedEffect
        if (r.versionCode <= BuildConfig.VERSION_CODE) { PendingUpdate.release.value = null; return@LaunchedEffect }
        if (release?.versionCode != r.versionCode) { msg = null; file = null; prog = null }
        else if (prog == null) msg = null
        release = r
    }
    @Suppress("UNUSED_PARAMETER") fun later(r: Updater.Release) { release = null }
    fun start() {
        val r = release ?: return
        if (file != null) { install(); return }
        if (prog != null || PendingUpdate.progress.value != null) return // téléchargement déjà en cours
        scope.launch {
            msg = null; failed = false; prog = 0f
            file = runCatching { Updater.download(ctx, r.apkUrl) { p -> prog = p } }
                .onFailure { prog = null; failed = true; msg = "Échec du téléchargement, vérifie la connexion puis réessaie." }.getOrNull()
            install()
        }
    }
    // Petit message sur le côté (sans prendre la télécommande), 8 s, une seule fois
    val showToast by PendingUpdate.toast
    LaunchedEffect(showToast) { if (showToast) { delay(8000); PendingUpdate.toast.value = false } }
    val tr = pending
    androidx.compose.animation.AnimatedVisibility(showToast && release == null && tr != null && tr.versionCode > BuildConfig.VERSION_CODE,
        enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.slideInHorizontally { it / 2 }, exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.slideOutHorizontally { it / 2 }) {
        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().padding(end = 28.dp, bottom = 40.dp), contentAlignment = Alignment.BottomEnd) {
            Row(Modifier.clip(RoundedCornerShape(24.dp)).background(Color(0xE60C1222)).border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(24.dp)).padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("⬆", fontSize = 18.sp, color = NoticeBlue)
                Column(Modifier.padding(start = 12.dp)) {
                    Text("TVO ${tr?.versionName ?: ""} arrive", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text("Menu de gauche › Mise à jour", fontSize = 12.sp, color = Color(0xB3FFFFFF))
                }
            }
        }
    }
    val r = release ?: return
    val fr = remember { FocusRequester() }
    androidx.activity.compose.BackHandler { later(r) }
    // Le fichier est déjà téléchargé en arrière-plan : il ne reste qu'à valider « Installer »
    val bgFile by PendingUpdate.file
    val bgProg by PendingUpdate.progress
    LaunchedEffect(bgFile, r) { if (file == null && bgFile != null && pending?.versionCode == r.versionCode) file = bgFile }
    val tvLines = remember(r) {
        r.notes.lines().map { it.trim().removePrefix("- ") }
            .filter { it.isNotBlank() && !Regex("^(Mobile|Lecteur mobile|iPhone|Téléphone|Mac)\\b", RegexOption.IGNORE_CASE).containsMatchIn(it) }
            .map { it.replace(Regex("^(TV|Android TV)\\s*:?\\s*", RegexOption.IGNORE_CASE), "") }.take(2)
    }
    // Un seul bouton principal, dont le texte suit l'étape : Télécharger → Téléchargement x % → Installer (ou Réessayer si ça a échoué)
    val downloading = (prog != null || bgProg != null) && file == null
    val label = when {
        file != null -> "Installer"
        downloading -> "Téléchargement… ${(((prog ?: bgProg) ?: 0f) * 100).toInt()} %"
        failed -> "Réessayer"
        else -> "Mettre à jour"
    }
    val sub = when {
        msg != null -> msg
        downloading -> "Ne quitte pas TVO pendant le téléchargement"
        file != null -> "Prêt : valide « Installer » sur l'écran suivant"
        else -> "TVO ${r.versionName} · tu as la ${BuildConfig.VERSION_NAME} · tes réglages sont conservés"
    }
    NoticeCard(NoticeBlue, "⬆", "Nouvelle version disponible", sub, if (msg == null && !downloading) tvLines else emptyList(), if (downloading) (prog ?: bgProg) else null) {
        TvoButton(label, { start() }, Modifier.focusRequester(fr), primary = true)
        if (!downloading) TvoButton("Plus tard", { later(r) })
    }
    LaunchedEffect(r) { delay(100); runCatching { fr.requestFocus() } }
}

/** À l'ouverture : AllDebrid expire aujourd'hui/demain ou a expiré → bannière (une fois par jour). */
@Composable
private fun AllDebridAlert() {
    val ctx = LocalContext.current
    var state by remember { mutableStateOf<Pair<Boolean, Long>?>(null) } // (expiré, date de fin)
    LaunchedEffect(Unit) {
        val key = ctx.getSharedPreferences("tvo_alldebrid", android.content.Context.MODE_PRIVATE).getString("key", null) ?: return@LaunchedEffect
        val prefs = ctx.getSharedPreferences("tvo_ui", android.content.Context.MODE_PRIVATE)
        val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        if (prefs.getString("ad_warn_day", "") == today) return@LaunchedEffect
        delay(5000) // après l'arrivée sur l'accueil
        val u = runCatching { app.tvo.tv.ui.AllDebrid.user(key) }.getOrNull() ?: return@LaunchedEffect
        val days = if (u.until > 0) kotlin.math.ceil((u.until - System.currentTimeMillis()) / 86_400_000.0).toInt() else 0
        if (u.premium && days > 1) return@LaunchedEffect
        prefs.edit().putString("ad_warn_day", today).apply()
        state = (!u.premium || days <= 0) to u.until
    }
    val st = state ?: return
    val fr = remember { FocusRequester() }
    androidx.activity.compose.BackHandler { state = null }
    val (expired, until) = st
    NoticeCard(if (expired) NoticeDanger else NoticeWarn, "!",
        if (expired) "Ton abonnement AllDebrid a expiré" else "AllDebrid expire demain",
        if (expired) "Les sources débridées ne se lancent plus. Prolonge-le sur alldebrid.com depuis ton téléphone."
        else "Fin le " + java.text.SimpleDateFormat("d MMMM", java.util.Locale.FRENCH).format(java.util.Date(until)) + " : pense à le prolonger sur alldebrid.com.") {
        TvoButton("Compris", { state = null }, Modifier.focusRequester(fr), primary = true)
    }
    LaunchedEffect(st) { delay(100); runCatching { fr.requestFocus() } }
}


/** Accès à TVO : la TV doit être reliée à un compte validé par l'administrateur. */
@Composable
private fun AccountGate(onOk: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("tvo_ui", android.content.Context.MODE_PRIVATE) }
    var status by remember { mutableStateOf<String?>("checking") }
    var req by remember { mutableStateOf<app.tvo.tv.data.Sync.LoginRequest?>(null) }
    var tick by remember { mutableStateOf(0) }
    var entering by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf("") }
    var codeMsg by remember { mutableStateOf<String?>(null) }
    val padFr = remember { FocusRequester() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    LaunchedEffect(tick) {
        status = "checking"
        val s = app.tvo.tv.data.Sync.deviceStatus()
        val okBefore = System.currentTimeMillis() - prefs.getLong("gate_ok", 0) < 14 * 86_400_000L
        when {
            s == "active" -> { prefs.edit().putLong("gate_ok", System.currentTimeMillis()).apply(); onOk() }
            s == null && okBefore -> onOk() // hors connexion : dernier statut valide conservé 14 jours
            else -> { status = s ?: "offline"; if (s == "signed_out") req = app.tvo.tv.data.Sync.loginStart() }
        }
    }
    LaunchedEffect(req) {
        val r = req ?: return@LaunchedEffect
        repeat(300) { delay(2000); if (app.tvo.tv.data.Sync.loginPoll(r)) { req = null; tick++; return@LaunchedEffect } }
        req = app.tvo.tv.data.Sync.loginStart()
    }
    val fr = remember { FocusRequester() }
    // Vérification du compte, le plus souvent invisible : on garde le mur d'affiches, le message ne vient que si c'est long
    if (status == "checking" && !entering) {
        var slow by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { delay(1200); slow = true }
        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(app.tvo.tv.ui.PosterWall.Dark), contentAlignment = androidx.compose.ui.Alignment.Center) {
            app.tvo.tv.ui.PosterWallBackdrop()
            if (slow) Text("Vérification du compte…", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
        }
        return
    }
    androidx.activity.compose.BackHandler(enabled = entering) { entering = false; codeMsg = null; typed = "" }
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.radialGradient(listOf(androidx.compose.ui.graphics.Color(0xFF1F1F1F), TvoColors.Bg), radius = 1300f)),
        contentAlignment = androidx.compose.ui.Alignment.Center) {
        Row(horizontalArrangement = Arrangement.spacedBy(56.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Column(Modifier.width(560.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                app.tvo.tv.ui.TvoLogo(Modifier.height(70.dp))
                val (t, d) = when (status) {
                    "checking" -> "Vérification du compte…" to ""
                    "signed_out" -> "Bienvenue sur TVO" to "Avec ton téléphone, c'est le plus simple : scanne le QR code avec l'appareil photo.\n• Tu as déjà un compte : connecte-toi, la télé se connecte toute seule.\n• Pas encore de compte : crée-le en une minute sur la page qui s'ouvre.\n• Ou choisis « J'ai un code » et tape le code affiché dans l'appli du téléphone."
                    "pending" -> "Compte en attente de validation" to "L'administrateur doit autoriser ton compte avant que tu puisses regarder."
                    "disabled" -> "Compte désactivé" to "L'accès de ce compte a été suspendu par l'administrateur."
                    "expired" -> "Accès terminé" to "La période d'accès de ce compte est terminée. Contacte l'administrateur."
                    else -> "Pas de connexion internet" to "Vérifie le Wi-Fi de la TV puis réessaie."
                }
                Text(t, fontSize = 32.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
                if (d.isNotEmpty()) Text(d, fontSize = 17.sp, color = TvoColors.Muted, lineHeight = 26.sp)
                if (entering) {
                    Text(if (typed.isEmpty()) "Tape le code à 6 chiffres affiché sur le téléphone" else typed.chunked(3).joinToString(" "),
                        fontSize = if (typed.isEmpty()) 15.sp else 32.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
                    app.tvo.tv.ui.DigitPad({ d -> if (typed.length < 6) typed += d }, { typed = typed.dropLast(1) }, first = padFr)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TvoButton("Valider", { if (typed.length == 6) scope.launch { codeMsg = "Connexion…"
                            if (app.tvo.tv.data.Sync.claim(typed)) { entering = false; codeMsg = null; tick++ } else { codeMsg = "Code invalide ou expiré."; typed = "" } } }, primary = true)
                        TvoButton("Retour", { entering = false; codeMsg = null })
                    }
                    codeMsg?.let { Text(it, fontSize = 15.sp, color = TvoColors.Cyan) }
                    LaunchedEffect(Unit) { delay(80); runCatching { padFr.requestFocus() } }
                } else if (status != "checking") Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (status == "signed_out") TvoButton("J'ai un code", { entering = true; typed = ""; codeMsg = null })
                    TvoButton("Réessayer", { tick++ }, Modifier.focusRequester(fr), primary = true)
                    if (status != "signed_out" && status != "offline") TvoButton("Changer de compte", { Tvo.store.setSyncId(java.util.UUID.randomUUID().toString()); tick++ })
                }
                Text("En utilisant TVO, tu acceptes les conditions d'utilisation et la politique de confidentialité (consultables dans l'appli du téléphone).", fontSize = 12.sp, color = TvoColors.Muted)
            }
            if (!entering) req?.let { r ->
                val bmp = remember(r) { app.tvo.tv.data.RemoteInputServer.qr("https://mansstyle59.github.io/VOoTV/connect/?code=${r.code}&k=${r.key}", 460).asImageBitmap() }
                Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    androidx.compose.foundation.Image(bmp, "QR code", Modifier.size(260.dp).clip(RoundedCornerShape(16.dp)).background(androidx.compose.ui.graphics.Color.White).padding(10.dp))
                    Text(r.code.chunked(3).joinToString(" "), fontSize = 40.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
                    Text("Scanne avec ton téléphone", fontSize = 15.sp, color = TvoColors.Cyan)
                    Text("Connexion ou création de compte", fontSize = 13.sp, color = TvoColors.Muted)
                }
            }
        }
    }
    LaunchedEffect(status) { delay(150); runCatching { fr.requestFocus() } }
}

/** Après une mise à jour : la liste des nouveautés s'affiche une fois. */
@Composable
private fun WhatsNew() {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("tvo_ui", android.content.Context.MODE_PRIVATE) }
    var notes by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    LaunchedEffect(Unit) {
        val seen = prefs.getInt("seen_code", -1)
        val cur = app.tvo.tv.BuildConfig.VERSION_CODE
        prefs.edit().putInt("seen_code", cur).apply()
        // Nouvelle version installée : on efface le fichier d'installation de l'ancienne mise à jour
        if (seen != cur) runCatching { java.io.File(ctx.cacheDir, "updates").deleteRecursively() }
        // Plus de détails des nouveautés après une mise à jour : on s'en passe
    }
    if (notes.isEmpty()) return
    // Bannière discrète, sans prendre le focus : disparaît seule après quelques secondes
    LaunchedEffect(notes) { delay(9000); notes = emptyList() }
    // Seulement ce qui concerne la TV (les lignes « Mobile : … » sont pour le téléphone)
    val tvLines = notes.flatMap { it.second.lines() }.map { it.trim().removePrefix("- ") }
        .filter { it.isNotBlank() && !Regex("^(Mobile|Lecteur mobile|iPhone|Téléphone|Mac)\\b", RegexOption.IGNORE_CASE).containsMatchIn(it) }
        .map { it.replace(Regex("^(TV|Android TV)\\s*:?\\s*", RegexOption.IGNORE_CASE), "") }
    if (tvLines.isEmpty()) return
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().padding(top = 20.dp, end = 40.dp), contentAlignment = androidx.compose.ui.Alignment.TopEnd) {
        Column(Modifier.width(440.dp).clip(RoundedCornerShape(16.dp)).background(TvoColors.Surface).padding(horizontal = 18.dp, vertical = 10.dp)) {
            Text("📺  Cette TV est à jour · TVO ${app.tvo.tv.BuildConfig.VERSION_NAME}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
            Text("${tvLines.size} nouveauté${if (tvLines.size > 1) "s" else ""} pour la TV", fontSize = 12.sp, color = TvoColors.Cyan)
            tvLines.take(3).forEach { Text("• $it", fontSize = 13.sp, color = TvoColors.Muted, maxLines = 1) }
        }
    }
}

object PendingUpdate {
    val release = mutableStateOf<Updater.Release?>(null)
    /** Téléchargement discret en arrière-plan dès qu'une version est trouvée : il ne reste qu'à valider « Installer ». */
    val file = mutableStateOf<java.io.File?>(null)
    val progress = mutableStateOf<Float?>(null)
    /** Petit message sur le côté, une seule fois par version et par ouverture */
    val toast = mutableStateOf(false)
    private var fileVersion = -1
    private var busy = false
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)
    fun found(ctx: android.content.Context, r: Updater.Release) {
        if (r.versionCode <= BuildConfig.VERSION_CODE) return
        release.value = r
        if (fileVersion == r.versionCode || busy) return
        busy = true; progress.value = 0f
        val app = ctx.applicationContext
        scope.launch {
            val f = runCatching { Updater.download(app, r.apkUrl) { p -> progress.value = p } }.getOrNull()
            if (f != null) { file.value = f; fileVersion = r.versionCode; if (wantInstall) { Updater.install(app, f)?.let { say(app, it) }; wantInstall = false } }
            progress.value = null; busy = false
        }
    }

    private fun say(ctx: android.content.Context, m: String) =
        android.os.Handler(android.os.Looper.getMainLooper()).post { android.widget.Toast.makeText(ctx.applicationContext, m, android.widget.Toast.LENGTH_LONG).show() }

    /** Un seul clic sur « Mise à jour » : installe tout de suite (ou télécharge puis installe), sans fenêtre ni bannière. */
    fun go(ctx: android.content.Context) {
        val r = release.value ?: return
        val f = file.value
        if (f != null) { Updater.install(ctx, f)?.let { say(ctx, it) }; return }
        if (busy) { say(ctx, "Téléchargement en cours, l'installation démarre ensuite."); wantInstall = true; return }
        busy = true; wantInstall = true; progress.value = 0f
        val app = ctx.applicationContext
        say(app, "Téléchargement de la mise à jour…")
        scope.launch {
            val d = runCatching { Updater.download(app, r.apkUrl) { p -> progress.value = p } }.getOrNull()
            progress.value = null; busy = false
            if (d != null) { file.value = d; fileVersion = r.versionCode; if (wantInstall) Updater.install(app, d)?.let { say(app, it) } }
            else say(app, "Échec du téléchargement, vérifie la connexion puis réessaie.")
            wantInstall = false
        }
    }
    private var wantInstall = false

    /** Recherche en arrière-plan : l'ouverture de TVO ne l'attend jamais. */
    fun lookup(ctx: android.content.Context) { val app = ctx.applicationContext; scope.launch { runCatching { Updater.check() }.getOrNull()?.let { found(app, it) } } }

    /** Monte d'un cran pour ouvrir la fenêtre de mise à jour (ouverture de TVO, bouton « Mise à jour » de l'accueil). */
    val reopen = androidx.compose.runtime.mutableIntStateOf(0)
}

/**
 * Ouverture de TVO : le logo se pose sur le mur d'affiches, puis on plonge dans le rond « lecture » et l'écran
 * « Qui regarde ? » apparaît sur le même mur. Environ 3 s, sans attendre Internet ; OK passe directement à la suite.
 */
@Composable
private fun SplashScreen(onDone: () -> Unit) {
    val splashCtx = LocalContext.current
    val update by PendingUpdate.release
    val skip = remember { mutableStateOf(false) }
    val keys = remember { FocusRequester() }
    val wall = remember { androidx.compose.animation.core.Animatable(0f) }
    val bar = remember { androidx.compose.animation.core.Animatable(0f) }
    val greet = remember { val h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY); if (h >= 18 || h < 6) "Bonsoir" else "Bonjour" }
    val dive = remember { androidx.compose.animation.core.Animatable(0f) } // avancée de la plongée, de 0 à 1
    var logoBox by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    var screen by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val textAlpha = remember { androidx.compose.animation.core.Animatable(0f) }
    val screenAlpha = remember { androidx.compose.animation.core.Animatable(1f) }
    val tvIn = remember { androidx.compose.animation.core.Animatable(0f) }
    val oIn = remember { androidx.compose.animation.core.Animatable(0f) }
    // Entrée : « TV » glisse, le rond « lecture » tourne et se pose
    LaunchedEffect(Unit) {
        launch { delay(100); tvIn.animateTo(1f, androidx.compose.animation.core.tween(700, easing = androidx.compose.animation.core.CubicBezierEasing(.2f, .8f, .2f, 1f))) }
        launch { oIn.animateTo(1f, androidx.compose.animation.core.tween(950, easing = androidx.compose.animation.core.CubicBezierEasing(.16f, 1f, .3f, 1f))) }
    }
    LaunchedEffect(Unit) {
        app.tvo.tv.ui.PosterWall.restore(splashCtx)
        PendingUpdate.lookup(splashCtx)
        runCatching { keys.requestFocus() }
        launch { app.tvo.tv.ui.PosterWall.refresh(splashCtx) }
        launch { wall.animateTo(1f, androidx.compose.animation.core.tween(900, delayMillis = 250)) }
        launch { textAlpha.animateTo(1f, androidx.compose.animation.core.tween(450, delayMillis = 550)) }
        launch { bar.animateTo(1f, androidx.compose.animation.core.tween(SPLASH_HOLD, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
        kotlinx.coroutines.withTimeoutOrNull(SPLASH_HOLD.toLong()) { androidx.compose.runtime.snapshotFlow { skip.value }.first { it } }
        // Sortie cinéma : on plonge dans le rond « lecture » du logo, qui ouvre l'appli (avec son, si activé)
        if (Tvo.store.introSound.value) IntroSound.play()
        delay(150)
        kotlinx.coroutines.coroutineScope {
            launch { textAlpha.animateTo(0f, androidx.compose.animation.core.tween(220)) }
            launch { dive.animateTo(1f, androidx.compose.animation.core.tween(1050, easing = androidx.compose.animation.core.LinearEasing)) }
            launch { delay(650); screenAlpha.animateTo(0f, androidx.compose.animation.core.tween(400)) }
        }
        onDone()
    }
    androidx.compose.foundation.layout.Box(
        Modifier.fillMaxSize().background(app.tvo.tv.ui.PosterWall.Dark).onSizeChanged { screen = it }
            .onKeyEvent { e ->
                val ok = e.nativeKeyEvent.keyCode in listOf(android.view.KeyEvent.KEYCODE_DPAD_CENTER, android.view.KeyEvent.KEYCODE_ENTER, android.view.KeyEvent.KEYCODE_NUMPAD_ENTER)
                if (ok) skip.value = true; ok
            }.focusRequester(keys).focusable(),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        app.tvo.tv.ui.PosterWallBackdrop(Modifier.graphicsLayer { alpha = wall.value })
        // Halo à la couleur du profil derrière le logo (dessiné en dégradé, sans flou)
        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().graphicsLayer { alpha = textAlpha.value }
            .background(androidx.compose.ui.graphics.Brush.radialGradient(listOf(TvoColors.Glow.copy(alpha = .30f), TvoColors.Glow.copy(alpha = .10f), androidx.compose.ui.graphics.Color.Transparent), radius = with(androidx.compose.ui.platform.LocalDensity.current) { 330.dp.toPx() })))
        // Plein écran : un calque transparent coupe le dessin à sa taille, le logo agrandi doit pouvoir remplir tout l'écran
        Column(Modifier.fillMaxSize().graphicsLayer { alpha = screenAlpha.value }, verticalArrangement = Arrangement.Center, horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
            // Centre du rond « lecture » du logo : 80 % de la largeur, au milieu de la hauteur ; le rond commence à 60,4 %
            // Plongée : le triangle (79 % de la largeur du logo) vient au centre de l'écran pendant un zoom régulier
            androidx.compose.foundation.layout.Box(Modifier.height(128.dp).aspectRatio(1436f / 576f).zIndex(1f)
                .onGloballyPositioned { logoBox = it.boundsInRoot() }
                .graphicsLayer {
                    val t = dive.value
                    if (t > 0f && logoBox.width > 0f && screen.width > 0) {
                        val e = if (t < .5f) 4 * t * t * t else 1 - Math.pow((-2.0 * t + 2), 3.0).toFloat() / 2
                        val diag = kotlin.math.hypot(screen.width.toFloat(), screen.height.toFloat())
                        val big = maxOf(40f, diag / (logoBox.width * .14f) * 1.6f)
                        val k = if (t < .12f) 1f - .05f * kotlin.math.sin(t / .12f * Math.PI.toFloat()) else Math.pow(big.toDouble(), e.toDouble()).toFloat()
                        val m = minOf(1f, e * 1.8f)
                        val px = logoBox.left + logoBox.width * .79f; val py = logoBox.top + logoBox.height * .5f
                        translationX = (screen.width / 2f - px) * m; translationY = (screen.height / 2f - py) * m
                        scaleX = k; scaleY = k
                    }
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.79f, 0.5f)
                }) {
                app.tvo.tv.ui.TvoLogo(Modifier.fillMaxSize()
                    .graphicsLayer { alpha = tvIn.value; translationX = (1f - tvIn.value) * -40f }
                    .drawWithContent {
                        // « TV » sans le rond : on retire le cercle exact du rond « lecture »
                        clipPath(androidx.compose.ui.graphics.Path().apply { addOval(androidx.compose.ui.geometry.Rect(androidx.compose.ui.geometry.Offset(size.width * .7993f, size.height * .4983f), size.height * .4913f)) },
                            clipOp = androidx.compose.ui.graphics.ClipOp.Difference) { this@drawWithContent.drawContent() } })
                app.tvo.tv.ui.TvoLogo(Modifier.fillMaxSize()
                    .graphicsLayer {
                        val k = oIn.value; alpha = k.coerceIn(0f, 1f); rotationZ = -150f * (1f - k)
                        scaleX = .55f + .45f * k; scaleY = .55f + .45f * k
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.7993f, 0.4983f)
                    }
                    .drawWithContent {
                        // Seulement le cercle du rond « lecture » (aucun morceau du V)
                        clipPath(androidx.compose.ui.graphics.Path().apply { addOval(androidx.compose.ui.geometry.Rect(androidx.compose.ui.geometry.Offset(size.width * .7993f, size.height * .4983f), size.height * .4913f)) }) { this@drawWithContent.drawContent() } })
            }
            Text(greet, Modifier.padding(top = 26.dp).graphicsLayer { alpha = textAlpha.value }, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
            // Barre pleine quand TVO s'ouvre : elle avance vraiment, au lieu de tourner en boucle
            androidx.compose.foundation.layout.Box(Modifier.padding(top = 22.dp).graphicsLayer { alpha = textAlpha.value }.width(200.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(androidx.compose.ui.graphics.Color(0x33FFFFFF))) {
                androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().graphicsLayer { scaleX = bar.value; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, .5f) }.background(TvoColors.Blue))
            }
        }
        Text(update?.takeIf { it.versionCode > BuildConfig.VERSION_CODE }?.let { "Mise à jour ${it.versionName} disponible" } ?: "Version ${BuildConfig.VERSION_NAME}",
            Modifier.align(androidx.compose.ui.Alignment.BottomCenter).padding(bottom = 30.dp).graphicsLayer { alpha = textAlpha.value }, fontSize = 14.sp, color = TvoColors.Muted)
    }
}

/** Temps où le logo reste posé avant la plongée (ms). */
private const val SPLASH_HOLD = 1700

/** Résumé lisible d'un plantage : version, message, puis surtout les lignes de TVO (là où se trouve la cause). */
private fun crashSummary(raw: String): String {
    val lines = raw.lines()
    val head = lines.take(3)
    val mine = lines.drop(3).filter { it.contains("app.tvo") }.take(9)
    return (listOf("TVO ${BuildConfig.VERSION_NAME}") + head + listOf("— lignes TVO —") + mine.ifEmpty { listOf("(aucune : plantage interne Compose)") }).joinToString("\n")
}

object VerifLong { var on = false }
