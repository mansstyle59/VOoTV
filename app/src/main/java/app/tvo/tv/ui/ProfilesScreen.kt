package app.tvo.tv.ui

import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.focusProperties
import androidx.compose.material.icons.filled.Lock
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import app.tvo.tv.Tvo
import app.tvo.tv.data.Defaults
import app.tvo.tv.data.Profile
import kotlinx.coroutines.delay

@Composable
fun ProfilesScreen(onSelected: () -> Unit, onEdit: (String) -> Unit) {
    val store = Tvo.store
    val profiles by store.profiles.collectAsState()
    var manage by rememberSaveable { mutableStateOf(false) }
    var lastProfileId by rememberSaveable { mutableStateOf<String?>(null) }
    val profileReqs = remember { mutableMapOf<String, FocusRequester>() }
    val ctxW = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) { PosterWall.restore(ctxW); PosterWall.refresh(ctxW) }
    // Les profils arrivent en fondu sur le mur déjà en place (suite de l'écran d'ouverture)
    val shown = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, androidx.compose.animation.core.tween(320, easing = TvoEaseOut)) }

    LaunchedEffect(profiles.isEmpty()) { if (profiles.isEmpty()) onEdit("new") }
    val ctxP = androidx.compose.ui.platform.LocalContext.current
    var pinFor by remember { mutableStateOf<Pair<app.tvo.tv.data.Profile, Boolean>?>(null) }
    fun open(p: Profile) { prefsUi(ctxP).edit().putString("last_profile", p.id).apply(); store.selectProfile(p); onSelected() }
    pinFor?.let { (p, forEdit) ->
        PinDialog("Code de ${p.name}", onCancel = { pinFor = null }) { code ->
            if (pinHash(code) == p.pin) { pinFor = null; if (forEdit) onEdit(p.id) else open(p); true } else false
        }
        return
    }

    fun edit(p: Profile) { manage = false; if (p.pin != null) pinFor = p to true else onEdit(p.id) }
    val start = remember { prefsUi(ctxP).getString("last_profile", null) } // la sélection attend sur le dernier profil utilisé
    var focused by remember { mutableStateOf<Profile?>(null) }
    val glow by androidx.compose.animation.animateColorAsState(Color(focused?.color ?: 0xFF3D7CFF), androidx.compose.animation.core.tween(280), label = "halo")
    Box(Modifier.fillMaxSize().background(PosterWall.Dark)) { // fond noir façon Netflix
        PosterWallBackdrop()
        // Lueur à la couleur du profil choisi (dégradé, sans flou)
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = shown.value }.drawBehind {
            drawRect(Brush.radialGradient(listOf(glow.copy(alpha = 0.34f), glow.copy(alpha = 0.10f), Color.Transparent), radius = size.width * 0.46f))
        })
        app.tvo.tv.ui.TvoLogo(Modifier.graphicsLayer { alpha = shown.value }.padding(start = 48.dp, top = 32.dp).height(40.dp))
        Column(Modifier.fillMaxSize().padding(top = 26.dp).graphicsLayer { alpha = shown.value; translationY = (1f - shown.value) * 24f }, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (manage) "Modifier quel profil ?" else "Qui regarde ?", fontSize = 40.sp, lineHeight = 46.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Spacer(Modifier.height(if (profiles.size <= 7) 30.dp else 18.dp))
            // Une seule ligne jusqu'à 7 profils, avec les plus grandes tuiles possibles ; au-delà, deux lignes équilibrées
            val perRow = (if (profiles.size <= 7) profiles.size else (profiles.size + 1) / 2).coerceAtLeast(1)
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 48.dp), contentAlignment = Alignment.Center) {
                val gap = 26.dp
                val tile = ((maxWidth - gap * (perRow - 1)) / perRow).coerceIn(80.dp, if (profiles.size <= 7) 156.dp else 96.dp)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    profiles.chunked(perRow).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                            row.forEach { p ->
                                val blocked = !store.isAdmin(p) && p.disabled
                                ProfileTile(p, manage, blocked, tile,
                                    Modifier.focusRequester(profileReqs.getOrPut(p.id) { FocusRequester() }).onFocusChanged { if (it.hasFocus) { lastProfileId = p.id; focused = p } },
                                    onLong = { edit(p) }) {
                                    if (manage) edit(p)
                                    else if (blocked) android.widget.Toast.makeText(ctxP, "Ce profil est désactivé par l'administrateur.", android.widget.Toast.LENGTH_LONG).show()
                                    else if (p.pin != null) pinFor = p to false
                                    else open(p)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(if (profiles.size <= 7) 30.dp else 18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                TvoButton(if (manage) "Terminé" else "Modifier les profils", { manage = !manage }, icon = if (manage) Icons.Default.Check else Icons.Default.Edit)
                if (!manage && profiles.size < MAX_PROFILES) TvoButton("Ajouter un profil", { onEdit("new") }, icon = Icons.Default.Add)
            }
        }
    }
    androidx.activity.compose.BackHandler(enabled = manage) { manage = false }
    // Une seule fois à l'arrivée (et si la liste change) : la sélection n'est jamais reprise pendant qu'on se déplace
    LaunchedEffect(profiles.size) { delay(80); runCatching { (profileReqs[lastProfileId] ?: profileReqs[start] ?: profileReqs[profiles.firstOrNull()?.id])?.requestFocus() } }
}

