package app.tvo.tv.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
 * (heure, heure de fin et titre en haut à gauche, anneau de lecture en pause, durées au-dessus de la barre aux couleurs du profil).
 */
@Composable
fun ExternalPlayerChrome(visible: Boolean, title: String, subtitle: String?, position: Long, length: Long, rate: Float, playing: Boolean) {
    AnimatedVisibility(visible, enter = fadeIn(), exit = fadeOut()) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(230.dp).background(Brush.verticalGradient(listOf(Color(0xB3000000), Color.Transparent))))
            // Haut gauche : heure, heure de fin, puis titre (même organisation que le lecteur du téléphone)
            var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
            LaunchedEffect(Unit) { while (true) { tick = System.currentTimeMillis(); delay(1000) } }
            val clock = remember { java.text.SimpleDateFormat("HH:mm", java.util.Locale.FRANCE) }
            Column(Modifier.align(Alignment.TopStart).padding(top = 28.dp, start = 52.dp, end = 52.dp)) {
                Text(clock.format(java.util.Date(tick)), fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
                if (length > 0) Text("Fin à ${clock.format(java.util.Date(tick + ((length - position) / (if (rate > 0f) rate else 1f)).toLong()))}",
                    fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Color(0xD9FFFFFF))
                Spacer(Modifier.height(12.dp))
                Text(title, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1)
                subtitle?.let { Text(it, fontSize = 18.sp, color = Color(0xE6FFFFFF), maxLines = 1) }
            }
            // Centre : anneau avec lecture quand la vidéo est en pause
            if (!playing) Box(Modifier.align(Alignment.Center).size(104.dp).clip(CircleShape).border(2.dp, Color.White.copy(alpha = 0.92f), CircleShape).background(Color(0x29000000)),
                contentAlignment = Alignment.Center) { Text("▶", fontSize = 42.sp, color = Color.White) }
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000))))
                .padding(start = 52.dp, end = 52.dp, top = 70.dp, bottom = 36.dp)) {
                if (length > 0) {
                    Row(Modifier.fillMaxWidth()) {
                        Text(fmtChrome(position), fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                        Spacer(Modifier.weight(1f))
                        Text(fmtChrome(length), fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                    }
                    Spacer(Modifier.height(6.dp))
                    val f = (position.toFloat() / length).coerceIn(0.002f, 0.998f)
                    Row(Modifier.fillMaxWidth().height(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(f).height(7.dp).clip(RoundedCornerShape(50)).background(TvoColors.Cyan))
                        Box(Modifier.size(20.dp).clip(CircleShape).background(Color.White))
                        Box(Modifier.weight(1f - f).height(7.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.32f)))
                    }
                } else Text("● En direct", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFFF5A5A))
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Hint(if (playing) "OK  Pause" else "OK  Lecture")
                    Hint("◀ ▶  ±10 s")
                    Hint("▲  Audio, sous-titres, format, vitesse, signaler un mauvais film")
                }
            }
        }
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
