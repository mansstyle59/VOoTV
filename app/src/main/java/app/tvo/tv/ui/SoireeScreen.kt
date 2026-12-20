package app.tvo.tv.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import app.tvo.tv.Tvo
import app.tvo.tv.data.MetaPreview
import app.tvo.tv.data.Tmdb
import kotlinx.coroutines.launch

/**
 * « Quoi regarder ? » : un ou plusieurs genres + une durée maximale, et TVO propose 10 films
 * en petites cartes (TMDB, français d'abord). Un appui sur un film ouvre sa fiche,
 * comme partout ailleurs dans l'appli.
 */
private class Mood(val label: String, val sub: String, val genre: String, val c1: Color, val c2: Color, val adult: Boolean = false)

private val MOODS = listOf(
    Mood("Rire", "Comédie", "Comedy", Color(0xFFF59E0B), Color(0xFFEF4444)),
    Mood("En famille", "Pour tous", "Family", Color(0xFF22C55E), Color(0xFF0EA5E9)),
    Mood("Action", "Ça bouge", "Action", Color(0xFFEF4444), Color(0xFF7C3AED)),
    Mood("Romance", "À deux", "Romance", Color(0xFFEC4899), Color(0xFF8B5CF6)),
    Mood("Évasion", "Science-fiction", "Sci-Fi", Color(0xFF3B82F6), Color(0xFF06B6D4)),
    Mood("Dessins animés", "Animation", "Animation", Color(0xFF14B8A6), Color(0xFF84CC16)),
    Mood("Aventure", "En route", "Adventure", Color(0xFFF97316), Color(0xFFEAB308)),
    Mood("Frissons", "Thriller", "Thriller", Color(0xFF475569), Color(0xFF0F172A), adult = true),
)
private val KIDS_OK = setOf("Family", "Animation", "Comedy", "Adventure", "Fantasy")

