package app.tvo.tv.player

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import androidx.tv.material3.Text
import app.tvo.tv.Tvo
import app.tvo.tv.data.PlayRequest
import app.tvo.tv.data.Progress
import app.tvo.tv.data.Sync
import app.tvo.tv.ui.Chip
import app.tvo.tv.ui.TvoButton
import app.tvo.tv.ui.TvoColors
import app.tvo.tv.ui.TvoTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

/**
 * Lecteur VLC intégré : lit ce qu'ExoPlayer ne sait pas lire (MKV avec DTS/TrueHD, RTSP de la Freebox, AVI, flux exotiques),
 * sans ouvrir d'autre appli.
 */
class VlcPlayerActivity : ComponentActivity() {

    companion object {
        private const val EXTRA = "req"
        fun start(ctx: Context, req: PlayRequest) {
            ctx.startActivity(Intent(ctx, VlcPlayerActivity::class.java).putExtra(EXTRA, Json.encodeToString(req)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private lateinit var libVlc: LibVLC
    private lateinit var mp: MediaPlayer
    private lateinit var overlayView: ComposeView
    private lateinit var req: PlayRequest
    private var saveJob: Job? = null

    private var uiVisible by mutableStateOf(true)
    private var options by mutableStateOf(false)
    private var episodes by mutableStateOf(false)
    private var error by mutableStateOf<String?>(null)
    private var position by mutableLongStateOf(0L)
    private var length by mutableLongStateOf(0L)
    private var playing by mutableStateOf(true)
    private var flash by mutableStateOf<String?>(null)
    private var flashId by mutableIntStateOf(0)
    private var scaleIdx by mutableIntStateOf(0)
    private var rate by mutableStateOf(1f)
    private var startApplied = false
    private var lastInput = System.currentTimeMillis()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Tvo.init(application)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        req = Json.decodeFromString(intent.getStringExtra(EXTRA) ?: run { finish(); return })

        libVlc = LibVLC(this, arrayListOf(
            "--network-caching=3000", "--file-caching=3000", "--audio-language=fr,fre,fra,en", "--http-reconnect",
            "--avcodec-skiploopfilter=1", "--avcodec-skip-frame=0", "--avcodec-skip-idct=0", "--avcodec-threads=0",
            "--deinterlace=0", "--audio-resampler=soxr", "--android-display-chroma=RV32", "--no-stats"))
        mp = MediaPlayer(libVlc)
        val vlcLayout = VLCVideoLayout(this)
        overlayView = ComposeView(this).apply { setContent { TvoTheme { Overlay() } } }
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(android.graphics.Color.BLACK)
            addView(vlcLayout as android.view.View, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            addView(overlayView, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        })
        mp.attachViews(vlcLayout, null, true, false)

        val media = Media(libVlc, Uri.parse(req.url)).apply {
            setHWDecoderEnabled(true, false)
            req.headers["User-Agent"]?.let { addOption(":http-user-agent=$it") }
            req.headers["Referer"]?.let { addOption(":http-referrer=$it") }
        }
        mp.media = media
        media.release()
        req.subtitles.take(20).forEach { s -> runCatching { mp.addSlave(org.videolan.libvlc.interfaces.IMedia.Slave.Type.Subtitle, Uri.parse(s.url), false) } }

        mp.setEventListener { e ->
            when (e.type) {
                MediaPlayer.Event.Playing -> {
                    runCatching { mp.currentVideoTrack?.let { t -> if (t.frameRateDen > 0) Afr.apply(this@VlcPlayerActivity, t.frameRateNum.toFloat() / t.frameRateDen) } }
                    playing = true
                    // Une piste nommée « French », « [French] », « VFF »… : la source est bien en français
                    runCatching {
                        val frTracks = mp.audioTracks?.filter { t -> t.id != -1 && Regex("french|fran[cç]ais|francophone|\\bvf[fqi2]?\\b|\\b(fre|fra|fr)\\b", RegexOption.IGNORE_CASE).containsMatchIn(t.name.orEmpty()) }.orEmpty()
                        if (frTracks.isNotEmpty()) {
                            Tvo.store.recordAudio(req.url, true)
                            // Choix automatique : France d'abord, VFQ (québécois) en dernier recours
                            val best = frTracks.sortedBy { Regex("vfq|qu[eé]b|canad", RegexOption.IGNORE_CASE).containsMatchIn(it.name.orEmpty()) }.first()
                            if (mp.audioTrack != best.id) mp.audioTrack = best.id
                        }
                    }
                    if ((getSharedPreferences("tvo_ui", MODE_PRIVATE).getString("sub_lang", "off") ?: "off") == "off") runCatching { mp.spuTrack = -1 }
                    if (!startApplied && req.startPosition > 0) { startApplied = true; mp.time = req.startPosition }
                }
                MediaPlayer.Event.Paused -> playing = false
                MediaPlayer.Event.LengthChanged -> length = mp.length
                MediaPlayer.Event.TimeChanged -> position = mp.time
                MediaPlayer.Event.EndReached ->
                    // VLC annonce aussi « fin » quand le réseau coupe ou que rien n'est lisible : loin de la vraie fin, on reprend au lieu de fermer et de marquer le film comme vu
                    if (length <= 0 || position < length - 60_000) recover("La source ne répond plus. Essaie une autre source.")
                    else { save(finished = true); NextEpisode.playOrFinish(this@VlcPlayerActivity, req) }
                MediaPlayer.Event.EncounteredError -> recover("Cette source ne peut pas être lue, même avec VLC. Essaie une autre source.")
            }
        }
        mp.play()

        saveJob = lifecycleScope.launch {
            while (isActive) {
                delay(5000)
                save()
                checkStall()
                if (System.currentTimeMillis() - lastInput > 5000 && playing && !options && !episodes) uiVisible = false
            }
        }
    }

    private var recovering = false
    private var playedTicks = 0
    private var stuckTicks = 0
    private var lastPos = -1L

    /** Coupure en plein film : on relance au même endroit au lieu d'un écran noir ou d'un film marqué « vu ». */
    private fun recover(message: String) {
        if (recovering || isFinishing || error != null) return
        recovering = true
        val at = maxOf(position, if (playedTicks > 0) 0L else req.startPosition)
        save()
        if (playedTicks > 0 || req.started) android.widget.Toast.makeText(this, "Connexion perdue, reprise…", android.widget.Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            val r = TvSources.afterCut(req, at, playedTicks > 0 || req.started, playedTicks >= 12)
            if (isFinishing) return@launch
            // Autre source : le lecteur habituel la prend en charge ; même fichier : on garde celui-ci
            if (r != null) { if (r.sourceName != req.sourceName) PlayerActivity.start(this@VlcPlayerActivity, r) else VlcPlayerActivity.start(this@VlcPlayerActivity, r); finish() }
            else { recovering = false; Tvo.store.clearLastStream(req.videoId); error = message }
        }
    }

    /** Toutes les 5 s : lecture demandée mais image figée depuis 30 s = reprise. */
    private fun checkStall() {
        // Rien n'est arrivé après 30 secondes : on ne reste pas sur un écran noir
        if (length <= 0 && position <= 0 && playedTicks == 0 && playing && error == null && !req.live) {
            if (++stuckTicks >= 6) { stuckTicks = 0; recover("La source ne répond pas. Essaie une autre source.") }
            return
        }
        if (length <= 0 || !playing || error != null) { stuckTicks = 0; lastPos = position; return }
        if (position != lastPos) { playedTicks++; stuckTicks = 0 }
        else if (playedTicks > 0 && ++stuckTicks >= 6) { stuckTicks = 0; recover("La source ne répond plus. Essaie une autre source.") }
        lastPos = position
    }

    private fun save(finished: Boolean = false) {
        val len = mp.length
        if (len <= 0) return
        Tvo.store.saveProgress(req.profileId, Progress(req.videoId, req.metaId, req.type, req.title, req.poster, req.background,
            req.season, req.episode, req.episodeTitle, if (finished) len else maxOf(mp.time, if (recovering) position else 0L), len, System.currentTimeMillis()))
    }

    private fun seekBy(ms: Long) {
        if (mp.length <= 0) return
        mp.time = (mp.time + ms).coerceIn(0, mp.length - 1000)
        flash = (if (ms > 0) "+" else "−") + "${kotlin.math.abs(ms) / 1000} s"; flashId++
    }

    private val scales = listOf(
        "Ajuster" to MediaPlayer.ScaleType.SURFACE_BEST_FIT,
        "Remplir l'écran" to MediaPlayer.ScaleType.SURFACE_FIT_SCREEN,
        "Étirer" to MediaPlayer.ScaleType.SURFACE_FILL,
    )

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            lastInput = System.currentTimeMillis()
            if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                // Retour : 1er appui = cacher les boutons, 2e appui = quitter
                when { episodes -> { episodes = false; return true }; options -> { options = false; return true }; uiVisible && error == null -> { uiVisible = false; return true }; else -> { save(); app.tvo.tv.data.Sync.syncInBackground(); finish(); return true } }
            }
            if (!options && !episodes && error == null) {
                val step = if (event.repeatCount > 2) 30_000L else 10_000L
                when (event.keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_MEDIA_REWIND -> { seekBy(-step); uiVisible = true; return true }
                    KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> { seekBy(step); uiVisible = true; return true }
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                        if (mp.isPlaying) mp.pause() else mp.play(); uiVisible = true; return true
                    }
                    KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_INFO -> { options = true; uiVisible = true; overlayView.requestFocus(); return true }
                    KeyEvent.KEYCODE_DPAD_DOWN -> { uiVisible = !uiVisible; return true }
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun fmt(ms: Long): String {
        val t = (ms / 1000).coerceAtLeast(0); val h = t / 3600; val m = (t % 3600) / 60; val s = t % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }

    @Composable
    private fun Overlay() {
        Box(Modifier.fillMaxSize()) {
            ExternalPlayerChrome(uiVisible && error == null, req.title, req.subtitle, position, length, rate, playing, live = req.live,
                onPlayPause = { if (mp.isPlaying) mp.pause() else mp.play(); uiVisible = true },
                onOptions = { options = true; uiVisible = true; overlayView.requestFocus() },
                series = req.type == "series",
                onEpisodes = { episodes = true; uiVisible = true; overlayView.requestFocus() })
            flash?.let { f ->
                LaunchedEffect(flashId) { delay(900); flash = null }
                Box(Modifier.align(Alignment.Center).clip(RoundedCornerShape(16.dp)).background(Color(0xAA000000)).padding(horizontal = 26.dp, vertical = 14.dp)) {
                    Text(f, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
            if (options) Options()
            if (episodes) TvEpisodesPanel(req, onClose = { episodes = false; overlayView.requestFocus() }) { ep, _ ->
                episodes = false; save(); NextEpisode.play(this@VlcPlayerActivity, req, ep)
            }
            error?.let { msg ->
                val fr = remember { FocusRequester() }
                Box(Modifier.fillMaxSize().background(Color(0xCC000000)), contentAlignment = Alignment.Center) {
                    Column(Modifier.width(520.dp).clip(RoundedCornerShape(16.dp)).background(TvoColors.Surface).padding(28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("Lecture impossible", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text(msg, fontSize = 16.sp, color = TvoColors.Muted)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (android.os.Build.VERSION.SDK_INT >= 26 && !MpvGuard.broken(this@VlcPlayerActivity)) TvoButton("Essayer avec MPV", { MpvPlayerActivity.start(this@VlcPlayerActivity, req.copy(startPosition = maxOf(position, req.startPosition))); finish() }, Modifier.focusRequester(fr), primary = true)
                            TvoButton("Retour", { finish() }, if (android.os.Build.VERSION.SDK_INT >= 26) Modifier else Modifier.focusRequester(fr))
                        }
                    }
                }
                LaunchedEffect(msg) { delay(100); runCatching { fr.requestFocus() } }
            }
        }
    }

    @Composable
    private fun Options() {
        val fr = remember { FocusRequester() }
        var v by remember { mutableIntStateOf(0) }
        val audio = remember(v) { mp.audioTracks?.toList() ?: emptyList() }
        val subs = remember(v) { mp.spuTracks?.toList() ?: emptyList() }
        PlayerSidePanel("Options de lecture", "Audio, sous-titres, sources et image", 600.dp) {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
                if (req.type == "series") item { TvoButton("Épisodes", { options = false; episodes = true }, primary = true) }
                item { PanelSection("Audio") }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(audio.size) { i -> val t = audio[i]
                            Chip(t.name, mp.audioTrack == t.id, { mp.audioTrack = t.id; v++ }, if (i == 0) Modifier.focusRequester(fr) else Modifier) }
                    }
                }
                // Sources : changer de lien sans quitter (reprise au même endroit)
                if (req.type != "tv" && req.type != "channel") {
                    item { PanelSection("Sources") }
                    item {
                        var list by remember { mutableStateOf<List<app.tvo.tv.data.StreamItem>?>(null) }
                        LaunchedEffect(Unit) { list = TvSources.load(req) }
                        val l = list
                        if (l == null) Text("Recherche des sources…", color = TvoColors.Muted, fontSize = 14.sp)
                        else if (l.isEmpty()) Text("Aucune autre source", color = TvoColors.Muted, fontSize = 14.sp)
                        else LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(l.size) { i -> val st = l[i]
                                Chip(TvSources.label(st), st.url == req.url, {
                                    if (st.url != req.url) { save(); VlcPlayerActivity.start(this@VlcPlayerActivity, TvSources.switched(req, st, maxOf(position, 0L))); finish() }
                                }) }
                        }
                    }
                }
                item { PanelSection("Sous-titres") }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(subs.size) { i -> val t = subs[i]
                            Chip(if (t.id == -1) "Désactivés" else t.name, mp.spuTrack == t.id, { mp.spuTrack = t.id; v++ }) }
                        if (subs.isEmpty()) item { Text("Aucun", color = TvoColors.Muted, fontSize = 14.sp) }
                    }
                }
                item { PanelSection("Décalage des sous-titres") }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Chip("− 0,5 s", false, { mp.spuDelay = mp.spuDelay - 500_000; v++ })
                        Chip("− 0,1 s", false, { mp.spuDelay = mp.spuDelay - 100_000; v++ })
                        Text(if (v >= 0) "%+.1f s".format(java.util.Locale.FRANCE, mp.spuDelay / 1_000_000.0) else "", fontSize = 16.sp, color = Color.White)
                        Chip("+ 0,1 s", false, { mp.spuDelay = mp.spuDelay + 100_000; v++ })
                        Chip("+ 0,5 s", false, { mp.spuDelay = mp.spuDelay + 500_000; v++ })
                        Chip("À zéro", false, { mp.spuDelay = 0; v++ })
                    }
                }
                item { Text("Négatif : les sous-titres arrivent plus tôt. Positif : plus tard.", fontSize = 12.sp, color = TvoColors.Muted) }
                item { PanelSection("Format de l'image") }
                item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { scales.forEachIndexed { i, (l, sc) -> Chip(l, scaleIdx == i, { scaleIdx = i; mp.videoScale = sc }) } } }
                item { PanelSection("Vitesse") }
                item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { r -> Chip(if (r == 1f) "Normale" else "x${r.toString().removeSuffix(".0")}", rate == r, { rate = r; mp.rate = r }) } } }
                item { Spacer(Modifier.height(8.dp)); TvoButton("Fermer", { options = false }, primary = true) }
            }
        }
        LaunchedEffect(Unit) { delay(150); runCatching { fr.requestFocus() } }
    }

    override fun onResume() { super.onResume(); app.tvo.tv.data.Sync.playbackActive = true }

    override fun onPause() { super.onPause(); Sync.playbackActive = false; save(); mp.pause(); Sync.syncInBackground() }

    override fun onDestroy() {
        Afr.reset(this)
        saveJob?.cancel()
        runCatching { mp.stop(); mp.detachViews(); mp.release(); libVlc.release() }
        super.onDestroy()
    }
}
