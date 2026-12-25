package app.tvo.tv.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import app.tvo.tv.ui.TvoColors
import kotlinx.coroutines.delay

/**
 * Habillage des lecteurs VLC et MPV intégrés : LE MÊME visuel que le lecteur TVO principal
 * (décision de Denis le 19/12/2026 : un seul lecteur à l'écran, quel que soit le moteur) —
 * dégradés haut et bas, titre en bas à gauche, barre fine cyan, heure et heure de fin en haut
 * à droite, et gros boutons ronds en bas : lecture (blanc, 58 dp), puis sous-titres, audio,
 * sources, épisodes (séries) et options, tous branchés sur le panneau Options du lecteur
 * concerné. Les boutons ne prennent le focus que quand l'habillage est visible.
 */
@Composable
fun ExternalPlayerChrome(visible: Boolean, title: String, subtitle: String?, position: Long, length: Long, rate: Float, playing: Boolean,
    onPlayPause: () -> Unit = {}, onOptions: () -> Unit = {}, series: Boolean = false, onEpisodes: () -> Unit = {}, live: Boolean = false) {
    AnimatedVisibility(visible, enter = fadeIn(), exit = fadeOut()) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(150.dp).background(Brush.verticalGradient(listOf(Color(0xB3000000), Color.Transparent))))
            // Heure et heure de fin, comme dans le lecteur TVO
            var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
            LaunchedEffect(Unit) { while (true) { tick = System.currentTimeMillis(); delay(1000) } }
            val clock = remember { java.text.SimpleDateFormat("HH:mm", java.util.Locale.FRANCE) }
            Column(Modifier.align(Alignment.TopEnd).padding(top = 28.dp, end = 48.dp), horizontalAlignment = Alignment.End) {
                Text(clock.format(java.util.Date(tick)), fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
                if (length > 0) Text("Fin à ${clock.format(java.util.Date(tick + ((length - position) / (if (rate > 0f) rate else 1f)).toLong()))}",
                    fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TvoColors.Cyan)
            }
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000))))
                .padding(start = 52.dp, end = 52.dp, top = 70.dp, bottom = 36.dp)) {
                Text(title, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                subtitle?.let { Text(it, fontSize = 16.sp, color = Color(0xCCFFFFFF), maxLines = 1) }
                Spacer(Modifier.height(14.dp))
                if (length > 0) {
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.28f))) {
                        Box(Modifier.fillMaxWidth((position.toFloat() / length).coerceIn(0f, 1f)).fillMaxHeight().background(TvoColors.Cyan))
                    }
                } else if (live) Text("● En direct", fontSize = 14.sp, color = Color(0xFFFF5A5A))
                // Film ou épisode dont la durée n'est pas encore connue : ce n'est pas du direct
                else Text(if (position > 0) fmtChrome(position) else "Chargement…", fontSize = 14.sp, color = Color(0xCCFFFFFF))
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    val playFr = remember { androidx.compose.ui.focus.FocusRequester() }
                    LaunchedEffect(visible) { if (visible) { delay(80); runCatching { playFr.requestFocus() } } }
                    PlayerActivity.CtlBtn(if (playing) PlayerActivity.PIcons.Pause else androidx.compose.material.icons.Icons.Filled.PlayArrow,
                        if (playing) "Pause" else "Lecture", 58.dp, big = true, modifier = Modifier.focusRequester(playFr)) { onPlayPause() }
                    PlayerActivity.CtlBtn(PlayerActivity.PIcons.Subs, "Sous-titres") { onOptions() }
                    PlayerActivity.CtlBtn(PlayerActivity.PIcons.Audio, "Audio") { onOptions() }
                    PlayerActivity.CtlBtn(PlayerActivity.PIcons.Cloud, "Sources") { onOptions() }
                    if (series) PlayerActivity.CtlBtn(androidx.compose.material.icons.Icons.AutoMirrored.Filled.List, "Épisodes") { onEpisodes() }
                    PlayerActivity.CtlBtn(PlayerActivity.PIcons.More, "Plus") { onOptions() }
                    Spacer(Modifier.weight(1f))
                    if (length > 0) Text("${fmtChrome(position)} / ${fmtChrome(length)}", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                }
            }
        }
    }
}


private fun fmtChrome(ms: Long): String {
    val t = (ms / 1000).coerceAtLeast(0); val h = t / 3600; val m = (t % 3600) / 60; val s = t % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
