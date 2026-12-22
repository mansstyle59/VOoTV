package app.tvo.tv.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import app.tvo.tv.data.StreamItem
import app.tvo.tv.ui.Chip
import app.tvo.tv.ui.StreamRow
import app.tvo.tv.ui.TvoColors
import app.tvo.tv.ui.langLabel
import kotlinx.coroutines.delay

// ------------------------------------------------------------------ noms des pistes

/** Une piste telle qu'on la montre : un nom clair et ce qui la distingue des autres. */
class TrackUi(val lang: String, val title: String, val detail: String, val selected: Boolean, val forced: Boolean = false, val sdh: Boolean = false)

object TrackNames {
    private val I = RegexOption.IGNORE_CASE
    private val QUEBEC = Regex("\\bvfq\\b|qu[eé]b|canad", I)
    private val FRANCE = Regex("\\bvff\\b|true[ ._-]?french|parisi|\\bfrance\\b", I)
    private val INTER = Regex("\\bvfi\\b|international", I)

    fun language(code: String, label: String): String {
        val c = code.trim()
        if (c.isEmpty() || c.equals("und", true)) return if (AudioLang.isFrench(null, label)) "Français" else label.trim().takeIf { it.isNotEmpty() && it.length <= 28 } ?: "Langue inconnue"
        val known = langLabel(c.substringBefore('-').substringBefore('_'))
        if (!known.equals(c.substringBefore('-').substringBefore('_'), true)) return known
        return java.util.Locale.forLanguageTag(c).getDisplayLanguage(java.util.Locale.FRANCE).takeIf { it.isNotBlank() && !it.equals(c, true) }?.replaceFirstChar { it.titlecase(java.util.Locale.FRANCE) } ?: c
    }

    /** « Français (Québec) », « Français (France) »… quand le fichier le précise ; sinon juste la langue. */
    fun audio(code: String, label: String): String {
        val base = language(code, label)
        if (base != "Français") return base
        return when { code.contains("ca", true) && code.length > 3 || QUEBEC.containsMatchIn(label) -> "Français (Québec)"
            FRANCE.containsMatchIn(label) -> "Français (France)"; INTER.containsMatchIn(label) -> "Français (international)"; else -> base }
    }

    /** Deux pistes au même nom et au même détail sont numérotées : « Français · piste 2 ». */
    fun number(l: List<TrackUi>): List<TrackUi> {
        val total = l.groupingBy { it.lang + it.title + it.detail }.eachCount(); val seen = HashMap<String, Int>()
        return l.map { t -> val k = t.lang + t.title + t.detail
            if ((total[k] ?: 0) < 2) t else { val n = (seen[k] ?: 0) + 1; seen[k] = n; TrackUi(t.lang, "${t.title} · piste $n", t.detail, t.selected, t.forced, t.sdh) } }
    }
}

// ------------------------------------------------------------------ panneau commun

/** Panneau du lecteur : posé à droite, le film reste visible à gauche. Même cadre pour Audio, Sous-titres, Sources, Épisodes et Options. */
@Composable
fun PlayerSidePanel(title: String, subtitle: String? = null, width: Dp = 520.dp, fill: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(220)) }
    val shape = RoundedCornerShape(24.dp)
    Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color(0x33000000), 1f to Color(0xB3000000)))) {
        Column(Modifier.align(Alignment.CenterEnd).padding(20.dp).width(width).then(if (fill) Modifier.fillMaxHeight() else Modifier)
            .graphicsLayer { alpha = enter.value; translationX = (1f - enter.value) * 48.dp.toPx() }
            .clip(shape).background(Color(0xF50F1116)).border(1.dp, Color.White.copy(alpha = 0.09f), shape)
            .padding(start = 26.dp, end = 26.dp, top = 24.dp)) {
            Text(title, fontSize = 26.sp, lineHeight = 31.sp, fontWeight = FontWeight.Bold, color = Color.White)
            if (subtitle != null) Text(subtitle, Modifier.padding(top = 2.dp), fontSize = 14.sp, lineHeight = 19.sp, color = PanelMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(16.dp))
            content()
        }
    }
}
internal val PanelMuted = Color(0xFFA7ACB8)

@Composable
fun PanelSection(title: String, modifier: Modifier = Modifier) =
    Text(title, modifier.padding(top = 6.dp, bottom = 2.dp), fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)