private fun prefsUi(ctx: android.content.Context) = ctx.applicationContext.getSharedPreferences("tvo_ui", android.content.Context.MODE_PRIVATE)

/** Tuile d'un profil : cadre blanc et prénom en blanc quand elle est choisie. OK maintenu : modifier ce profil. */
@Composable
private fun ProfileTile(p: Profile, manage: Boolean, blocked: Boolean, tile: androidx.compose.ui.unit.Dp, modifier: Modifier, onLong: () -> Unit, onClick: () -> Unit) {
    var on by remember { mutableStateOf(false) }
    val shape = SquircleShape(tile * 0.23f)
    // Largeur de la tuile, prénom compris : sinon la ligne dépasse et la dernière tuile est écrasée
    Column(Modifier.width(tile), horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick, onLongClick = onLong,
            modifier = modifier.onFocusChanged { on = it.hasFocus }.size(tile),
            shape = ClickableSurfaceDefaults.shape(shape),
            border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(4.dp, Color.White), shape = shape)),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
            colors = ClickableSurfaceDefaults.colors(containerColor = Color.Transparent, focusedContainerColor = Color.Transparent),
        ) {
            Avatar(p.name, p.color, tile, icon = p.icon, modifier = Modifier.graphicsLayer { alpha = if (blocked) 0.4f else 1f })
            if (manage) Box(Modifier.fillMaxSize().background(Color(0x80000000)), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Edit, "Modifier", Modifier.size(tile * 0.32f), tint = Color.White)
            } else if (p.pin != null) Box(Modifier.align(Alignment.TopEnd).padding(9.dp).size(26.dp).clip(RoundedCornerShape(50)).background(Color(0xB3000000)), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Lock, "Protégé par un code", Modifier.size(15.dp), tint = Color.White)
            }
        }
        Text(p.name, Modifier.padding(top = 14.dp).fillMaxWidth(), fontSize = if (tile < 130.dp) 17.sp else 19.sp, lineHeight = 24.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, color = if (on) Color.White else Color(0xFFC3C7D0), maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        val note = if (blocked) "Désactivé" else if (p.kids) "Enfant" else ""
        Text(note, fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold, color = if (blocked) Color(0xFFFF8A8A) else TvoColors.Success)
    }
}

/**
 * Créer ou modifier un profil. Le prénom s'écrit avec le clavier de la télé (comme la recherche) ; les boutons
 * sont hors de la partie qui défile : « Enregistrer » reste visible quelle que soit la taille du texte de la télé.
 */
