package app.tvo.tv.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.ui.draw.blur
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import app.tvo.tv.R
import app.tvo.tv.Tvo
import app.tvo.tv.data.Defaults
import app.tvo.tv.data.Profile
import kotlinx.coroutines.delay

@Composable
fun ProfilesScreen(onSelected: () -> Unit, onEdit: (String) -> Unit) {
    val store = Tvo.store
    val profiles by store.profiles.collectAsState()
    var manage by rememberSaveable { mutableStateOf(false) }
    val first = remember { FocusRequester() }
    // Mur d'affiches du catalogue en fond (décor seulement, non focusable)
    val posters by produceState<List<String>>(emptyList()) {
        value = if (app.tvo.tv.data.Tmdb.enabled)
            // Films et séries mélangés, ordre différent à chaque ouverture
            (app.tvo.tv.data.Tmdb.trending("movie") + app.tvo.tv.data.Tmdb.trending("series")).mapNotNull { it.poster }.distinct().shuffled().take(36)
        else emptyList()
    }

    LaunchedEffect(profiles.isEmpty()) { if (profiles.isEmpty()) onEdit("new") }
    val ctxP = androidx.compose.ui.platform.LocalContext.current
    var pinFor by remember { mutableStateOf<Pair<app.tvo.tv.data.Profile, Boolean>?>(null) }
    pinFor?.let { (p, forEdit) ->
        PinDialog("Code de ${p.name}", onCancel = { pinFor = null }) { code ->
            if (pinHash(code) == p.pin) { pinFor = null; if (forEdit) onEdit(p.id) else { store.selectProfile(p); onSelected() } ; true } else false
        }
        return
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF141414))) { // fond noir façon Netflix
        ProfilePosterWall(posters)
        app.tvo.tv.ui.TvoLogo(Modifier.padding(start = 48.dp, top = 32.dp).height(40.dp))
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (manage) "Modifier les profils" else "Qui regarde ?", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
            Spacer(Modifier.height(32.dp))
            // Grandes tuiles : une ligne jusqu'à 5 cases, sinon deux lignes horizontales équilibrées (jamais de tuile écrasée)
            val slots: List<Int> = profiles.indices.toList() + (if (profiles.size < MAX_PROFILES) listOf(-1) else emptyList())
            val perRow = if (slots.size <= 5) slots.size else (slots.size + 1) / 2
            val rows = slots.chunked(perRow)
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 56.dp), contentAlignment = Alignment.Center) {
                val gap = 28.dp
                val tile = ((maxWidth - gap * (perRow - 1)) / perRow).coerceIn(96.dp, TILE)
                Column(verticalArrangement = Arrangement.spacedBy(26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                  rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEach { i ->
                        if (i < 0) AddTile(tile) { onEdit("new") }
                        else {
                            val p = profiles[i]
                            ProfileTile(p, manage, tile, Modifier.let { if (i == 0) it.focusRequester(first) else it }) {
                                val blocked = !store.isAdmin(p) && p.disabled
                                if (blocked && !manage) android.widget.Toast.makeText(ctxP, "Ce profil est désactivé par l'administrateur.", android.widget.Toast.LENGTH_LONG).show()
                                else if (p.pin != null) pinFor = p to manage
                                else if (manage) onEdit(p.id) else { store.selectProfile(p); onSelected() }
                            }
                        }
                    }
                    }
                  }
                }
            }
            Spacer(Modifier.height(36.dp))
            TvoButton(if (manage) "Terminé" else "Modifier les profils", { manage = !manage }, Modifier.height(60.dp).widthIn(min = 260.dp),
                icon = if (manage) Icons.Default.Check else Icons.Default.Edit)
        }
    }
    LaunchedEffect(profiles.size) { delay(80); runCatching { first.requestFocus() } }
}

/** Mur d'affiches façon Netflix : affiches nettes, inclinées, assombries, bords très noirs (décor seulement, non focusable). */
@Composable
private fun ProfilePosterWall(posters: List<String>) {
    if (posters.isEmpty()) return
    Box(Modifier.fillMaxSize().clipToBounds()) {
        Column(Modifier.fillMaxSize().graphicsLayer { rotationZ = -9f; scaleX = 1.35f; scaleY = 1.35f; alpha = 0.55f },
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
            repeat(4) { r ->
                val row = (posters.drop(r * 9) + posters).take(14)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.wrapContentWidth(unbounded = true)) {
                    row.forEach { url ->
                        coil.compose.AsyncImage(model = url, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier.size(width = 150.dp, height = 225.dp).clip(RoundedCornerShape(6.dp)))
                    }
                }
            }
        }
        // Voile Netflix : très noir en haut et en bas, plus clair au milieu pour laisser voir les affiches
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF141414), Color(0xCC141414), Color(0x66141414), Color(0xCC141414), Color(0xFF141414)))))
    }
}

