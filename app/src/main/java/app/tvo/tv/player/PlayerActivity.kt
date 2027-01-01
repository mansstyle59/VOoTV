package app.tvo.tv.player

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.foundation.lazy.items
import app.tvo.tv.data.MetaDetail
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Text
import app.tvo.tv.Tvo
import app.tvo.tv.data.PlayRequest
import app.tvo.tv.data.Progress
import app.tvo.tv.data.StreamItem
import app.tvo.tv.data.USER_AGENT
import app.tvo.tv.ui.TvoButton
import app.tvo.tv.ui.Chip
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.focusable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.foundation.layout.size
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.focus.onFocusChanged
import app.tvo.tv.ui.TvoColors
import app.tvo.tv.ui.TvoTheme
import app.tvo.tv.ui.langLabel
import app.tvo.tv.ui.openExternal
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@UnstableApi
class PlayerActivity : ComponentActivity() {

    companion object {
    @Composable
    fun CtlBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, size: androidx.compose.ui.unit.Dp = 46.dp, big: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
        androidx.tv.material3.Surface(
            onClick = onClick, modifier = modifier.size(size),
            shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(androidx.compose.foundation.shape.CircleShape),
            scale = androidx.tv.material3.ClickableSurfaceDefaults.scale(focusedScale = 1.12f),
            colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(
                containerColor = if (big) Color.White else Color(0xFF6D7691).copy(alpha = 0.40f), contentColor = if (big) Color.Black else Color.White,
                focusedContainerColor = Color.White, focusedContentColor = Color.Black),
            border = androidx.tv.material3.ClickableSurfaceDefaults.border(
                focusedBorder = androidx.tv.material3.Border(androidx.compose.foundation.BorderStroke(2.dp, Color.White.copy(alpha = 0.7f)), shape = androidx.compose.foundation.shape.CircleShape)),
        ) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { androidx.tv.material3.Icon(icon, desc, Modifier.size(size * 0.5f)) } }
    }

        private const val EXTRA = "req"
        fun start(ctx: Context, req: PlayRequest) {
            // RTSP (Freebox), AVI, WMV, TS… : directement le lecteur VLC intégré
            val engine = app.tvo.tv.Tvo.store.engine.value
            if (engine == "mpv" && android.os.Build.VERSION.SDK_INT >= 26 && !MpvGuard.broken(ctx)) { MpvPlayerActivity.start(ctx, req); return }
            if (engine == "vlc" || Regex("^rtsp:|\\.(avi|wmv|flv|ts)(\\?|$)", RegexOption.IGNORE_CASE).containsMatchIn(req.url)) {
                VlcPlayerActivity.start(ctx, req); return
            }
            ctx.startActivity(Intent(ctx, PlayerActivity::class.java).putExtra(EXTRA, Json.encodeToString(req)))
        }
    }

    /** Lecteur de secours : MPV (Android 8+), sinon VLC. */
    private fun fallbackPlayer(r: PlayRequest) {
        val q = r.copy(started = started, tried = triedUrls.toList())
        if (android.os.Build.VERSION.SDK_INT >= 26 && !MpvGuard.broken(this)) MpvPlayerActivity.start(this, q) else VlcPlayerActivity.start(this, q)
    }

    private lateinit var player: ExoPlayer
    private lateinit var playerView: PlayerView
    private lateinit var overlayView: ComposeView
    private lateinit var req: PlayRequest

    // Overlay state
    private var controllerVisible by mutableStateOf(false)
    private var error by mutableStateOf<String?>(null)
    private var nextUp by mutableStateOf<NextUp?>(null)
    private var nextDismissed = false
    private var options by mutableStateOf(false)
    private var audioMenu by mutableStateOf(false)
    private var subsMenu by mutableStateOf(false)
    private var ctrlTick by mutableIntStateOf(0)
    private val anyPanel get() = options || audioMenu || subsMenu || episodesMenu || sourcesMenu
    private var sourcesMenu by mutableStateOf(false)
    private var frPicked = false
    private var sourceList by mutableStateOf<List<StreamItem>?>(null)
    private var episodesMenu by mutableStateOf(false)
    private var seekFlash by mutableStateOf<String?>(null)
    private var seekFlashId by mutableIntStateOf(0)
    private var resizeIdx by mutableIntStateOf(0)
    private var speed by mutableStateOf(1f)
    private var tracksVersion by mutableIntStateOf(0)
    private var progressJob: Job? = null

    data class NextUp(val label: String, val loading: Boolean = false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Tvo.init(application)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        req = Json.decodeFromString(intent.getStringExtra(EXTRA) ?: run { finish(); return })

        player = ExoPlayer.Builder(
            this,
            // Son toujours décodé par TVO (PCM), jamais envoyé brut en Dolby/DTS à la TV ou à la barre de son :
            // évite le son qui coupe, grésille ou l'erreur AUDIO_TRACK_INIT_FAILED sur certaines TV (TCL, barres de son en HDMI ARC).
            object : DefaultRenderersFactory(this) {
                override fun buildAudioSink(context: android.content.Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): androidx.media3.exoplayer.audio.AudioSink =
                    androidx.media3.exoplayer.audio.DefaultAudioSink.Builder(context)
                        .setAudioCapabilities(androidx.media3.exoplayer.audio.AudioCapabilities.DEFAULT_AUDIO_CAPABILITIES)
                        .setEnableFloatOutput(false)
                        // Tampon son plus large : évite les micro-coupures et grésillements quand la TV est occupée
                        .setAudioTrackBufferSizeProvider(androidx.media3.exoplayer.audio.DefaultAudioTrackBufferSizeProvider.Builder().setPcmBufferMultiplicationFactor(8).build())
                        .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                        .build()
            }
                .setEnableDecoderFallback(true)
                .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON),
).setLoadControl(androidx.media3.exoplayer.DefaultLoadControl.Builder()
            .setBufferDurationsMs(50_000, 120_000, 2_500, 5_000)
            // Sans plafond, le lecteur réserve jusqu'à 138 Mo : plus que toute la mémoire de l'appli sur certaines télés (128 Mo), donc plantage.
            // On prend environ un tiers de la mémoire disponible, entre 40 et 160 Mo.
            .setTargetBufferBytes((Runtime.getRuntime().maxMemory() * 35 / 100).coerceIn(40L * 1024 * 1024, 160L * 1024 * 1024).toInt())
            // Les dernières secondes vues restent en mémoire : reculer de 10 s ne recharge rien (seulement si la télé a assez de mémoire)
            .setBackBuffer(if (Runtime.getRuntime().maxMemory() >= 384L * 1024 * 1024) 12_000 else 0, true)
            .build())
            .setSeekBackIncrementMs(10_000).setSeekForwardIncrementMs(10_000).build()
        player.setAudioAttributes(androidx.media3.common.AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
        player.setHandleAudioBecomingNoisy(true)
        player.setWakeMode(C.WAKE_MODE_NETWORK) // le Wi-Fi ne se met pas en veille pendant le film
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setPreferredAudioLanguages("fr", "fre", "fra")
            .build()
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) {
                    watchdog.removeCallbacks(stuck); stalled = 0
                    if (noticed) { noticed = false; nextUp = null }
                    player.videoFormat?.frameRate?.takeIf { it > 0f }?.let { Afr.apply(this@PlayerActivity, it) }
                    val d = player.duration
                    // Lien « de démonstration » (quelques secondes) : la source demande un service payant (débrideur).
                    if (!req.live && d in 1..45_000) {
                        player.stop(); Tvo.store.clearLastStream(req.videoId)
                        error = "Cette source ne fournit qu'une vidéo d'attente : elle demande un service payant. Choisis une autre source."
                        showOverlayFocus(); return
                    }
                    // 4K qui n'était pas annoncée dans le nom de la source : version plus légère tout de suite, sinon message
                    if (isUhd() && recovering?.isActive != true) { lighterSource(); return }
                }
                if (state == Player.STATE_ENDED) {
                    // Certains serveurs coupent proprement la connexion : loin de la vraie fin, on reprend au lieu de marquer le film comme vu
                    val d = player.duration
                    if (!req.live && d > 0 && player.currentPosition < d - 60_000) recover(null) else onEnded()
                }
            }
            override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
                tracksVersion++
                val audio = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
                if (audio.isNotEmpty()) {
                    val hasFrench = audio.any { g -> (0 until g.length).any { i ->
                        val f = g.getTrackFormat(i)
                        AudioLang.isFrench(f.language, f.label)
                    } }
                    val allLabelled = audio.all { g -> (0 until g.length).all { i -> val l = g.getTrackFormat(i).language.orEmpty(); l.isNotBlank() && !l.equals("und", true) } }
                    // Un « pas de français » n'est mémorisé que si la liste des pistes est complète (pas une playlist HLS lue à moitié)
                    val hls = req.url.substringBefore("?").endsWith(".m3u8", true)
                    if (hasFrench || (allLabelled && !hls)) Tvo.store.recordAudio(req.url, hasFrench)
                }
                // Piste française sans étiquette de langue (seulement « VFF », « French »… dans son nom) : on la choisit quand même
                if (!frPicked && audio.size > 1) {
                    fun isFr(f: androidx.media3.common.Format) = AudioLang.isFrench(f.language, f.label)
                    val selectedFr = audio.any { g -> (0 until g.length).any { g.isTrackSelected(it) && isFr(g.getTrackFormat(it)) } }
                    val target = audio.firstOrNull { g -> (0 until g.length).any { isFr(g.getTrackFormat(it)) && g.isTrackSupported(it) } }
                    if (!selectedFr && target != null) {
                        frPicked = true
                        val ti = (0 until target.length).first { isFr(target.getTrackFormat(it)) && target.isTrackSupported(it) }
                        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                            .setOverrideForType(androidx.media3.common.TrackSelectionOverride(target.mediaTrackGroup, ti)).build()
                    } else if (selectedFr) frPicked = true
                    else if (target == null && audio.any { g -> (0 until g.length).any { isFr(g.getTrackFormat(it)) } }) {
                        // Piste française présente mais que cette TV ne sait pas décoder (DTS, TrueHD…) : MPV la décode
                        fallbackPlayer(req.copy(startPosition = player.currentPosition))
                        finish(); return
                    }
                }
                if (audio.isNotEmpty() && audio.none { g -> (0 until g.length).any { g.isTrackSupported(it) } }) {
                    // Son illisible (DTS, TrueHD…) : MPV intégré le décode (comme Nuvio), sinon VLC.
                    fallbackPlayer(req.copy(startPosition = player.currentPosition))
                    finish()
                }
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) { if (isPlaying) { started = true; playedHere = true } }
            override fun onPlayerError(e: PlaybackException) {
                // Incident passager en plein film (décodeur repris par la télé, morceau abîmé, son perdu) : on relance une fois au même endroit avant toute autre chose
                if (playedHere && !req.live && e.errorCode !in 2000..2999 && !hiccup) {
                    hiccup = true; val at = player.currentPosition
                    player.stop(); player.seekTo(at); player.prepare(); return
                }
                // Fichier devenu illisible alors qu'il se lisait bien : le serveur renvoie autre chose que le film, un autre lecteur n'y changerait rien
                if (playedHere && !req.live && e.errorCode in 3000..3999) { netRetries = Recovery.MAX_RECONNECT; recover(null); return }
                // Format non pris en charge par ExoPlayer : bascule automatique sur MPV intégré (comme Nuvio), au même endroit.
                if (e.errorCode in listOf(PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED, PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED, PlaybackException.ERROR_CODE_DECODING_FAILED,
                        PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED, PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
                        // Son refusé par la TV ou la barre de son (Dolby, DTS…) : MPV décode le son lui-même
                        PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED, PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED)) {
                    fallbackPlayer(req.copy(startPosition = here()))
                    finish(); return
                }
                if (e.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW && netRetries < Recovery.MAX_RECONNECT) {
                    netRetries++; player.seekToDefaultPosition(); player.prepare(); return
                }
                // Réseau : codes 2000 à 2999 (coupure, délai dépassé, lien expiré…)
                if (e.errorCode in 2000..2999) {
                    recover(generateSequence(e as Throwable) { it.cause }.filterIsInstance<androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException>().firstOrNull()?.responseCode); return
                }
                // Le reste (délai interne, format inattendu…) : une autre source plutôt qu'un message
                if (started && !req.live) { netRetries = Recovery.MAX_RECONNECT; linkRefreshed = true; recover(null); return }
                Tvo.store.clearLastStream(req.videoId)
                error = when (e.errorCode) {
                    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS, PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> "La source ne répond pas. Essaie une autre source."
                    PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED, PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                    PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED -> "Format non pris en charge par cette TV. Essaie le lecteur externe ou une autre source."
                    else -> "Lecture impossible (${e.errorCodeName})."
                }
                showOverlayFocus()
            }
        })

        playerView = PlayerView(this).apply {
            player = this@PlayerActivity.player
            useController = false
            keepScreenOn = true
            isFocusable = true
            isFocusableInTouchMode = true
        }
        overlayView = ComposeView(this).apply { setContent { TvoTheme { Overlay() } } }
        val root = FrameLayout(this).apply {
            setBackgroundColor(android.graphics.Color.BLACK)
            addView(playerView, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            addView(overlayView, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }
        setContentView(root)
        playerView.requestFocus()
        getSharedPreferences("tvo_ui", MODE_PRIVATE).let { subSize = it.getFloat("sub_size", 1f); subBox = it.getBoolean("sub_box", false); subColor = it.getInt("sub_color", android.graphics.Color.WHITE) }
        getSharedPreferences("tvo_ui", MODE_PRIVATE).let { subEdge = it.getInt("sub_edge", 0); subPos = it.getInt("sub_pos", 1) }
        applySubStyle()
        runCatching {
            val l = getSharedPreferences("tvo_ui", MODE_PRIVATE).getString("sub_lang", "off") ?: "off"
            val b = player.trackSelectionParameters.buildUpon()
            if (l == "off") b.setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_TEXT, true) else b.setPreferredTextLanguage(l)
            player.trackSelectionParameters = b.build()
        }

        // Retour : ferme le menu ouvert, sinon quitte le lecteur (un seul appui, jamais de boucle).
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    options -> closeOptions()
                    audioMenu || subsMenu || sourcesMenu -> closePanels()
                    episodesMenu -> closeEpisodes()
                    nextUp != null -> { nextUp = null; nextDismissed = true; playerView.requestFocus() }
                    // 1er appui : cacher les boutons ; 2e appui (boutons déjà cachés) : quitter
                    controllerVisible && error == null -> hideControls()
                    else -> { saveProgress(); app.tvo.tv.data.Sync.syncInBackground(); finish() }
                }
            }
        })
        // Mémoire rendue au lecteur : les affiches gardées (jusqu'à 40 Mo) sont relues sur le disque au retour
        runCatching { coil.Coil.imageLoader(this).memoryCache?.clear() }
        load(req)
    }

    private val watchdog = android.os.Handler(android.os.Looper.getMainLooper())
    private val stuck = Runnable {
        if (!isFinishing && player.playbackState != Player.STATE_READY && error == null && recovering?.isActive != true) {
            if (!req.live && Recovery.canSwitch(started, req.auto, triedUrls.size)) {
                netRetries = Recovery.MAX_RECONNECT; linkRefreshed = true; recover(null); return@Runnable
            }
            player.stop()
            Tvo.store.clearLastStream(req.videoId)
            error = "La source ne répond pas (rien après 25 secondes). Choisis une autre source."
            showOverlayFocus()
        }
    }

    private var netRetries = 0
    // Reprise automatique (voir Recovery)
    private var linkRefreshed = false
    private var started = false
    private var stalled = 0
    private var healthy = 0
    private var bufferedAt = -1L
    private var recovering: Job? = null
    /** Dès que le téléchargement faiblit, la liste des autres sources est préparée : le relais est alors presque immédiat. */
    private val retry = RetryPolicy { runOnUiThread { prepareRelay() } }
    private var relayJob: Job? = null
    private fun prepareRelay() {
        if (!started || req.live || sourceList != null || relayJob?.isActive == true) return
        val r = req
        relayJob = lifecycleScope.launch { val l = TvSources.load(r); if (r.videoId == req.videoId && sourceList == null && l.isNotEmpty()) sourceList = l }
    }
    /** Un incident passager (décodeur, son) a déjà été rattrapé il y a peu. */
    private var hiccup = false
    /** Cette source-ci a déjà affiché le film (contrairement à [started], qui vaut pour toutes). */
    private var playedHere = false
    /** Le petit message affiché est celui d'une reprise : il part dès que l'image revient. */
    private var noticed = false
    private fun notice(msg: String) { noticed = true; nextUp = NextUp(msg, loading = true) }
    /** Où reprendre : jamais au début si le lecteur n'a pas encore eu le temps de se placer. */
    private fun here(): Long = player.currentPosition.let { if (it > 0) it else req.startPosition }
    private val triedUrls = HashSet<String>()

    /** Coupure, lien expiré ou source muette : reconnexion, puis lien neuf, puis source suivante ; message seulement si rien n'a marché. */
    private fun recover(http: Int?) {
        if (recovering?.isActive == true || isFinishing) return
        val at = here()
        val failed = req
        recovering = lifecycleScope.launch {
            // Plus d'Internet du tout : aucune source ne marchera, on attend qu'il revienne et on reprend au même endroit
            if (http == null && !TvSources.online()) {
                player.stop(); watchdog.removeCallbacks(stuck)
                if (!TvSources.awaitOnline { if (!noticed) notice("Pas de connexion Internet. Le film reprendra tout seul…") }) { sourceFailed("Internet ne répond plus. Vérifie ta connexion, puis réessaie."); return@launch }
                netRetries = 0
            }
            when (Recovery.next(http, started, failed.auto, netRetries, linkRefreshed, triedUrls.size, failed.live)) {
                Recovery.Step.Reconnect -> {
                    if (started && netRetries > 0) notice("Connexion perdue, reprise au même endroit…")
                    delay(Recovery.reconnectDelayMs(netRetries)); netRetries++
                    if (req !== failed) return@launch
                    player.stop(); player.seekTo(at); player.prepare() // pause conservée si l'utilisateur a mis en pause
                    watchdog.removeCallbacks(stuck); watchdog.postDelayed(stuck, 25_000)
                }
                Recovery.Step.RefreshLink -> {
                    linkRefreshed = true; watchdog.removeCallbacks(stuck); player.stop()
                    notice("Reconnexion à la source…")
                    // Seul l'add-on de cette source est redemandé : bien plus rapide
                    val same = Recovery.sameFile(failed, TvSources.load(failed, onlyAddon = failed.addonName))
                    if (req !== failed) return@launch
                    if (same != null) reload(TvSources.switched(failed, same, at).copy(auto = failed.auto)) else if (!failed.live && Recovery.canSwitch(started, failed.auto, triedUrls.size)) nextOrFail(failed, sourceList ?: TvSources.load(failed).also { sourceList = it }, at)
                    else sourceFailed()
                }
                Recovery.Step.NextSource -> {
                    watchdog.removeCallbacks(stuck); player.stop()
                    notice(if (started) "Cette source ne répond plus, une autre prend le relais au même endroit…" else "Cette source ne répond pas, essai de la suivante…")
                    relayJob?.join()
                    val list = sourceList ?: TvSources.load(failed)
                    if (req !== failed) return@launch
                    sourceList = list
                    nextOrFail(failed, list, at)
                }
                Recovery.Step.GiveUp -> sourceFailed()
            }
        }
    }

    private fun nextOrFail(failed: PlayRequest, list: List<StreamItem>, at: Long) {
        triedUrls += failed.url
        val next = Recovery.nextSource(list, triedUrls, TvSources.langOf(failed, list), TvSources::lang)
        if (next == null) { sourceFailed(); return }
        reload(TvSources.switched(failed, next, at).copy(auto = true))
        // Source de relais : si elle ne répond pas non plus, on passe directement à la suivante au lieu d'insister
        if (started) { netRetries = Recovery.MAX_RECONNECT; linkRefreshed = true }
        Tvo.store.saveLastStream(failed.videoId, next)
    }

    private fun reload(r: PlayRequest) {
        val wantsPlay = player.playWhenReady
        val tries = HashSet(triedUrls); val refreshed = linkRefreshed && r.sourceName == req.sourceName
        val was = started; val note = nextUp.takeIf { noticed }
        load(r)
        // Le film avait commencé : il reste « commencé » avec le nouveau lien, sinon la coupure suivante finirait en message d'erreur
        triedUrls += tries; linkRefreshed = refreshed; started = was; player.playWhenReady = wantsPlay
        if (note != null) { nextUp = note; noticed = true }
    }

    private fun sourceFailed(msg: String = "La source ne répond pas. Essaie une autre source.") {
        watchdog.removeCallbacks(stuck); player.stop(); nextUp = null; noticed = false
        Tvo.store.clearLastStream(req.videoId)
        error = msg
        showOverlayFocus()
    }

    /** Toutes les 5 s : image figée alors que rien n'arrive plus (10 s) = reconnexion ; 30 s de lecture normale = compteurs remis à zéro. */
    private fun checkStall() {
        if (player.isPlaying) {
            started = true; stalled = 0
            if (++healthy >= 6) { netRetries = 0; linkRefreshed = false; hiccup = false }
            if (healthy >= 36) triedUrls.clear() // 3 minutes sans souci : tout repart de zéro
            return
        }
        healthy = 0
        val b = player.bufferedPosition
        if (started && player.playbackState == Player.STATE_BUFFERING && player.playWhenReady && b == bufferedAt) {
            if (++stalled >= 2) {
                // Serveur muet : une seule reconnexion, puis on passe à la suite
                stalled = 0; if (netRetries > 0) netRetries = Recovery.MAX_RECONNECT; recover(null)
            }
        } else stalled = 0
        bufferedAt = b
    }

    private val frozen = FrozenVideo()

    /** Toutes les 2 s : le son avance mais plus aucune image n'arrive (décodeur 4K bloqué). */
    private fun checkFrozen() {
        val c = player.videoDecoderCounters?.also { it.ensureUpdated() }
        val watching = c != null && player.isPlaying && player.videoFormat != null && error == null && recovering?.isActive != true
        when (frozen.check(watching, c?.renderedOutputBufferCount ?: 0, c?.droppedBufferCount ?: 0, android.os.SystemClock.elapsedRealtime())) {
            FrozenVideo.Step.None -> Unit
            FrozenVideo.Step.Restart -> restartVideo()
            FrozenVideo.Step.Lighter -> lighterSource()
        }
    }

    /** Arrêter puis repréparer libère le décodeur bloqué et en ouvre un neuf, une seconde avant l'endroit figé. */
    private fun restartVideo() {
        val at = (player.currentPosition - 1_000).coerceAtLeast(0)
        player.stop(); player.seekTo(at); player.prepare()
        watchdog.removeCallbacks(stuck); watchdog.postDelayed(stuck, 25_000)
    }

    /** Pas de 4K dans TVO : l'image se fige sur la télé. */
    private fun isUhd() = !req.live && (player.videoFormat?.width ?: 0) >= 2500

    /** La télé ne suit pas cette source : même film, même langue, qualité en dessous, au même endroit. */
    private fun lighterSource() {
        val failed = req
        val f = player.videoFormat
        val quality = when { f == null -> 4; f.width >= 2500 -> 4; f.width >= 1800 -> 3; else -> 2 }
        val at = player.currentPosition
        recovering = lifecycleScope.launch {
            player.pause()
            val uhd = isUhd()
            nextUp = NextUp(if (uhd) "Version 4K : passage en 1080p…" else "Ta télé a du mal avec cette version, passage à une version plus légère…", loading = true)
            val list = sourceList ?: TvSources.load(failed)
            if (req !== failed) return@launch
            sourceList = list
            val lang = list.firstOrNull { it.url == failed.url }?.let(TvSources::lang)
                ?: TvSources.lang(StreamItem(failed.addonName.orEmpty(), failed.sourceName.orEmpty(), "", failed.url, null, null, emptyMap(), emptyList(), null, 0))
            val pick = Recovery.lighterSource(list, failed.url, quality, lang, TvSources::lang)
            if (pick == null && uhd) {
                player.stop(); nextUp = null; Tvo.store.clearLastStream(failed.videoId)
                error = "Cette source est en 4K, que TVO ne lit pas. Choisis une autre source."
                showOverlayFocus(); return@launch
            }
            player.playWhenReady = lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) // jamais de son si on a quitté l'écran entre-temps
            if (pick == null) { nextUp = null; restartVideo(); return@launch }
            reload(TvSources.switched(failed, pick, at).copy(auto = true))
            Tvo.store.saveLastStream(failed.videoId, pick)
        }
    }

    private fun load(r: PlayRequest) {
        if (::req.isInitialized && r.videoId != req.videoId) sourceList = null
        req = r; netRetries = 0; frPicked = false
        recovering?.cancel(); recovering = null
        linkRefreshed = false; started = r.started; stalled = 0; healthy = 0; triedUrls.clear(); triedUrls += r.tried; frozen.reset()
        hiccup = false; noticed = false; playedHere = false
        if (::player.isInitialized) player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().clearOverridesOfType(C.TRACK_TYPE_AUDIO).build()
        error = null; nextUp = null; nextDismissed = false
        watchdog.removeCallbacks(stuck); watchdog.postDelayed(stuck, 25_000)
        val dsf = OkHttpDataSource.Factory(PlaybackHttp.client).setUserAgent(r.headers["User-Agent"] ?: USER_AGENT)
            .setDefaultRequestProperties(r.headers.filterKeys { it != "User-Agent" })
        val subs = r.subtitles.map { s ->
            MediaItem.SubtitleConfiguration.Builder(Uri.parse(s.url))
                .setMimeType(subtitleMime(s.url))
                .setLanguage(s.lang)
                .setLabel(langLabel(s.lang))
                .setSelectionFlags(0)
                .build()
        }
        val item = MediaItem.Builder()
            .setUri(r.url)
            .setSubtitleConfigurations(subs)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(r.title).build())
            .build()
        player.setMediaSource(DefaultMediaSourceFactory(dsf).setLoadErrorHandlingPolicy(retry).createMediaSource(item))
        if (r.startPosition > 0) player.seekTo(r.startPosition)
        player.prepare()
        player.playWhenReady = true
        progressJob?.cancel()
        progressJob = lifecycleScope.launch {
            var tick = 0
            while (isActive) {
                delay(1_000); tick++
                retry.cushion = player.totalBufferedDuration > 3_000
                if (tick % 2 == 0) checkFrozen()
                if (tick % 5 == 0) { saveProgress(); checkNextUp(); checkStall() }
            }
        }
        playerView.requestFocus()
    }

    private fun subtitleMime(url: String): String {
        val u = url.lowercase().substringBefore('?')
        return when {
            u.endsWith(".vtt") -> MimeTypes.TEXT_VTT
            u.endsWith(".ass") || u.endsWith(".ssa") -> MimeTypes.TEXT_SSA
            u.endsWith(".ttml") || u.endsWith(".xml") -> MimeTypes.APPLICATION_TTML
            else -> MimeTypes.APPLICATION_SUBRIP
        }
    }

    private fun saveProgress(finished: Boolean = false) {
        val dur = player.duration
        if (dur == C.TIME_UNSET || dur <= 0) return
        val pos = if (finished) dur else player.currentPosition
        Tvo.store.saveProgress(
            req.profileId,
            Progress(req.videoId, req.metaId, req.type, req.title, req.poster, req.background, req.season, req.episode,
                req.episodeTitle, pos, dur, System.currentTimeMillis()),
        )
    }

    // ------------------------------------------------------------ next episode

    private fun checkNextUp() {
        if (req.type != "series" || nextUp != null || nextDismissed) return
        val dur = player.duration
        if (dur == C.TIME_UNSET || dur <= 0) return
        if (dur - player.currentPosition in 1..30_000) {
            nextUp = NextUp("Épisode suivant")
            showOverlayFocus()
        }
    }

    private fun onEnded() {
        saveProgress(finished = true)
        if (req.type == "series" && !nextDismissed) playNext() else finish()
    }

    private fun showOverlayFocus() {
        overlayView.requestFocus()
    }

    private fun playNext() {
        nextUp = NextUp("Recherche de l'épisode suivant…", loading = true)
        lifecycleScope.launch {
            saveProgress(finished = true)
            val addons = Tvo.store.allowed(Tvo.store.addons.value)
            val meta = Tvo.client.meta(addons, req.type, req.metaId)
            val eps = meta?.episodes ?: emptyList()
            val idx = eps.indexOfFirst { it.id == req.videoId }
            val next = eps.getOrNull(idx + 1)
            if (meta == null || next == null) { finish(); return@launch }
            playEpisode(next, meta.preview.name)
        }
    }

    /** Lance un épisode choisi (épisode suivant ou menu Épisodes) sans quitter le lecteur. */
    private fun playEpisode(next: app.tvo.tv.data.Video, showName: String) {
        nextUp = NextUp("Recherche de la source…", loading = true)
        lifecycleScope.launch {
            val d = player.duration
            saveProgress(finished = d > 0 && d - player.currentPosition < 120_000)
            val addons = Tvo.store.allowed(Tvo.store.addons.value)
            val all = Tvo.client.streamsWithin(20_000, addons, req.type, next.id)
            val playable = all.filter { it.url != null }
            val pick: StreamItem? = playable.firstOrNull { req.bingeGroup != null && it.bingeGroup == req.bingeGroup }
                ?: playable.filter { it.addonName == req.addonName }.maxByOrNull { it.quality }
                ?: playable.maxByOrNull { it.quality }
            if (pick?.url == null) {
                nextUp = null
                error = "Aucune source trouvée pour l'épisode suivant."
                showOverlayFocus()
                return@launch
            }
            if (Tvo.store.externalPlayer.value) { openExternal(this@PlayerActivity, Uri.parse(pick.url), showName); finish(); return@launch }
            val subs = runCatching { Tvo.client.subtitles(addons, req.type, next.id) }.getOrDefault(emptyList())
            load(req.copy(
                url = pick.url, headers = pick.headers,
                subtitles = (pick.subtitles + subs).distinctBy { it.url }.take(40),
                videoId = next.id, season = next.season, episode = next.episode, episodeTitle = next.title,
                subtitle = "S${next.season} : É${next.episode} · ${next.title}",
                startPosition = 0, bingeGroup = pick.bingeGroup, addonName = pick.addonName, sourceName = pick.name + pick.title, auto = true, tried = emptyList(), started = false,
            ))
        }
    }

    // ------------------------------------------------------------ overlayView UI

    @Composable
    private fun Overlay() {
        Box(Modifier.fillMaxSize()) {
            AnimatedVisibility(controllerVisible && error == null && !anyPanel, enter = fadeIn(), exit = fadeOut()) { Controls() }
            // Heure actuelle et heure de fin (vitesse comprise), en haut à droite, mises à jour chaque seconde
            AnimatedVisibility(controllerVisible && error == null && !anyPanel, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopEnd)) {
                var tick by remember { mutableStateOf(0L) }
                LaunchedEffect(Unit) { while (true) { tick = System.currentTimeMillis(); delay(1000) } }
                val fmt = remember { SimpleDateFormat("HH:mm", Locale.FRANCE) }
                val now = if (tick > 0) tick else System.currentTimeMillis()
                val remaining = (player.duration - player.currentPosition).takeIf { player.duration > 0 }?.let { (it / player.playbackParameters.speed).toLong() }
                Column(Modifier.padding(top = 28.dp, end = 48.dp), horizontalAlignment = Alignment.End) {
                    Text(fmt.format(Date(now)), fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    if (remaining != null) Text("Fin à ${fmt.format(Date(now + remaining))}", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TvoColors.Cyan)
                }
            }
            seekFlash?.let { f ->
                LaunchedEffect(seekFlashId) { delay(900); seekFlash = null }
                Box(Modifier.align(Alignment.Center).clip(RoundedCornerShape(16.dp)).background(Color(0xAA000000)).padding(horizontal = 26.dp, vertical = 14.dp)) {
                    Text(f, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
            if (options) OptionsPanel()
            if (audioMenu) AudioPanel()
            if (subsMenu) SubsPanel()
            if (episodesMenu) EpisodesPanel()
            if (sourcesMenu) SourcesPanel()
            nextUp?.let { n -> NextUpCard(n) }
            error?.let { ErrorCard(it) }
        }
    }

    // ------------------------------------------------------------ options (audio, sous-titres, format, vitesse)

    private data class TrackChoice(val label: String, val group: androidx.media3.common.TrackGroup?, val index: Int, val selected: Boolean, val lang: String = "", val ui: TrackUi)

    private fun trackChoices(type: Int): List<TrackChoice> {
        val out = mutableListOf<TrackChoice>()
        player.currentTracks.groups.filter { it.type == type }.forEach { g ->
            for (i in 0 until g.length) {
                if (!g.isTrackSupported(i)) continue
                val f = g.getTrackFormat(i)
                val code = f.language.orEmpty(); val raw = f.label.orEmpty(); val l = raw.lowercase()
                val on = g.isTrackSelected(i)
                val ui = if (type == C.TRACK_TYPE_AUDIO) {
                    val tags = listOfNotNull(codecName(f.sampleMimeType),
                        when { f.channelCount >= 8 -> "7.1"; f.channelCount >= 6 -> "5.1"; f.channelCount == 2 -> "Stéréo"; f.channelCount == 1 -> "Mono"; else -> null },
                        if (f.roleFlags and C.ROLE_FLAG_DESCRIBES_VIDEO != 0 || "audiodesc" in l) "Audiodescription" else null,
                        if ("comment" in l) "Commentaires" else null)
                    TrackUi(TrackNames.language(code, raw), TrackNames.audio(code, raw), tags.joinToString("  ·  "), on)
                } else {
                    val forced = f.selectionFlags and C.SELECTION_FLAG_FORCED != 0 || "forc" in l
                    val sdh = f.roleFlags and (C.ROLE_FLAG_DESCRIBES_MUSIC_AND_SOUND or C.ROLE_FLAG_CAPTION) != 0 || "sdh" in l || "malentend" in l
                    // Fichier + sous-titres ajoutés : les pistes du film portent le numéro 0 (« 0:3 »), les ajoutées 1, 2…
                    val added = (f.id?.takeIf { ":" in it }?.substringBefore(':')?.toIntOrNull() ?: 0) > 0
                    TrackUi(TrackNames.language(code, raw), if (forced) "Forcés" else if (sdh) "Malentendants" else "Complets",
                        (if (forced) "Seulement les passages en langue étrangère" else if (sdh) "Paroles et sons" else "Toutes les paroles") + "  ·  " + (if (added) "en ligne" else "dans le film"), on, forced, sdh)
                }
                out += TrackChoice(ui.title, g.mediaTrackGroup, i, on, code, ui)
            }
        }
        // Français d'abord, puis anglais, puis le reste
        val sorted = out.sortedWith(compareBy({ c -> when (c.ui.lang) { "Français" -> 0; "Anglais" -> 1; else -> 2 } }, { it.ui.lang }))
        return TrackNames.number(sorted.map { it.ui }).mapIndexed { i, u -> sorted[i].copy(label = u.title, ui = u) }
    }

    private fun codecName(m: String?): String? = when {
        m == null -> null
        "eac3" in m || "ec-3" in m -> "Dolby Digital Plus"; "ac3" in m || "ac-3" in m -> "Dolby Digital"
        "truehd" in m -> "Dolby TrueHD"; "dts" in m -> "DTS"; "aac" in m || "mp4a" in m -> "AAC"; "opus" in m -> "Opus"; "mpeg" in m -> "MP3"
        else -> null
    }

    private var subSize by mutableStateOf(1f)
    private var subBox by mutableStateOf(false)
    private var subEdge = 0
    private var subPos = 1
    private var subColor by mutableIntStateOf(android.graphics.Color.WHITE)
    private fun applySubStyle() {
        val sv = playerView.subtitleView ?: return
        sv.setFractionalTextSize(androidx.media3.ui.SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * subSize)
        sv.setBottomPaddingFraction(floatArrayOf(0.0f, 0.08f, 0.16f, 0.26f)[subPos.coerceIn(0, 3)])
        sv.setStyle(androidx.media3.ui.CaptionStyleCompat(subColor,
            if (subBox) 0xB3000000.toInt() else android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT,
            if (subBox || subEdge == 2) androidx.media3.ui.CaptionStyleCompat.EDGE_TYPE_NONE else if (subEdge == 1) androidx.media3.ui.CaptionStyleCompat.EDGE_TYPE_OUTLINE else androidx.media3.ui.CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
            android.graphics.Color.BLACK, null))
        getSharedPreferences("tvo_ui", MODE_PRIVATE).edit().putFloat("sub_size", subSize).putBoolean("sub_box", subBox).putInt("sub_color", subColor).apply()
    }

    private fun selectTrack(type: Int, c: TrackChoice?) {
        val b = player.trackSelectionParameters.buildUpon()
        if (c?.group == null) b.setTrackTypeDisabled(type, true)
        else b.setTrackTypeDisabled(type, false).setOverrideForType(androidx.media3.common.TrackSelectionOverride(c.group, c.index))
        player.trackSelectionParameters = b.build()
    }

    private val resizeModes = listOf(
        "Ajuster" to androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT,
        "Remplir l'écran" to androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
        "Étirer" to androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FILL,
    )

    private fun showControls() { controllerVisible = true; ctrlTick++; overlayView.requestFocus() }
    private fun hideControls() { controllerVisible = false; playerView.requestFocus() }
    private fun openOptions() { hideControls(); options = true; overlayView.requestFocus() }
    private fun openAudio() { hideControls(); audioMenu = true; overlayView.requestFocus() }
    private fun openSubs() { hideControls(); subsMenu = true; overlayView.requestFocus() }
    private fun closePanels() { audioMenu = false; subsMenu = false; sourcesMenu = false; showControls()
        failedMsg?.let { failedMsg = null; hideControls(); error = it; showOverlayFocus() } // panneau Sources ouvert depuis le message, refermé sans choisir
    }
    private var failedMsg: String? = null
    /** Après l'échec de tout le reste : on recommence de zéro, au même endroit. */
    private fun retryNow() { val was = started; load(req.copy(startPosition = here(), tried = emptyList())); started = was }
    /** Sources : les autres liens du même film / épisode, pour changer sans quitter le lecteur (reprise au même endroit). */
    private fun openSources() {
        hideControls(); sourcesMenu = true; overlayView.requestFocus()
        if (sourceList != null) return
        lifecycleScope.launch { sourceList = TvSources.load(req) }
    }
    private fun switchSource(s: StreamItem) {
        val u = s.url ?: return
        sourcesMenu = false
        if (failedMsg != null) { failedMsg = null; if (u == req.url) { retryNow(); return } }
        if (u == req.url) { showControls(); return }
        load(TvSources.switched(req, s, here()))
        playerView.requestFocus()
    }

    @Composable
    private fun SourcesPanel() = SourcesPanelUi(sourceList, req.url) { switchSource(it) }

    private fun openEpisodes() { if (req.type != "series") return; hideControls(); episodesMenu = true; options = false; overlayView.requestFocus() }
    private fun closeEpisodes() { episodesMenu = false; showControls() }

    /** Menu Épisodes : panneau commun aux trois lecteurs de la télé. */
    @Composable
    private fun EpisodesPanel() {
        TvEpisodesPanel(req, onClose = { closeEpisodes() }) { ep, show -> closeEpisodes(); playEpisode(ep, show) }
    }
    private fun closeOptions() { options = false; showControls() }

    @Composable
    private fun OptionsPanel() {
        @Suppress("UNUSED_VARIABLE") val v = tracksVersion
        OptionsPanelUi(resizeModes.map { it.first }, resizeIdx, { resizeIdx = it; playerView.resizeMode = resizeModes[it].second }, speed) { speed = it; player.setPlaybackSpeed(it) }
    }

    private fun seekBy(ms: Long) {
        val dur = player.duration.takeIf { it > 0 } ?: return
        player.seekTo((player.currentPosition + ms).coerceIn(0, dur))
        seekFlash = (if (ms > 0) "+" else "−") + "${kotlin.math.abs(ms) / 1000} s"
        seekFlashId++
    }

    @Composable
    private fun NextUpCard(n: NextUp) {
        val fr = remember { FocusRequester() }
        var count by remember(n) { mutableIntStateOf(15) }
        if (!n.loading) LaunchedEffect(n) {
            while (count > 0) { delay(1000); count-- }
            playNext()
        }
        Box(Modifier.fillMaxSize().padding(48.dp), contentAlignment = Alignment.BottomEnd) {
            Column(Modifier.width(380.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xEE161622)).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (n.loading) n.label else "${n.label} dans $count s", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                if (!n.loading) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvoButton("Lire maintenant", { playNext() }, Modifier.focusRequester(fr), primary = true)
                    TvoButton("Annuler", { nextUp = null; nextDismissed = true; playerView.requestFocus() })
                }
            }
        }
        if (!n.loading) LaunchedEffect(n) { delay(100); runCatching { fr.requestFocus() } }
    }

    @Composable
    private fun ErrorCard(msg: String) {
        val fr = remember { FocusRequester() }
        Box(Modifier.fillMaxSize().background(Color(0xCC000000)), contentAlignment = Alignment.Center) {
            Column(Modifier.width(520.dp).clip(RoundedCornerShape(16.dp)).background(TvoColors.Surface).padding(28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Oups", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text(msg, fontSize = 16.sp, color = TvoColors.Muted)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvoButton("Réessayer", { retryNow() }, Modifier.focusRequester(fr), primary = true)
                    if (!req.live) TvoButton("Autre source", { failedMsg = msg; error = null; openSources() })
                    TvoButton("Retour", { finish() })
                }
            }
        }
        LaunchedEffect(msg) { delay(100); runCatching { fr.requestFocus() } }
    }


    // ------------------------------------------------------------ commandes façon Nuvio (barre en bas, icônes rondes)

    object PIcons {
        private fun icon(name: String, d: String) = androidx.compose.ui.graphics.vector.ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(
            pathData = androidx.compose.ui.graphics.vector.PathParser().parsePathString(d).toNodes(),
            fill = androidx.compose.ui.graphics.SolidColor(Color.Black)).build()
        val Cloud by lazy { icon("cloud", "M19.35,10.04C18.67,6.59 15.64,4 12,4 9.11,4 6.6,5.64 5.35,8.04 2.34,8.36 0,10.91 0,14c0,3.31 2.69,6 6,6h13c2.76,0 5,-2.24 5,-5 0,-2.64 -2.05,-4.78 -4.65,-4.96z") }
        val Pause by lazy { icon("pause", "M6,19h4V5H6v14zM14,5v14h4V5h-4z") }
        val Audio by lazy { icon("audio", "M3,9v6h4l5,5V4L7,9H3zM16.5,12c0,-1.77 -1.02,-3.29 -2.5,-4.03v8.05c1.48,-0.73 2.5,-2.25 2.5,-4.02zM14,3.23v2.06c2.89,0.86 5,3.54 5,6.71s-2.11,5.85 -5,6.71v2.06c4.01,-0.91 7,-4.49 7,-8.77s-2.99,-7.86 -7,-8.77z") }
        val Subs by lazy { icon("subs", "M19,4H5c-1.11,0 -2,0.9 -2,2v12c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2V6c0,-1.1 -0.9,-2 -2,-2zM11,11H9.5v-0.5h-2v3h2V13H11v1c0,0.55 -0.45,1 -1,1H7c-0.55,0 -1,-0.45 -1,-1v-4c0,-0.55 0.45,-1 1,-1h3c0.55,0 1,0.45 1,1v1zM18,11h-1.5v-0.5h-2v3h2V13H18v1c0,0.55 -0.45,1 -1,1h-3c-0.55,0 -1,-0.45 -1,-1v-4c0,-0.55 0.45,-1 1,-1h3c0.55,0 1,0.45 1,1v1z") }
        val More by lazy { icon("more", "M10,6L8.59,7.41 13.17,12l-4.58,4.59L10,18l6,-6z") }
    }

    private fun fmtTime(ms: Long): String {
        val t = (ms / 1000).coerceAtLeast(0); val h = t / 3600; val m = (t % 3600) / 60; val sec = t % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
    }

    @Composable
    private fun Controls() {
        val playFr = remember { FocusRequester() }
        var pos by remember { mutableStateOf(player.currentPosition) }
        var dur by remember { mutableStateOf(player.duration.coerceAtLeast(0)) }
        var playing by remember { mutableStateOf(player.isPlaying) }
        LaunchedEffect(Unit) { while (true) { pos = player.currentPosition; dur = player.duration.coerceAtLeast(0); playing = player.isPlaying; delay(400) } }
        LaunchedEffect(Unit) { delay(80); runCatching { playFr.requestFocus() } }
        // masque tout seul après 5 s sans appui (seulement pendant la lecture)
        LaunchedEffect(ctrlTick) { delay(5000); if (player.isPlaying && !anyPanel) hideControls() }
        var barFocused by remember { mutableStateOf(false) }
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(150.dp).background(Brush.verticalGradient(listOf(Color(0xB3000000), Color.Transparent))))
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000))))
                .padding(start = 52.dp, end = 52.dp, top = 70.dp, bottom = 36.dp)) {
                Text(req.title, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                req.subtitle?.let { Text(it, fontSize = 16.sp, color = Color(0xCCFFFFFF), maxLines = 1) }
                Spacer(Modifier.height(14.dp))
                // barre de progression (◀ ▶ quand elle est sélectionnée : ±10 s)
                val frac = if (dur > 0) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f
                Box(Modifier.fillMaxWidth().height(22.dp)
                    .onFocusChanged { barFocused = it.isFocused }
                    .onPreviewKeyEvent { e ->
                        if (e.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) when (e.nativeKeyEvent.keyCode) {
                            KeyEvent.KEYCODE_DPAD_LEFT -> { seekBy(if (e.nativeKeyEvent.repeatCount > 2) -30_000L else -10_000L); pos = player.currentPosition; true }
                            KeyEvent.KEYCODE_DPAD_RIGHT -> { seekBy(if (e.nativeKeyEvent.repeatCount > 2) 30_000L else 10_000L); pos = player.currentPosition; true }
                            else -> false
                        } else false
                    }.focusable(), contentAlignment = Alignment.CenterStart) {
                    val h = if (barFocused) 10.dp else 6.dp
                    Box(Modifier.fillMaxWidth().height(h).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.28f))) {
                        Box(Modifier.fillMaxWidth(frac).fillMaxHeight().background(TvoColors.Cyan))
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    CtlBtn(if (playing) PIcons.Pause else Icons.Filled.PlayArrow, if (playing) "Pause" else "Lecture", 58.dp, big = true, modifier = Modifier.focusRequester(playFr)) {
                        if (player.isPlaying) player.pause() else player.play(); playing = player.isPlaying; ctrlTick++ }
                    CtlBtn(PIcons.Subs, "Sous-titres") { openSubs() }
                    CtlBtn(PIcons.Audio, "Audio") { openAudio() }
                    if (!req.live) CtlBtn(PIcons.Cloud, "Sources") { openSources() }
                    if (req.type == "series") CtlBtn(Icons.AutoMirrored.Filled.List, "Épisodes") { openEpisodes() }
                    CtlBtn(PIcons.More, "Plus") { openOptions() }
                    Spacer(Modifier.weight(1f))
                    Text(if (dur > 0) "${fmtTime(pos)} / ${fmtTime(dur)}" else fmtTime(pos), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                }
            }
        }
    }

    // ------------------------------------------------------------ fenêtres Audio et Sous-titres (dessin : TrackPanels.kt)

    @Composable
    private fun AudioPanel() {
        @Suppress("UNUSED_VARIABLE") val v = tracksVersion
        val audio = trackChoices(C.TRACK_TYPE_AUDIO)
        AudioPanelUi(audio.map { it.ui }) { selectTrack(C.TRACK_TYPE_AUDIO, audio[it]); tracksVersion++ }
    }

    @Composable
    private fun SubsPanel() {
        @Suppress("UNUSED_VARIABLE") val v = tracksVersion
        val text = trackChoices(C.TRACK_TYPE_TEXT)
        val off = player.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT) || text.none { it.selected }
        SubsPanelUi(text.map { it.ui }, off, { selectTrack(C.TRACK_TYPE_TEXT, null); tracksVersion++ }, { selectTrack(C.TRACK_TYPE_TEXT, text[it]); tracksVersion++ },
            subSize, { subSize = it; applySubStyle() }, subBox, { subBox = it; applySubStyle() }, subColor, { subColor = it; applySubStyle() })
    }

    // ------------------------------------------------------------ lifecycle

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) ctrlTick++
        // Commandes cachées : ◀ ▶ avancent/reculent directement, tout autre bouton affiche les commandes (comme Nuvio).
        if (event.action == KeyEvent.ACTION_DOWN && !anyPanel && nextUp == null && error == null && !controllerVisible) {
            val step = if (event.repeatCount > 2) 30_000L else 10_000L
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT -> { seekBy(-step); return true }
                KeyEvent.KEYCODE_DPAD_RIGHT -> { seekBy(step); return true }
                KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_INFO -> { openOptions(); return true }
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_PAGE_DOWN -> { showControls(); return true }
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                    if (player.isPlaying) player.pause() else player.play()
                    showControls(); return true
                }
            }
        }
        if (event.action == KeyEvent.ACTION_DOWN && options && event.keyCode == KeyEvent.KEYCODE_MENU) { closeOptions(); return true }
        // Media keys always go to the player, even when an overlayView has focus.
        if (event.keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || event.keyCode == KeyEvent.KEYCODE_MEDIA_PLAY ||
            event.keyCode == KeyEvent.KEYCODE_MEDIA_PAUSE) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                when {
                    event.keyCode == KeyEvent.KEYCODE_MEDIA_PAUSE -> player.pause()
                    event.keyCode == KeyEvent.KEYCODE_MEDIA_PLAY -> player.play()
                    player.isPlaying -> player.pause()
                    else -> player.play()
                }
                showControls()
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onResume() { super.onResume(); app.tvo.tv.data.Sync.playbackActive = true }

    override fun onPause() {
        super.onPause()
        app.tvo.tv.data.Sync.playbackActive = false
        saveProgress()
        app.tvo.tv.data.Sync.syncInBackground()
        player.pause()
    }

    override fun onDestroy() {
        Afr.reset(this)
        watchdog.removeCallbacks(stuck)
        recovering?.cancel()
        progressJob?.cancel()
        if (::player.isInitialized) player.release()
        super.onDestroy()
    }
}