@Composable
fun ProfileEditScreen(id: String, onDone: () -> Unit) {
    val store = Tvo.store
    val existing = store.profiles.value.firstOrNull { it.id == id }
    var name by rememberSaveable { mutableStateOf(existing?.name ?: "") }
    var color by rememberSaveable { mutableLongStateOf(existing?.color ?: Defaults.profileColors[store.profiles.value.size % Defaults.profileColors.size]) }
    var icon by rememberSaveable { mutableStateOf(existing?.icon ?: "") }
    androidx.compose.runtime.LaunchedEffect(color) { TvoColors.setAccent(color) }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { TvoColors.setAccent(store.currentProfile.value?.color) } }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val nameFr = remember { FocusRequester() }
    val colorFr = remember { FocusRequester() }
    val iconFr = remember { FocusRequester() }
    val saveFr = remember { FocusRequester() }
    var missing by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf(false) }
    fun save() {
        if (name.isBlank()) { missing = true; runCatching { nameFr.requestFocus() }; return }
        store.upsertProfile(existing?.id, name, color, icon, keepIcon = false)
        android.widget.Toast.makeText(ctx, "Profil enregistré", android.widget.Toast.LENGTH_SHORT).show()
        onDone()
    }
    if (asking && existing != null) return DeleteProfileAsk(existing, { asking = false }) { store.deleteProfile(existing.id); onDone() }

    Row(Modifier.fillMaxSize().background(PosterWall.Dark).drawBehind {
        drawRect(Brush.radialGradient(listOf(Color(color).copy(alpha = 0.42f), Color.Transparent), center = androidx.compose.ui.geometry.Offset(size.width * 0.19f, size.height * 0.45f), radius = size.width * 0.36f))
    }.padding(horizontal = 48.dp, vertical = 34.dp), horizontalArrangement = Arrangement.spacedBy(56.dp)) {
        // Aperçu : la tuile exactement comme sur « Qui regarde ? »
        Column(Modifier.width(270.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Avatar(name.ifBlank { "?" }, color, 190.dp, icon = icon.ifBlank { null })
            Text(name.ifBlank { "Prénom" }, Modifier.padding(top = 18.dp), fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, color = if (name.isBlank()) TvoColors.Muted else Color.White, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Text(if (existing == null) "Nouveau profil" else "Modifier le profil", fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Column(Modifier.weight(1f).verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 4.dp, vertical = 10.dp)) {
                EditLabel(if (missing && name.isBlank()) "Écris d'abord un prénom" else "Prénom", error = missing && name.isBlank())
                NameField(name, { name = it.take(16) }, nameFr)
                EditLabel("Couleur", Modifier.padding(top = 14.dp))
                Row(Modifier.enterOn(colorFr), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Defaults.profileColors.forEach { c ->
                        PickTile(c == color || (c == Defaults.profileColors[0] && color !in Defaults.profileColors), colorFr, c == color, { color = c }, 42.dp, Color(c), RoundedCornerShape(50)) { if (c == color) Icon(Icons.Default.Check, "Couleur choisie", Modifier.size(22.dp), tint = Color.White) }
                    }
                }
                // Icône du profil (mêmes icônes que sur le téléphone ; la 1re = initiale du prénom)
                EditLabel("Image", Modifier.padding(top = 14.dp))
                Column(Modifier.enterOn(iconFr), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PROFILE_ICONS.chunked(8).forEach { line ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            line.forEach { ic ->
                                PickTile(ic == icon || (ic.isEmpty() && icon !in PROFILE_ICONS), iconFr, ic == icon, { icon = ic }, 46.dp, if (ic == icon) Color(color) else Color.White.copy(alpha = 0.12f), SquircleShape(12.dp)) {
                                    if (ic.isEmpty()) Text(name.ifBlank { "A" }.take(1).uppercase(), fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = Color.White) else Text(ic, fontSize = 24.sp)
                                }
                            }
                        }
                    }
                }
            }
            // En descendant, la sélection arrive toujours sur « Enregistrer »
            Row(Modifier.padding(top = 8.dp).enterOn(saveFr), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TvoButton("Enregistrer", ::save, Modifier.focusRequester(saveFr), primary = true, icon = Icons.Default.Check)
                if (store.profiles.value.isNotEmpty()) TvoButton("Annuler", onDone)
                // Le profil principal ne se supprime pas depuis la télé
                if (existing != null && !store.isAdmin(existing)) TvoButton("Supprimer", { asking = true }, icon = Icons.Default.Delete)
            }
        }
    }
    LaunchedEffect(asking) { delay(80); runCatching { nameFr.requestFocus() } }
}