@Composable
private fun MoodTile(m: Mood?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c1 = m?.c1 ?: Color(0xFF1D4ED8); val c2 = m?.c2 ?: Color(0xFF0EA5E9)
    Surface(
        onClick = onClick, modifier = modifier.width(205.dp).height(84.dp),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(20.dp)),
        colors = ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, focusedContainerColor = Color.Transparent),
        border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(3.dp, Color.White), shape = RoundedCornerShape(20.dp))),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
    ) {
        Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(c1, c2)), RoundedCornerShape(20.dp)).padding(horizontal = 16.dp, vertical = 12.dp), contentAlignment = Alignment.BottomStart) {
            Column {
                Text(m?.label ?: "Surprends-moi", fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1)
                Text(m?.sub ?: "Un film au hasard", fontSize = 13.sp, color = Color(0xE6FFFFFF), maxLines = 1)
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun SoireeScreen(nav: Nav) {
    val kidsMode = Tvo.store.currentProfile.value?.kids == true
    val genres = remember { if (kidsMode) listOf("Family", "Animation", "Comedy", "Adventure", "Fantasy") else Tmdb.MOVIE_GENRES.keys.toList() }
    val durations = remember { listOf(60 to "1 h max", 90 to "1 h 30 max", 120 to "2 h max", 150 to "2 h 30 max", 180 to "3 h max", null to "Peu importe") }
    var genresSel by remember { mutableStateOf(listOf(if (kidsMode) "Family" else "Comedy")) }
    var maxMin by remember { mutableStateOf<Int?>(120) }
    var results by remember { mutableStateOf<List<Pair<MetaPreview, Int?>>?>(null) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var round by remember { mutableStateOf(0) }
    var heroIdx by remember { mutableStateOf(0) }
    val heroFr = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val firstFr = remember { FocusRequester() }
    val goFr = remember { FocusRequester() }

    fun search(gs: List<String> = genresSel) {
        if (loading) return
        loading = true; failed = false
        scope.launch {
            val r = runCatching { Tmdb.soiree(gs, maxMin, kidsMode) }.getOrDefault(emptyList())
            results = r; failed = r.isEmpty(); loading = false; heroIdx = 0; round++
        }
    }

    Box(Modifier.fillMaxSize().padding(start = 48.dp, end = 48.dp, top = 8.dp, bottom = 32.dp)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Quoi regarder ?", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
            Text(if (kidsMode) "Choisis une envie : TVO te propose des films pour enfants." else "Dis-nous ton envie, TVO choisit pour toi.",
                fontSize = 17.sp, color = TvoColors.Muted)

            // Envies en un appui (comme « Scare me » / « Quelque chose de léger » chez Netflix)
            val moods = remember { MOODS.filter { !kidsMode || (it.genre in KIDS_OK && !it.adult) } }
            val pool = remember { if (kidsMode) KIDS_OK.toList() else MOODS.map { it.genre } }
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                moods.forEachIndexed { i, m ->
                    MoodTile(m, { genresSel = listOf(m.genre); search(listOf(m.genre)) }, if (i == 0) Modifier.focusRequester(firstFr) else Modifier)
                }
                MoodTile(null, { val g = pool.random(); genresSel = listOf(g); search(listOf(g)) })
            }

            Text("Durée maximale", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = TvoColors.Cyan)
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                durations.forEach { (v, label) -> Chip(label, maxMin == v, { maxMin = v }, big = true) }
            }
            if (loading) Text("Recherche…", fontSize = 16.sp, color = TvoColors.Muted)
            if (failed && !loading) Text("Aucun film trouvé. Essaie une autre envie ou une durée plus longue.", fontSize = 16.sp, color = TvoColors.Muted)

            val r = results
            if (r != null && r.isNotEmpty()) {
                val top = r[heroIdx % r.size]
                Text("Notre choix ce soir", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.Top) {
                    PosterCard(top.first, { nav.openMeta(top.first) }, width = 170.dp)
                    Column(Modifier.width(420.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(top.first.name, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = TvoColors.Text, maxLines = 2)
                        Text(listOfNotNull(
                            top.first.imdbRating?.takeIf { it.isNotBlank() && it != "0" && it != "0.0" }?.let { "★ $it" },
                            top.second?.let { if (it >= 60) "${it / 60} h ${"%02d".format(it % 60)}" else "$it min" },
                            top.first.releaseInfo,
                        ).joinToString(" · "), fontSize = 16.sp, color = TvoColors.Cyan)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 8.dp)) {
                            TvoButton("Voir la fiche", { nav.openMeta(top.first) }, Modifier.focusRequester(heroFr), primary = true)
                            TvoButton("Un autre film", { heroIdx = (heroIdx + 1) % r.size })
                        }
                    }
                }
                Text("Autres idées", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = TvoColors.Text)
                // Grille simple (pas de LazyVerticalGrid) : la page entière défile déjà,
                // une grille paresseuse imbriquée casserait le focus télécommande.
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    r.filter { it !== top }.chunked(5).forEach { rangee ->
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            rangee.forEach { (m, runtime) ->
                                Column(Modifier.width(150.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    PosterCard(m, { nav.openMeta(m) }, width = 150.dp)
                                    Text(m.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text, maxLines = 2)
                                    Text(listOfNotNull(
                                        m.imdbRating?.takeIf { it.isNotBlank() && it != "0" && it != "0.0" }?.let { "★ $it" },
                                        runtime?.let { if (it >= 60) "${it / 60} h ${"%02d".format(it % 60)}" else "$it min" },
                                        m.releaseInfo,
                                    ).joinToString(" · "), fontSize = 13.sp, color = TvoColors.Cyan)
                                }
                            }
                        }
                    }
                }
            }

            // Pour les envies précises : plusieurs genres à la fois
            Column(Modifier.fillMaxWidth().background(TvoColors.Surface, RoundedCornerShape(22.dp)).padding(horizontal = 24.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Ou mélange plusieurs genres", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TvoColors.Cyan)
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    genres.forEach { g ->
                        Chip(genreLabel(g), genresSel.contains(g), {
                            genresSel = if (genresSel.contains(g)) {
                                if (genresSel.size > 1) genresSel - g else genresSel
                            } else genresSel + g
                        }, big = true)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    TvoButton(if (loading) "Recherche…" else "Trouver 10 films", { search() }, Modifier.focusRequester(goFr), primary = true)
                    Text(genresSel.joinToString(", ") { genreLabel(it) } + " · " + (durations.firstOrNull { it.first == maxMin }?.second ?: ""),
                        fontSize = 15.sp, color = TvoColors.Muted, maxLines = 1)
                }
            }
            Spacer(Modifier.height(40.dp))
        }
    }
    LaunchedEffect(Unit) { runCatching { firstFr.requestFocus() } }
    LaunchedEffect(round) { if (round > 0) runCatching { heroFr.requestFocus() } }
}