/** Un choix : rond coché à la couleur du profil quand il est actif, ligne blanche quand la télécommande est dessus. */
@Composable
fun PanelOption(title: String, selected: Boolean, detail: String? = null, modifier: Modifier = Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Surface(onClick = onClick, modifier = modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape), scale = ClickableSurfaceDefaults.scale(focusedScale = 1.01f),
        colors = ClickableSurfaceDefaults.colors(containerColor = Color.White.copy(alpha = if (selected) 0.10f else 0.04f), contentColor = Color.White,
            focusedContainerColor = Color.White, focusedContentColor = Color(0xFF0F1116))) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = if (detail.isNullOrBlank()) 12.dp else 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(22.dp).clip(CircleShape).background(if (selected) TvoColors.Blue else Color.Transparent)
                .border(if (selected) 0.dp else 1.5.dp, if (selected) Color.Transparent else if (focused) Color(0x660F1116) else Color.White.copy(alpha = 0.35f), CircleShape), contentAlignment = Alignment.Center) {
                if (selected) Icon(Icons.Default.Check, null, Modifier.size(15.dp), tint = Color.White)
            }
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(title, fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!detail.isNullOrBlank()) Text(detail, Modifier.padding(top = 1.dp), fontSize = 13.sp, lineHeight = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (focused) Color(0xB30F1116) else PanelMuted)
            }
        }
    }
}

/** Place la télécommande sur [fr] dès que la ligne est prête. */
@Composable
private fun FocusWhenReady(key: Any?, fr: FocusRequester) = LaunchedEffect(key) { repeat(25) { delay(60); if (runCatching { fr.requestFocus() }.isSuccess) return@LaunchedEffect } }

// ------------------------------------------------------------------ Audio

@Composable
fun AudioPanelUi(tracks: List<TrackUi>, onPick: (Int) -> Unit) {
    val fr = remember { FocusRequester() }
    val start = remember { tracks.indexOfFirst { it.selected }.coerceAtLeast(0) }
    PlayerSidePanel("Audio", if (tracks.size > 1) "${tracks.size} pistes dans cette vidéo" else "Une seule piste dans cette vidéo", 460.dp, fill = false) {
        LazyColumn(state = rememberLazyListState(start), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(top = 2.dp, bottom = 24.dp)) {
            itemsIndexed(tracks) { i, t -> PanelOption(t.title, t.selected, t.detail, if (i == start) Modifier.focusRequester(fr) else Modifier) { onPick(i) } }
        }
    }
    FocusWhenReady(Unit, fr)
}

// ------------------------------------------------------------------ Sous-titres

@Composable
fun SubsPanelUi(tracks: List<TrackUi>, off: Boolean, onOff: () -> Unit, onPick: (Int) -> Unit,
                size: Float, onSize: (Float) -> Unit, box: Boolean, onBox: (Boolean) -> Unit, color: Int, onColor: (Int) -> Unit) {
    val langs = tracks.map { it.lang }.distinct()
    val active = if (off) null else tracks.firstOrNull { it.selected }
    var sel by remember { mutableStateOf(active?.lang) }
    val fr = remember { FocusRequester() }
    val startOnTrack = remember { active != null }
    val shown = tracks.withIndex().filter { it.value.lang == sel }
    val startRow = remember { shown.indexOfFirst { it.value.selected }.coerceAtLeast(0) }
    PlayerSidePanel("Sous-titres", if (active == null) "Désactivés" else "${active.lang} · ${active.title}", 560.dp) {
        LazyRow(state = rememberLazyListState((langs.indexOf(sel)).coerceAtLeast(0)), horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 4.dp, horizontal = 2.dp)) {
            item { Chip("Désactivés", active == null && sel == null, { sel = null; onOff() }, if (!startOnTrack) Modifier.focusRequester(fr) else Modifier) }
            items(langs) { l ->
                Chip("$l  ${tracks.count { it.lang == l }}", sel == l, {
                    // Choisir une langue l'affiche tout de suite : d'abord des sous-titres complets, sinon ce qui existe
                    sel = l
                    if (active?.lang != l) (tracks.withIndex().filter { it.value.lang == l }.minByOrNull { (if (it.value.forced) 2 else 0) + (if (it.value.sdh) 1 else 0) })?.let { onPick(it.index) }
                })
            }
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (sel == null) Text(if (tracks.isEmpty()) "Aucun sous-titre pour cette vidéo." else "Choisis une langue pour afficher les sous-titres.", Modifier.padding(top = 10.dp), fontSize = 16.sp, color = PanelMuted)
            else LazyColumn(state = rememberLazyListState(startRow), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(top = 2.dp, bottom = 14.dp)) {
                itemsIndexed(shown) { n, t ->
                    PanelOption(t.value.title, t.value.selected && !off, t.value.detail, if (startOnTrack && n == startRow) Modifier.focusRequester(fr) else Modifier) { onPick(t.index) }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.09f)))
        Row(Modifier.padding(top = 14.dp, bottom = 20.dp), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
            // Aperçu : on voit le résultat avant de fermer
            Box(Modifier.width(186.dp).height(108.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(Color(0xFF3B4252), Color(0xFF1B1E27)))), contentAlignment = Alignment.BottomCenter) {
                Text("Aperçu du texte", Modifier.padding(bottom = 14.dp).background(if (box) Color(0xB3000000) else Color.Transparent).padding(horizontal = 6.dp, vertical = 2.dp),
                    fontSize = (15 * size).sp, lineHeight = (19 * size).sp, fontWeight = FontWeight.Medium, color = Color(color), maxLines = 1, softWrap = false,
                    style = TextStyle(shadow = if (box) null else Shadow(Color.Black, Offset(0f, 2f), 5f)))
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Taille", Modifier.width(62.dp), fontSize = 14.sp, color = PanelMuted)
                    Chip("−", false, { onSize((size - 0.1f).coerceAtLeast(0.6f)) })
                    Text("${Math.round(size * 100)} %", Modifier.width(58.dp), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1)
                    Chip("+", false, { onSize((size + 0.1f).coerceAtMost(2f)) })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Couleur", Modifier.width(60.dp), fontSize = 14.sp, color = PanelMuted)
                    listOf(0xFFFFFFFF, 0xFFFFE14D, 0xFF5CD6FF, 0xFFFF8FA3, 0xFF7CF29A).forEach { c -> Swatch(c.toInt(), color == c.toInt()) { onColor(c.toInt()) } }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Fond", Modifier.width(70.dp), fontSize = 14.sp, color = PanelMuted)
                    Chip(if (box) "Fond noir" else "Sans fond", box, { onBox(!box) })
                }
            }
        }
    }
    FocusWhenReady(Unit, fr)
}

