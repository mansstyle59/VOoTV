package app.tvo.tv.ui

import androidx.compose.foundation.background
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
    val scope = rememberCoroutineScope()
    val firstFr = remember { FocusRequester() }
    val goFr = remember { FocusRequester() }

    fun search() {
        if (loading) return
        loading = true; failed = false
        scope.launch {
            val r = runCatching { Tmdb.soiree(genresSel, maxMin, kidsMode) }.getOrDefault(emptyList())
            results = r; failed = r.isEmpty(); loading = false; round++
        }
    }

    Box(Modifier.fillMaxSize().padding(start = 48.dp, end = 48.dp, top = 8.dp, bottom = 32.dp)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Quoi regarder ?", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
            Text(if (kidsMode) "Choisis un ou plusieurs genres : TVO te propose 10 films pour enfants. Un appui sur un film ouvre sa fiche." else "Tu ne sais pas quoi regarder ? Choisis un ou plusieurs genres et une durée maximale : TVO te propose 10 films. Un appui sur un film ouvre sa fiche.",
                fontSize = 16.sp, color = TvoColors.Muted)

            // Panneau de choix : tous les genres visibles d'un coup (retour à la ligne, plus de défilement caché)
            Column(Modifier.fillMaxWidth().background(TvoColors.Surface, RoundedCornerShape(22.dp)).padding(horizontal = 24.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("1 · Genres", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TvoColors.Cyan)
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    genres.forEachIndexed { i, g ->
                        Chip(genreLabel(g), genresSel.contains(g), {
                            genresSel = if (genresSel.contains(g)) {
                                if (genresSel.size > 1) genresSel - g else genresSel
                            } else genresSel + g
                        }, if (i == 0) Modifier.focusRequester(firstFr) else Modifier, big = true)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text("2 · Durée maximale", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TvoColors.Cyan)
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    durations.forEach { (v, label) -> Chip(label, maxMin == v, { maxMin = v }, big = true) }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                TvoButton(if (loading) "Recherche…" else if (results == null) "Trouver 10 films" else "Autres films", { search() },
                    Modifier.focusRequester(goFr), primary = true)
                // Résumé du choix en cours, pour savoir ce qui sera cherché sans remonter
                Text(genresSel.joinToString(", ") { genreLabel(it) } + " · " + (durations.firstOrNull { it.first == maxMin }?.second ?: ""),
                    fontSize = 15.sp, color = TvoColors.Muted, maxLines = 1)
                if (failed && !loading) Text("Aucun film trouvé. Essaie un autre genre ou une durée plus longue.", fontSize = 15.sp, color = TvoColors.Muted)
            }

            val r = results
            if (r != null && r.isNotEmpty()) {
                Text("Tes 10 films", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = TvoColors.Text)
                // Grille simple (pas de LazyVerticalGrid) : la page entière défile déjà,
                // une grille paresseuse imbriquée casserait le focus télécommande.
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    r.chunked(5).forEach { rangee ->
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
            Spacer(Modifier.height(40.dp))
        }
    }
    LaunchedEffect(Unit) { runCatching { firstFr.requestFocus() } }
}