/** En entrant dans ce groupe à la télécommande, la sélection va sur [fr] (le choix actuel) et pas sur l'élément le plus proche. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
private fun Modifier.enterOn(fr: FocusRequester) = focusProperties { enter = { fr } }.focusGroup()

@Composable
private fun EditLabel(t: String, modifier: Modifier = Modifier, error: Boolean = false) =
    Text(t, modifier.padding(bottom = 7.dp), fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold, color = if (error) Color(0xFFFF8A8A) else Color(0xFFC3C7D0))

@Composable
private fun PickTile(entry: Boolean, fr: FocusRequester, on: Boolean, onClick: () -> Unit, size: androidx.compose.ui.unit.Dp, fill: Color, shape: androidx.compose.ui.graphics.Shape, content: @Composable () -> Unit) {
    Surface(onClick = onClick, modifier = (if (entry) Modifier.focusRequester(fr) else Modifier).size(size), shape = ClickableSurfaceDefaults.shape(shape),
        colors = ClickableSurfaceDefaults.colors(containerColor = fill, focusedContainerColor = fill, pressedContainerColor = fill),
        border = ClickableSurfaceDefaults.border(border = Border(BorderStroke(if (on) 2.dp else 0.dp, if (on) Color.White.copy(alpha = 0.75f) else Color.Transparent), shape = shape),
            focusedBorder = Border(BorderStroke(4.dp, Color.White), shape = shape)),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.16f)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
    }
}

/** Champ du prénom : OK ouvre le clavier de la télé, « Terminé » ou Retour le referme. */
@Composable
private fun NameField(value: String, onChange: (String) -> Unit, focus: FocusRequester) {
    var tf by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(value, androidx.compose.ui.text.TextRange(value.length))) }
    var focused by remember { mutableStateOf(false) }
    // Le relâchement de l'OK qui a ouvert la page ne doit pas ouvrir le clavier : il faut un appui complet dans le champ
    var okPressed by remember { mutableStateOf(false) }
    val kb = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val view = androidx.compose.ui.platform.LocalView.current
    val fm = androidx.compose.ui.platform.LocalFocusManager.current
    fun openKeyboard() {
        kb?.show()
        // Certaines télés ignorent la demande Compose : on passe aussi par le service clavier d'Android
        view.postDelayed({ (view.context.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager)
            ?.showSoftInput(view, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT) }, 80)
    }
    fun leave(d: androidx.compose.ui.focus.FocusDirection) { kb?.hide(); fm.moveFocus(d) }
    val shape = SquircleShape(14.dp)
    androidx.compose.foundation.text.BasicTextField(
        value = tf, onValueChange = { v -> tf = if (v.text.length <= 16) v else v.copy(text = v.text.take(16)); onChange(tf.text) }, singleLine = true,
        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Color.White),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(if (focused) Color.White else Color.Transparent),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words, imeAction = androidx.compose.ui.text.input.ImeAction.Done),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { leave(androidx.compose.ui.focus.FocusDirection.Down) }),
        modifier = Modifier.fillMaxWidth().focusRequester(focus).onFocusChanged { focused = it.isFocused }.onPreviewKeyEvent { e ->
            val n = e.nativeKeyEvent; val down = n.action == android.view.KeyEvent.ACTION_DOWN
            when (n.keyCode) {
                android.view.KeyEvent.KEYCODE_DPAD_CENTER, android.view.KeyEvent.KEYCODE_ENTER, android.view.KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                    if (down) okPressed = true else if (okPressed) { okPressed = false; openKeyboard() }; true }
                android.view.KeyEvent.KEYCODE_DPAD_DOWN -> { if (down) leave(androidx.compose.ui.focus.FocusDirection.Down); true }
                else -> false
            }
        },
        decorationBox = { inner ->
            Row(Modifier.fillMaxWidth().clip(shape).background(Color.White.copy(alpha = if (focused) 0.20f else 0.10f))
                .border(if (focused) 3.dp else 1.dp, if (focused) Color.White else Color.White.copy(alpha = 0.18f), shape).padding(horizontal = 18.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { if (tf.text.isEmpty()) Text("Prénom", fontSize = 22.sp, color = TvoColors.Muted); inner() }
                if (focused) Text("OK pour écrire", fontSize = 14.sp, color = Color(0xFFDDE1EA))
            }
        },
    )
}

/** Suppression : toujours demandée, la sélection est sur « Annuler ». */
@Composable
private fun DeleteProfileAsk(p: Profile, onCancel: () -> Unit, onDelete: () -> Unit) {
    androidx.activity.compose.BackHandler { onCancel() }
    val fr = remember { FocusRequester() }
    Column(Modifier.fillMaxSize().background(PosterWall.Dark), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Avatar(p.name, p.color, 130.dp, icon = p.icon)
        Text("Supprimer le profil « ${p.name} » ?", Modifier.padding(top = 24.dp), fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
        Text("Sa liste et ses films en cours seront effacés, sur la télé et le téléphone.", Modifier.padding(top = 8.dp, bottom = 28.dp), fontSize = 18.sp, color = Color(0xFFC3C7D0))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            TvoButton("Annuler", onCancel, Modifier.focusRequester(fr), primary = true)
            TvoButton("Supprimer", onDelete, icon = Icons.Default.Delete)
        }
    }
    LaunchedEffect(Unit) { delay(80); runCatching { fr.requestFocus() } }
}


/** Même empreinte que sur le téléphone (SHA-256 de "tvo-pin:" + code). */
fun pinHash(pin: String): String =
    java.security.MessageDigest.getInstance("SHA-256").digest("tvo-pin:$pin".toByteArray()).joinToString("") { "%02x".format(it) }

@Composable
private fun PinDialog(title: String, onCancel: () -> Unit, onSubmit: (String) -> Boolean) {
    androidx.activity.compose.BackHandler { onCancel() }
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

/** Icônes de profil, identiques au téléphone ("" = initiale du prénom). */
val PROFILE_ICONS = listOf("", "🦊", "🐼", "🐯", "🦁", "🐸", "🐙", "🦄", "🐶", "🐱", "🚀", "⭐", "🎮", "⚽", "🎧", "🍿")
