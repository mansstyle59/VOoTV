package app.tvo.tv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import app.tvo.tv.Tvo
import app.tvo.tv.data.MetaPreview
import app.tvo.tv.data.Moods
import app.tvo.tv.data.Tmdb
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Une envie : une tuile colorée. [rule] nul = tuile spéciale (au hasard ou sur mesure). */
private class Mood(val label: String, val sub: String, val rule: Moods.Rule?, val icon: androidx.compose.ui.graphics.vector.ImageVector, val c1: Color, val c2: Color)

private val MOODS = listOf(
    Mood("Rire", "Comédies", Moods.LAUGH, KidsIcons.Smile, Color(0xFFF59E0B), Color(0xFFC2410C)),
    Mood("Peur", "Horreur", Moods.FEAR, KidsIcons.Ghost, Color(0xFF475569), Color(0xFF0F172A)),
    Mood("Suspense", "Thrillers", Moods.SUSPENSE, KidsIcons.Torch, Color(0xFF0F766E), Color(0xFF134E4A)),
    Mood("Action", "Ça bouge", Moods.ACTION, KidsIcons.Bolt, Color(0xFFDC2626), Color(0xFF6D28D9)),
    Mood("Romance", "À deux", Moods.ROMANCE, KidsIcons.Heart, Color(0xFFDB2777), Color(0xFF7C3AED)),
    Mood("Émotion", "Drames forts", Moods.EMOTION, KidsIcons.Drop, Color(0xFF4F46E5), Color(0xFF1E3A8A)),
    Mood("En famille", "Pour tous", Moods.FAMILY, KidsIcons.Home, Color(0xFF16A34A), Color(0xFF0369A1)),
    Mood("Dessins animés", "Animation", Moods.CARTOON, KidsIcons.Palette, Color(0xFF0D9488), Color(0xFF4D7C0F)),
    Mood("Aventure", "Partir loin", Moods.ADVENTURE, KidsIcons.Compass, Color(0xFFEA580C), Color(0xFFA16207)),
    Mood("Évasion", "Science-fiction", Moods.ESCAPE, KidsIcons.Rocket, Color(0xFF2563EB), Color(0xFF0E7490)),
)
private val KIDS_MOODS = listOf(
    Mood("Rire", "Comédies", Moods.KIDS_LAUGH, KidsIcons.Smile, Color(0xFFF59E0B), Color(0xFFC2410C)),
    Mood("En famille", "Pour tous", Moods.KIDS_FAMILY, KidsIcons.Home, Color(0xFF16A34A), Color(0xFF0369A1)),
    Mood("Dessins animés", "Animation", Moods.KIDS_CARTOON, KidsIcons.Palette, Color(0xFF0D9488), Color(0xFF4D7C0F)),
    Mood("Aventure", "En route", Moods.KIDS_ADVENTURE, KidsIcons.Compass, Color(0xFFEA580C), Color(0xFFA16207)),
    Mood("Magie", "Fantastique", Moods.KIDS_MAGIC, KidsIcons.Sparkle, Color(0xFF7C3AED), Color(0xFF1D4ED8)),
)
private val SURPRISE = Mood("Surprends-moi", "Au hasard", null, KidsIcons.Dice, Color(0xFF1D4ED8), Color(0xFF0EA5E9))
private val CUSTOM = Mood("Sur mesure", "À composer", null, KidsIcons.Tune, Color(0xFF334155), Color(0xFF64748B))

private const val SURPRISE_TITLE = "Surprise · "

private val DURATIONS = listOf(null to "Peu importe", 90 to "1 h 30 max", 120 to "2 h max", 150 to "2 h 30 max", 180 to "3 h max")

