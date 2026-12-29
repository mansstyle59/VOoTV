package app.tvo.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import app.tvo.tv.Tvo
import app.tvo.tv.data.SagaCats
import app.tvo.tv.data.Tmdb
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** Page « Sagas et collections » : une rangée par catégorie (avec « Voir tout »), ou toutes les sagas d'une catégorie en grille. */
@Composable
fun SagasScreen(nav: Nav) {
    val profile by Tvo.store.currentProfile.collectAsState()
    val kids = profile?.kids == true
    val cats = remember(kids) { SagaCats.ALL.filter { !kids || it.first == "Animation et famille" } }
    val found = remember { mutableStateListOf<Pair<String, Tmdb.Saga>>() }
    var done by remember { mutableStateOf(false) }
    var sel by rememberSaveable { mutableStateOf("Tout") }
    val chipReqs = remember { mutableMapOf<String, FocusRequester>() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    LaunchedEffect(kids) {
        if (!Tmdb.enabled) { done = true; return@LaunchedEffect }
        if (kids) { Tmdb.kidsSagas(99).forEach { found.add("Animation et famille" to it) }; done = true; return@LaunchedEffect }
        val sem = Semaphore(6)
        coroutineScope {
            cats.forEach { (cat, names) -> names.forEach { q -> launch {
                val r = sem.withPermit { Tmdb.sagaByName(q) }
                r.forEach { sg -> if (found.none { it.second.id == sg.id }) found.add(cat to sg) }
            } } }
        }
        done = true
    }
    LaunchedEffect(Unit) { delay(150); runCatching { chipReqs["Tout"]?.requestFocus() } }

    val groups = remember(found.size, cats) {
        cats.mapNotNull { (c, _) ->
            val l = found.filter { it.first == c }.map { it.second }.sortedBy { sagaName(it.name).lowercase() }
            if (l.isEmpty()) null else c to l
        }
    }
    if (sel != "Tout" && groups.none { it.first == sel } && groups.isNotEmpty()) sel = "Tout"
    val total = groups.sumOf { it.second.size }

    var bg by remember { mutableStateOf<String?>(null) }
    Box(Modifier.fillMaxSize()) {
        SagaBackdrop(bg ?: found.firstNotNullOfOrNull { it.second.backdrop })
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(start = 46.dp, top = 30.dp, end = 46.dp)) {
                Text("PARCOURIR", fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, color = TvoColors.Cyan)
                Text(if (kids) "Sagas pour enfants" else "Sagas et collections", fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                Text(if (total == 0) (if (done) "Aucune saga trouvée pour le moment." else "Chargement des sagas…")
                     else "$total sagas · ${groups.size} catégories" + (if (done) "" else " · chargement…"),
                    fontSize = 15.sp, color = Color.White.copy(alpha = 0.75f))
            }
            LazyRow(Modifier.padding(top = 14.dp), contentPadding = PaddingValues(horizontal = 46.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val names = listOf("Tout" to total) + groups.map { it.first to it.second.size }
                items(names, key = { it.first }) { (n, c) ->
                    Chip("$n  $c", sel == n, { sel = n },
                        Modifier.focusRequester(chipReqs.getOrPut(n) { FocusRequester() }).onFocusChanged { if (it.isFocused) sel = n })
                }
            }
            Box(Modifier.weight(1f).fillMaxSize()) {
                if (sel == "Tout") {
                    LazyColumn(contentPadding = PaddingValues(top = 8.dp, bottom = 40.dp)) {
                        items(groups, key = { it.first }) { (cat, list) ->
                            PanelSection(cat) {
                                val rf = rememberRowFocus()
                                LazyRow(Modifier.rowEnter(rf), contentPadding = PaddingValues(horizontal = 48.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    itemsIndexed(list.take(14), key = { ki, sg -> "${sg.id}#$ki" }) { i, sg -> RowItem(rf, i) {
                                        SagaTile(sg, onFocus = { sg.backdrop?.let { bg = it } }) { nav.openGenre("movie", "col:${sg.id}") }
                                    } }
                                    item(key = "more") { RowItem(rf, 99) { TvoButton("Voir tout (${list.size})", { sel = cat; scope.launch { delay(120); runCatching { chipReqs[cat]?.requestFocus() } } }, primary = false) } }
                                }
                            }
                        }
                    }
                } else {
                    val list = groups.firstOrNull { it.first == sel }?.second ?: emptyList()
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(240.dp),
                        contentPadding = PaddingValues(start = 46.dp, end = 46.dp, top = 14.dp, bottom = 40.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        gridItems(list, key = { it.id }) { sg -> SagaTile(sg, onFocus = { sg.backdrop?.let { bg = it } }) { nav.openGenre("movie", "col:${sg.id}") } }
                    }
                }
            }
        }
    }
}