@Composable
private fun Swatch(c: Int, selected: Boolean, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = Modifier.size(28.dp), shape = ClickableSurfaceDefaults.shape(CircleShape), scale = ClickableSurfaceDefaults.scale(focusedScale = 1.2f),
        colors = ClickableSurfaceDefaults.colors(containerColor = Color(c), focusedContainerColor = Color(c), contentColor = Color.Black, focusedContentColor = Color.Black),
        border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(3.dp, TvoColors.Blue), shape = CircleShape))) {
        if (selected) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(Icons.Default.Check, null, Modifier.size(17.dp), tint = Color.Black) }
    }
}

// ------------------------------------------------------------------ Sources

/** Sources : la source en cours en haut, puis les autres, avec les mêmes informations que la page Sources. */
@Composable
fun SourcesPanelUi(list: List<StreamItem>?, currentUrl: String, onPick: (StreamItem) -> Unit) {
    val fr = remember { FocusRequester() }
    val cur = list?.firstOrNull { it.url == currentUrl }
    val others = remember(list) { list.orEmpty().filter { it.url != currentUrl } }
    PlayerSidePanel("Sources", when { list == null -> "Recherche des sources…"; others.isEmpty() -> "Aucune autre source pour cette vidéo"
        else -> "La lecture reprend au même endroit" }, 660.dp) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(start = 2.dp, end = 2.dp, bottom = 24.dp)) {
            if (cur != null) {
                item { PanelSection("En cours") }
                item { StreamRow(cur, cur.addonName, TvSources.lang(cur), best = true, modifier = Modifier.focusRequester(fr), plainNote = true) { onPick(cur) } }
            }
            if (others.isNotEmpty()) item { PanelSection("Autres sources (${others.size})") }
            itemsIndexed(others) { i, s -> StreamRow(s, s.addonName, TvSources.lang(s), best = false, modifier = if (cur == null && i == 0) Modifier.focusRequester(fr) else Modifier, plainNote = true) { onPick(s) } }
        }
    }
    if (!list.isNullOrEmpty()) FocusWhenReady(list, fr)
}

// ------------------------------------------------------------------ Options

@Composable
fun OptionsPanelUi(formats: List<String>, format: Int, onFormat: (Int) -> Unit, speed: Float, onSpeed: (Float) -> Unit) {
    val fr = remember { FocusRequester() }
    val speeds = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)
    PlayerSidePanel("Plus d'options", "Image et vitesse de lecture", 500.dp, fill = false) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            item { PanelSection("Vitesse") }
            item { LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 4.dp, horizontal = 2.dp)) {
                items(speeds) { s -> Chip(if (s == 1f) "Normale" else "x" + s.toString().removeSuffix(".0").replace('.', ','), speed == s, { onSpeed(s) }) }
            } }
            item { PanelSection("Format de l'image") }
            itemsIndexed(formats) { i, l -> PanelOption(l, format == i, null, if (i == format) Modifier.focusRequester(fr) else Modifier) { onFormat(i) } }
        }
    }
    FocusWhenReady(Unit, fr)
}