@Composable
private fun ProfilePosterWall(posters: List<String>) {
    if (posters.isEmpty()) return
    Column(Modifier.fillMaxSize().blur(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally) {
        repeat(3) { r ->
            val row = posters.drop(r * 12).ifEmpty { posters }.let { (it + posters).take(12) }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { url ->
                    coil.compose.AsyncImage(model = url, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, alpha = 0.9f,
                        modifier = Modifier.size(width = 150.dp, height = 225.dp).clip(RoundedCornerShape(12.dp)))
                }
            }
        }
    }
    Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(TvoColors.Bg.copy(alpha = 0.40f), TvoColors.Bg.copy(alpha = 0.86f)), radius = 1300f)))
}

@Composable
private fun ProfileTile(p: Profile, manage: Boolean, tile: androidx.compose.ui.unit.Dp, modifier: Modifier, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick,
            modifier = modifier.size(tile),
            shape = ClickableSurfaceDefaults.shape(SquircleShape(tile * 0.23f)),
            border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(4.dp, Color.White), shape = SquircleShape(tile * 0.23f))),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
            colors = ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, focusedContainerColor = Color.Transparent),
        ) {
            Avatar(p.name, p.color, tile, icon = p.icon)
            if (manage) Box(Modifier.fillMaxSize().background(Color(0x88000000)), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Edit, "Modifier", Modifier.size(32.dp), tint = Color.White)
            }
        }
        Text(p.name, Modifier.padding(top = 12.dp).width(tile + 16.dp), fontSize = 18.sp, color = TvoColors.Muted, maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
private fun AddTile(tile: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick,
            modifier = Modifier.size(tile),
            shape = ClickableSurfaceDefaults.shape(SquircleShape(tile * 0.23f)),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
            colors = ClickableSurfaceDefaults.colors(containerColor = TvoColors.Surface2, contentColor = TvoColors.Muted,
                focusedContainerColor = Color.White, focusedContentColor = Color.Black),
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(Icons.Default.Add, "Ajouter", Modifier.size(tile * 0.4f)) }
        }
        Text("Ajouter", Modifier.padding(top = 12.dp).width(tile + 16.dp), fontSize = 18.sp, color = TvoColors.Muted, maxLines = 1, softWrap = false,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
fun ProfileEditScreen(id: String, onDone: () -> Unit) {
    val store = Tvo.store
    val existing = store.profiles.value.firstOrNull { it.id == id }
    var name by rememberSaveable { mutableStateOf(existing?.name ?: "") }
    var color by rememberSaveable { mutableLongStateOf(existing?.color ?: Defaults.profileColors[store.profiles.value.size % Defaults.profileColors.size]) }
    var icon by rememberSaveable { mutableStateOf(existing?.icon ?: "") }
    androidx.compose.runtime.LaunchedEffect(color) { TvoColors.setAccent(color) }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { TvoColors.setAccent(store.currentProfile.value?.color) } }
    val firstKey = remember { FocusRequester() }

    Row(Modifier.fillMaxSize().padding(56.dp), horizontalArrangement = Arrangement.spacedBy(56.dp)) {
        Column(Modifier.width(380.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (existing == null) "Nouveau profil" else "Modifier le profil", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
            Spacer(Modifier.height(22.dp))
            Avatar(name.ifBlank { "?" }, color, 120.dp, icon = icon.ifBlank { null })
            Spacer(Modifier.height(18.dp))
            Box(Modifier.width(320.dp).clip(SquircleShape(12.dp)).background(TvoColors.Surface).padding(14.dp)) {
                Text(name.ifEmpty { "Prénom" }, fontSize = 22.sp, color = if (name.isEmpty()) TvoColors.Muted else TvoColors.Text)
            }
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Defaults.profileColors.forEach { c ->
                    Surface(
                        onClick = { color = c },
                        modifier = Modifier.size(34.dp),
                        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
                        colors = ClickableSurfaceDefaults.colors(containerColor = Color(c), focusedContainerColor = Color(c)),
                        border = ClickableSurfaceDefaults.border(
                            border = Border(BorderStroke(if (c == color) 3.dp else 0.dp, Color.White), shape = RoundedCornerShape(50)),
                            focusedBorder = Border(BorderStroke(3.dp, TvoColors.Cyan), shape = RoundedCornerShape(50))),
                        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.2f),
                    ) {}
                }
            }
            Spacer(Modifier.height(18.dp))
            // Icône du profil (mêmes icônes que sur le téléphone ; la 1re = initiale du prénom)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PROFILE_ICONS.chunked(8).forEach { line ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        line.forEach { ic ->
                            Surface(onClick = { icon = ic }, modifier = Modifier.size(38.dp),
                                shape = ClickableSurfaceDefaults.shape(SquircleShape(10.dp)),
                                colors = ClickableSurfaceDefaults.colors(containerColor = if (ic == icon) Color(color).copy(alpha = 0.55f) else TvoColors.Surface,
                                    focusedContainerColor = Color.White),
                                border = ClickableSurfaceDefaults.border(
                                    border = Border(BorderStroke(if (ic == icon) 2.dp else 0.dp, Color.White), shape = SquircleShape(10.dp)),
                                    focusedBorder = Border(BorderStroke(2.dp, TvoColors.Cyan), shape = SquircleShape(10.dp))),
                                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.15f)) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    if (ic.isEmpty()) Text(name.ifBlank { "A" }.take(1).uppercase(), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
                                    else Text(ic, fontSize = 20.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
        Column(Modifier.weight(1f)) {
            Text("Tape le prénom", fontSize = 16.sp, color = TvoColors.Muted, modifier = Modifier.padding(bottom = 12.dp))
            TvKeyboard(
                onKey = { if (name.length < 16) name = if (name.isEmpty()) it.uppercase() else name + it },
                onBackspace = { name = name.dropLast(1) },
                onClear = { name = "" },
                firstKey = firstKey,
                fill = true,
                modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp),
            )
            // Boutons sous le clavier : toujours visibles (avant, ils sortaient de l'écran sous les icônes)
            Spacer(Modifier.height(28.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TvoButton("Enregistrer", {
                    if (name.isNotBlank()) { store.upsertProfile(existing?.id, name, color, icon, keepIcon = false); onDone() }
                }, primary = true, icon = Icons.Default.Check)
                if (existing != null) TvoButton("Supprimer", { store.deleteProfile(existing.id); onDone() }, icon = Icons.Default.Delete)
            }
        }
    }
    LaunchedEffect(Unit) { delay(80); runCatching { firstKey.requestFocus() } }
}


/** Même empreinte que sur le téléphone (SHA-256 de "tvo-pin:" + code). */
fun pinHash(pin: String): String =
    java.security.MessageDigest.getInstance("SHA-256").digest("tvo-pin:$pin".toByteArray()).joinToString("") { "%02x".format(it) }

@Composable
private fun PinDialog(title: String, onCancel: () -> Unit, onSubmit: (String) -> Boolean) {
    var typed by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    val fr = remember { FocusRequester() }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Text(title, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = TvoColors.Text)
            Text("●".repeat(typed.length) + "○".repeat(4 - typed.length), fontSize = 34.sp, color = TvoColors.Text)
            if (wrong) Text("Code incorrect", fontSize = 15.sp, color = Color(0xFFFF6B6B))
            DigitPad({ d ->
                if (typed.length < 4) typed += d
                if (typed.length == 4) { if (!onSubmit(typed)) { wrong = true; typed = "" } }
            }, { typed = typed.dropLast(1) }, first = fr)
            TvoButton("Annuler", onCancel)
        }
    }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(100); runCatching { fr.requestFocus() } }
}


/** Nombre maximum de profils par compte (téléphone et télé). */
const val MAX_PROFILES = 10
private val TILE = 150.dp

/** Icônes de profil, identiques au téléphone ("" = initiale du prénom). */
val PROFILE_ICONS = listOf("", "🦊", "🐼", "🐯", "🦁", "🐸", "🐙", "🦄", "🐶", "🐱", "🚀", "⭐", "🎮", "⚽", "🎧", "🍿")