@Composable
private fun MoodTile(m: Mood, width: Dp, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Surface(
        onClick = onClick, modifier = modifier.width(width).height(124.dp),
        shape = ClickableSurfaceDefaults.shape(shape),
        colors = ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, focusedContainerColor = Color.Transparent),
        border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(3.dp, Color.White), shape = shape)),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
    ) {
        Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(m.c1, m.c2)), shape).padding(horizontal = 14.dp, vertical = 14.dp)) {
            androidx.tv.material3.Icon(m.icon, null, Modifier.align(Alignment.TopStart).size(32.dp), tint = Color.White)
            Column(Modifier.align(Alignment.BottomStart)) {
                Text(m.label, fontSize = if (width < 150.dp) 14.5.sp else if (width < 170.dp) 15.sp else 18.sp, lineHeight = 21.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1)
                Text(m.sub, fontSize = 13.sp, lineHeight = 16.sp, color = Color(0xE6FFFFFF), maxLines = 1)
            }
        }
    }
}

/** Proposition gardée le temps d'aller voir une fiche ou un film : au retour, on la retrouve au lieu de tout recommencer. */
private object SoireeMemory {
    var profile: String? = null; var results: List<Pair<MetaPreview, Int?>> = emptyList(); var shown: Pair<MetaPreview, Int?>? = null
    var title = ""; var asked: Moods.Rule? = null; var custom = false; var mood = 0
    fun clear() { profile = null; results = emptyList(); shown = null }
}

private fun runtimeText(m: Int) = if (m >= 60) "${m / 60} h ${"%02d".format(m % 60)}" else "$m min"

