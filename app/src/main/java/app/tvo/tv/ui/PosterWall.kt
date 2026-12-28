package app.tvo.tv.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import app.tvo.tv.data.Tmdb

/**
 * Mur d'affiches commun à l'ouverture de TVO et à « Qui regarde ? » : mêmes affiches, même place,
 * pour que les deux écrans s'enchaînent sans coupure. Les affiches de la fois d'avant sont gardées,
 * le mur est donc là dès l'ouverture, sans attendre Internet.
 */
object PosterWall {
    /** Bleu nuit en interface Grille, noir en Classique. */
    val Dark: Color get() = if (UiStyle.grid) TvoColors.Bg else Color(0xFF141414)
    val posters = mutableStateOf<List<String>>(emptyList())
    private const val KEY = "poster_wall"
    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences("tvo_ui", Context.MODE_PRIVATE)

    fun restore(ctx: Context) {
        if (posters.value.isNotEmpty()) return
        posters.value = prefs(ctx).getString(KEY, "").orEmpty().split('\n').filter { it.startsWith("http") }.shuffled().take(36)
    }

    /** Affiches de la semaine, pour la prochaine ouverture (ou tout de suite si le mur est vide). Pas de films d'horreur : les enfants voient cet écran. */
    suspend fun refresh(ctx: Context) {
        if (!Tmdb.enabled) return
        val fresh = (Tmdb.trending("movie") + Tmdb.trending("series"))
            .filter { m -> m.genres.none { it.contains("horreur", true) || it.contains("épouvante", true) } }
            .mapNotNull { it.poster?.replace("/w780/", "/w342/") }.distinct()
        if (fresh.size < 9) return
        prefs(ctx).edit().putString(KEY, fresh.joinToString("\n")).apply()
        if (posters.value.isEmpty()) posters.value = fresh.shuffled().take(36)
    }
}

/** Affiches nettes, inclinées, assombries, bords très noirs (décor seulement, non focusable). */
@Composable
fun PosterWallBackdrop(modifier: Modifier = Modifier) {
    val posters = PosterWall.posters.value
    if (posters.isEmpty()) return
    Box(modifier.fillMaxSize().clipToBounds()) {
        Column(Modifier.fillMaxSize().graphicsLayer { rotationZ = -9f; scaleX = 1.35f; scaleY = 1.35f; alpha = 0.55f },
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
            repeat(4) { r ->
                val row = (posters.drop(r * 9) + posters).take(9)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.wrapContentWidth(unbounded = true)) {
                    row.forEach { url ->
                        coil.compose.AsyncImage(model = url, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier.size(width = 150.dp, height = 225.dp).clip(RoundedCornerShape(6.dp)))
                    }
                }
            }
        }
        // Voile : très noir en haut et en bas, plus clair au milieu pour laisser voir les affiches
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(PosterWall.Dark, PosterWall.Dark.copy(alpha = 0.80f), PosterWall.Dark.copy(alpha = 0.40f), PosterWall.Dark.copy(alpha = 0.80f), PosterWall.Dark))))
    }
}
