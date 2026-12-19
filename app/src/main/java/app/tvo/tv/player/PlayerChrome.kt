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
 * Habillage des lecteurs VLC et MPV intégrés : même visuel que le lecteur TVO
 * (dégradés haut et bas, titre en bas à gauche, barre fine cyan, heure et heure de fin en haut à droite).
 */
@Composable
fun ExternalPlayerChrome(visible: Boolean, title: String, subtitle: String?, position: Long, length: Long, rate: Float, playing: Boolean) {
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
                } else Text("● En direct", fontSize = 14.sp, color = Color(0xFFFF5A5A))
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Hint(if (playing) "OK  Pause" else "OK  Lecture")
                    Hint("◀ ▶  ±10 s")
                    Hint("▲  Audio, sous-titres, format, vitesse")
                    Spacer(Modifier.weight(1f))
                    if (length > 0) Text("${fmtChrome(position)} / ${fmtChrome(length)}", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                }
            }
        }
    }
}

/**
 * Bouton « Passer le générique » / « Passer le résumé », commun aux trois lecteurs de la télé.
 * Visible seulement quand [SkipIntro] propose un saut ; l'appui de l'utilisateur fait avancer la lecture.
 * Le bouton prend la sélection quand il apparaît (comme la carte « Épisode suivant »).
 */
@Composable
fun SkipIntroButton(offer: SkipIntro.Offer?, onSkip: () -> Unit) {
    val fr = remember { androidx.compose.ui.focus.FocusRequester() }
    AnimatedVisibility(offer != null, enter = fadeIn(), exit = fadeOut()) {
        Box(Modifier.fillMaxSize().padding(end = 48.dp, bottom = 118.dp), contentAlignment = Alignment.BottomEnd) {
            app.tvo.tv.ui.TvoButton((offer?.label ?: "") + "  ⏩", onSkip, Modifier.focusRequester(fr), primary = true)
        }
    }
    LaunchedEffect(offer?.targetMs) {
        if (offer != null) { delay(120); runCatching { fr.requestFocus() } }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(Color(0xFF6D7691).copy(alpha = 0.40f)).padding(horizontal = 14.dp, vertical = 7.dp))
}

private fun fmtChrome(ms: Long): String {
    val t = (ms / 1000).coerceAtLeast(0); val h = t / 3600; val m = (t % 3600) / 60; val s = t % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