/**
 * « Quoi regarder ? » en deux temps : on choisit une envie (tuiles), puis le film proposé prend tout l'écran avec
 * « Regarder » tout de suite sous la main et d'autres idées en bas. Retour ramène aux envies.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SoireeScreen(navOut: Nav, inset: Dp = 0.dp) {
    val kidsMode = Tvo.store.currentProfile.value?.kids == true
    val me = Tvo.store.currentProfile.value?.id
    val kept = remember { SoireeMemory.shown != null && SoireeMemory.profile == me }
    val moods = remember { if (kidsMode) KIDS_MOODS + SURPRISE else MOODS + SURPRISE + CUSTOM }
    val pool = remember { (if (kidsMode) KIDS_MOODS else MOODS).filter { it.rule != null } }
    var maxMin by rememberSaveable { mutableStateOf<Int?>(null) }
    var genresSel by remember { mutableStateOf(listOf("Comedy")) }
    var custom by remember { mutableStateOf(kept && SoireeMemory.custom) }
    var title by remember { mutableStateOf(if (kept) SoireeMemory.title else "") }
    var asked by remember { mutableStateOf(if (kept) SoireeMemory.asked else null) }
    var results by remember { mutableStateOf(if (kept) SoireeMemory.results else emptyList()) }
    var shown by remember { mutableStateOf(if (kept) SoireeMemory.shown else null) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var round by remember { mutableStateOf(if (kept) 1 else 0) }
    var lastMood by remember { mutableStateOf(if (kept) SoireeMemory.mood else 0) }
    LaunchedEffect(Unit) { SoireeMemory.clear() }
    fun keep() { SoireeMemory.profile = me; SoireeMemory.results = results; SoireeMemory.shown = shown; SoireeMemory.title = title; SoireeMemory.asked = asked; SoireeMemory.custom = custom; SoireeMemory.mood = lastMood }
    val scope = rememberCoroutineScope()
    val moodFr = remember { List(moods.size) { FocusRequester() } }
    val watchFr = remember { FocusRequester() }
    val customFr = remember { FocusRequester() }
    val railOpen = LocalRailOpen.current

    fun search(rule: Moods.Rule, label: String) {
        if (loading) return
        loading = true; failed = false; title = label; asked = rule
        scope.launch {
            val r = runCatching { Tmdb.soiree(rule, maxMin, kidsMode) }.getOrDefault(emptyList())
            loading = false
            if (r.isEmpty()) failed = true else { results = r; shown = r.first(); round++ }
        }
    }
    // Au hasard, mais on dit quelle envie est sortie
    fun surprise() { val m = pool.random(); m.rule?.let { search(it, "$SURPRISE_TITLE${m.label}") } }
    fun pick(i: Int) {
        lastMood = i
        when (val m = moods[i]) {
            SURPRISE -> surprise()
            CUSTOM -> { custom = true; failed = false }
            else -> m.rule?.let { search(it, m.label) }
        }
    }
    fun backToMoods() { shown = null; results = emptyList(); custom = false; failed = false }
    BackHandler(enabled = shown != null || custom) { if (shown != null && custom) { shown = null; results = emptyList() } else backToMoods() }

    // La télécommande suit l'étape : film proposé -> « Regarder » ; sur mesure -> premier genre ; retour -> la tuile choisie
    LaunchedEffect(round) { if (round > 0) { delay(120); runCatching { watchFr.requestFocus() } } }
    LaunchedEffect(shown == null, custom) {
        if (shown != null) return@LaunchedEffect
        delay(150)
        if (!railOpen.value) runCatching { if (custom) customFr.requestFocus() else moodFr[lastMood].requestFocus() }
    }

    Box(Modifier.fillMaxSize()) {
        val s = shown
        if (s != null) Result(s, results, title, inset, { keep(); navOut.openMeta(it) }, { keep(); navOut.openStreams("movie", it.id, it.id) }, watchFr, loading, onShow = { shown = it }, onOther = { if (title.startsWith(SURPRISE_TITLE)) surprise() else asked?.let { search(it, title) } }, onBack = { if (custom) { shown = null; results = emptyList() } else backToMoods() })
        else Column(Modifier.fillMaxSize().railPushed().padding(start = inset + 48.dp, end = 48.dp, top = 28.dp)) {
            Text("Quoi regarder ?", fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
            Text(when { loading -> "Je cherche un bon film…"; failed -> "Rien trouvé avec cette durée. Essaie une autre envie ou « Peu importe »."
                custom -> "Choisis un ou plusieurs genres, puis lance la recherche."; kidsMode -> "Choisis une envie, TVO trouve le film."; else -> "Dis-nous ton envie, TVO choisit pour toi." },
                Modifier.padding(top = 2.dp), fontSize = 16.sp, lineHeight = 22.sp, color = if (failed) TvoColors.Cyan else TvoColors.Muted)
            if (custom) {
                val genres = remember { Tmdb.MOVIE_GENRES.keys.toList() }
                FlowRow(Modifier.padding(top = 22.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    genres.forEachIndexed { i, g -> Chip(genreLabel(g), g in genresSel, {
                        genresSel = if (g in genresSel) (if (genresSel.size > 1) genresSel - g else genresSel) else genresSel + g
                    }, if (i == 0) Modifier.focusRequester(customFr) else Modifier) }
                }
                Durations(maxMin) { maxMin = it }
                Row(Modifier.padding(top = 26.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BlueButton(if (loading) "Recherche…" else "Trouver un film", { search(Moods.mix(genresSel.mapNotNull { Tmdb.MOVIE_GENRES[it] }), genresSel.joinToString(" + ") { genreLabel(it) }) }, filled = true, icon = Icons.Default.Search)
                    BlueButton("Revenir aux envies", { backToMoods() }, filled = false)
                }
            } else {
                BoxWithConstraints(Modifier.padding(top = 22.dp).fillMaxWidth()) {
                    val cols = if (kidsMode) 3 else 6
                    val w = (maxWidth - 14.dp * (cols - 1)) / cols
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        moods.chunked(cols).forEachIndexed { r, line ->
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                line.forEachIndexed { c, m -> val i = r * cols + c; MoodTile(m, w, Modifier.focusRequester(moodFr[i])) { pick(i) } }
                            }
                        }
                    }
                }
                Durations(maxMin) { maxMin = it }
            }
        }
    }
}

@Composable
private fun Durations(value: Int?, onPick: (Int?) -> Unit) {
    Row(Modifier.padding(top = 26.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Durée", Modifier.padding(end = 8.dp), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
        DURATIONS.forEach { (v, label) -> Chip(label, value == v, { onPick(v) }) }
    }
}

/** Le film proposé en plein écran, et les autres idées en bas (passer dessus change l'affiche). */
@Composable
private fun Result(s: Pair<MetaPreview, Int?>, all: List<Pair<MetaPreview, Int?>>, mood: String, inset: Dp, openMeta: (MetaPreview) -> Unit, watch: (MetaPreview) -> Unit, watchFr: FocusRequester, loading: Boolean,
                   onShow: (Pair<MetaPreview, Int?>) -> Unit, onOther: () -> Unit, onBack: () -> Unit) {
    val m = s.first
    Crossfade(heroImage(m.background ?: m.poster), Modifier.fillMaxSize(), animationSpec = tween(450), label = "soireeHero") { u ->
        if (u != null) AsyncImage(u, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
    }
    Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color(0xE605070C), 0.5f to Color(0x8005070C), 0.85f to Color.Transparent)))
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.35f to Color.Transparent, 0.72f to Color(0xCC05070C), 1f to Color(0xF505070C))))
    Column(Modifier.fillMaxSize().railPushed(), verticalArrangement = Arrangement.Bottom) {
        Column(Modifier.padding(start = inset + 48.dp).width(640.dp)) {
            Text("Pour toi · $mood", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TvoColors.Cyan, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(m.name, Modifier.padding(top = 4.dp), fontSize = 38.sp, lineHeight = 42.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(m.imdbRating?.takeIf { it.isNotBlank() && it.toDoubleOrNull() != 0.0 }?.let { "★ $it" }, s.second?.let { runtimeText(it) }, m.releaseInfo,
                m.genres.take(2).joinToString(", ") { genreLabel(it) }.ifEmpty { null }).joinToString("  ·  "),
                Modifier.padding(top = 6.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.9f), maxLines = 1)
            if (!m.description.isNullOrBlank()) Text(m.description, Modifier.padding(top = 8.dp).width(500.dp), fontSize = 14.sp, lineHeight = 20.sp, color = Color.White.copy(alpha = 0.78f), maxLines = 3, overflow = TextOverflow.Ellipsis)
            Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BlueButton("Regarder", { watch(m) }, filled = true, modifier = Modifier.focusRequester(watchFr), icon = Icons.Default.PlayArrow)
                BlueButton("Voir la fiche", { openMeta(m) }, filled = false)
                BlueButton(if (loading) "Recherche…" else "Autres films", onOther, filled = false, icon = Icons.Default.Refresh)
                BlueButton("Changer d'envie", onBack, filled = false)
            }
        }
        Text("Autres idées", Modifier.padding(start = inset + 48.dp, top = 18.dp), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
        val rf = rememberRowFocus()
        LazyRow(Modifier.rowEnter(rf), contentPadding = PaddingValues(start = inset + 48.dp, end = 48.dp, top = 10.dp, bottom = 26.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(all, key = { i, x -> "${x.first.id}#$i" }) { i, x -> RowItem(rf, i) {
                val shape = SquircleShape(12.dp)
                Surface(onClick = { openMeta(x.first) }, modifier = Modifier.width(150.dp).height(84.dp).onFocused { onShow(x) },
                    shape = ClickableSurfaceDefaults.shape(shape), scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
                    colors = ClickableSurfaceDefaults.colors(containerColor = TvoColors.Surface, focusedContainerColor = TvoColors.Surface),
                    border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(3.dp, Color.White), shape = shape))) {
                    Box(Modifier.fillMaxSize()) {
                        AsyncImage(x.first.background ?: x.first.poster, x.first.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color(0xE605070C))))
                        Text(x.first.name, Modifier.align(Alignment.BottomStart).padding(horizontal = 10.dp, vertical = 7.dp), fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            } }
        }
    }
}
