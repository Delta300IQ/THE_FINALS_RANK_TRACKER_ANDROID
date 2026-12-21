package com.example.finalsranktracker.ui

import android.graphics.BitmapFactory
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.finalsranktracker.formatNum
import kotlinx.coroutines.delay
import kotlin.math.abs

// ── Surfaces et titres ──────────────────────────────────────

/** Écran posé par-dessus un autre : il peint son propre fond (GameBackdrop, ou le rouge des Paramètres) et aucun appui ne traverse. */
internal fun Modifier.screen(): Modifier = fillMaxSize().pointerInput(Unit) {}

/** Colonne centrée de 640 dp au plus : sur grand écran, un libellé reste près de sa valeur. */
internal fun Modifier.readable(): Modifier = wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = 640.dp).fillMaxWidth()

/** Carte sombre au contour fin, posée sur le fond du jeu. */
internal fun Modifier.panel(color: Color = Tone.panel, edge: Color = Tone.edge): Modifier = clip(Ui.radius).background(color).border(1.dp, edge, Ui.radius)

@Composable
internal fun Panel(modifier: Modifier = Modifier, padding: Dp = Ui.lg, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().panel().padding(padding), content = content)

@Composable
internal fun Rule(modifier: Modifier = Modifier, color: Color = Tone.line) = Box(modifier.fillMaxWidth().height(1.dp).background(color))

/** Titre de section, annoncé comme titre par TalkBack. */
@Composable
internal fun SectionTitle(text: String, modifier: Modifier = Modifier, color: Color = Tone.gold, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text.uppercase(), style = Ui.sectionTitle, color = color, modifier = Modifier.weight(1f).semantics { heading() })
        trailing()
    }
}

// ── Mouvement ───────────────────────────────────────────────

/** Les pages glissent côte à côte : la suivante arrive par la droite, la précédente par la gauche. */
internal fun slidePages(forward: Boolean): ContentTransform {
    val side = if (forward) 1 else -1
    return slideInHorizontally(tween(Ui.SLIDE)) { side * it } togetherWith slideOutHorizontally(tween(Ui.SLIDE)) { -side * it }
}

// ── Emblèmes ────────────────────────────────────────────────

private val emblemCache = HashMap<Pair<Int, Int>, ImageBitmap>()

/**
 * Emblème de rang, décodé une seule fois et à la taille affichée. Les images font 1 024 px :
 * painterResource les redécoderait en entier à chaque ligne de l'historique.
 */
@Composable
internal fun Emblem(res: Int, size: Dp, modifier: Modifier = Modifier) {
    val resources = LocalContext.current.resources
    val px = with(LocalDensity.current) { size.roundToPx() }.coerceAtLeast(1)
    val sample = Integer.highestOneBit((1024 / px).coerceAtLeast(1))
    val bitmap = remember(res, sample) {
        emblemCache.getOrPut(res to sample) {
            BitmapFactory.decodeResource(resources, res, BitmapFactory.Options().apply { inSampleSize = sample; inScaled = false }).asImageBitmap()
        }
    }
    Image(bitmap, null, modifier.size(size), filterQuality = FilterQuality.Medium)
}

// ── Chiffres ────────────────────────────────────────────────

/** Flèche de sens : la couleur n'est jamais le seul indice. */
@Composable
internal fun DeltaArrow(delta: Int, size: Dp = 10.dp, color: Color = Tone.of(delta)) {
    if (delta == 0) return
    Canvas(Modifier.size(size)) {
        val up = delta > 0
        val h = this.size.height * 0.86f
        val top = (this.size.height - h) / 2
        drawPath(Path().apply {
            moveTo(this@Canvas.size.width / 2, if (up) top else top + h)
            lineTo(this@Canvas.size.width, if (up) top + h else top)
            lineTo(0f, if (up) top + h else top)
            close()
        }, color)
    }
}

internal fun signed(n: Int): String = (if (n > 0) "+" else if (n < 0) "−" else "") + formatNum(abs(n))

/** Variation de RS : flèche, signe et couleur. */
@Composable
internal fun Delta(delta: Int, style: TextStyle = Ui.number, suffix: String? = null, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (delta != 0) {
            DeltaArrow(delta, size = (style.fontSize.value * 0.58f).dp)
            Spacer(Modifier.width(5.dp))
        }
        Text(signed(delta), style = style, color = Tone.of(delta), maxLines = 1, softWrap = false)
        if (suffix != null) FitText("  $suffix", Ui.label, Tone.soft)
    }
}

/** Gains et pertes d'un jour en deux chiffres fléchés, lus en toutes lettres par TalkBack. */
@Composable
internal fun GainLoss(gains: Int, losses: Int, spoken: String, modifier: Modifier = Modifier) {
    Row(modifier.clearAndSetSemantics { contentDescription = spoken }, verticalAlignment = Alignment.CenterVertically) {
        listOf(gains to 1, losses to -1).filter { it.first > 0 }.forEachIndexed { i, (n, sign) ->
            if (i > 0) Spacer(Modifier.width(Ui.sm))
            DeltaArrow(sign, size = 8.dp)
            Spacer(Modifier.width(3.dp))
            Text("$n", style = Ui.label, color = Tone.soft)
        }
    }
}

/** Texte sur une ligne, réduit si besoin pour tenir dans la largeur (petit écran, très grande police). [like] : texte le plus large d'une série, pour une taille commune. */
@Composable
internal fun FitText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier, brush: Brush? = null, like: String = text) {
    BoxWithConstraints(modifier) {
        val measurer = rememberTextMeasurer()
        val limit = constraints.maxWidth * 0.96f // Marge : les arrondis de largeur rogneraient la dernière lettre
        // Un nombre est mesuré avec des zéros : sa taille ne change pas pendant qu'il défile
        val sample = like.map { if (it.isDigit()) '0' else it }.joinToString("")
        val fitted = remember(sample, style, limit, measurer) {
            val w = measurer.measure(sample, style, softWrap = false, maxLines = 1).size.width
            if (w <= limit || w == 0) return@remember style
            val k = limit / w
            style.copy(fontSize = style.fontSize * k, lineHeight = style.lineHeight * k, letterSpacing = 0.sp)
        }
        // Le reflet (brush) ne change jamais la mesure : il s'ajoute après coup
        if (brush != null) Text(text, style = fitted.copy(brush = brush), maxLines = 1, softWrap = false)
        else Text(text, style = fitted, color = color, maxLines = 1, softWrap = false)
    }
}

/** Chiffre clé : libellé au-dessus, valeur en dessous, précision facultative. */
@Composable
internal fun Figure(label: String, value: String, modifier: Modifier = Modifier, color: Color = Tone.text, note: String? = null, style: TextStyle = Ui.figure) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        FitText(label, Ui.caption, Tone.soft)
        FitText(value, style, color)
        if (note != null) Text(note, style = Ui.caption, color = Tone.soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ── Actions ─────────────────────────────────────────────────

/** Action principale : bloc or au coin coupé. Une seule par écran. */
@Composable
internal fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, color: Color = Tone.gold, onClick: () -> Unit) {
    Box(
        modifier
            .heightIn(min = 52.dp)
            .clip(Ui.cut)
            .background(if (enabled) color else Tone.raised)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = Ui.lg, vertical = Ui.sm),
        contentAlignment = Alignment.Center
    ) {
        Text(text.uppercase(), style = Ui.number.copy(fontStyle = FontStyle.Italic, letterSpacing = 0.6.sp), color = if (enabled) Tone.ink else Tone.soft, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun SecondaryButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, color: Color = Tone.text, onClick: () -> Unit) {
    Row(
        modifier
            .heightIn(min = Ui.touch)
            .clip(Ui.radius)
            .background(Tone.raised)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Ui.lg, vertical = Ui.sm),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) { Icon(icon, null, tint = color, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(Ui.sm)) }
        Text(text, style = Ui.body, color = color, textAlign = TextAlign.Center)
    }
}

/** Action discrète, texte seul. */
@Composable
internal fun TextAction(text: String, modifier: Modifier = Modifier, color: Color = Tone.gold, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier
            .heightIn(min = Ui.touch)
            .clip(Ui.radius)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = Ui.md),
        contentAlignment = Alignment.Center
    ) { Text(text, style = Ui.body, color = if (enabled) color else Tone.soft.copy(alpha = 0.6f)) }
}

/** Bouton icône, zone tactile de 48 dp. */
@Composable
internal fun IconTile(icon: ImageVector, contentDescription: String, tint: Color = Tone.text, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.size(Ui.touch).clip(Ui.radius).clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, contentDescription, tint = if (enabled) tint else tint.copy(alpha = 0.3f), modifier = Modifier.size(24.dp)) }
}

// ── Choix ───────────────────────────────────────────────────

/** Choix exclusif entre 2 à 4 options courtes : l'option active est un bloc blanc, comme dans les menus du jeu. */
@Composable
internal fun <T> Segmented(options: List<Pair<T, String>>, selected: T, modifier: Modifier = Modifier, track: Color = Tone.raised, onSelect: (T) -> Unit) {
    val widest = options.maxOf { it.second.length }.let { n -> options.first { it.second.length == n }.second }
    Row(modifier.clip(Ui.radius).background(track).selectableGroup()) {
        options.forEach { (value, label) ->
            val on = value == selected
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = Ui.touch)
                    .padding(Ui.xs)
                    .clip(Ui.radius)
                    .background(if (on) Tone.active else Color.Transparent)
                    .selectable(selected = on, role = Role.RadioButton) { onSelect(value) }
                    .padding(horizontal = Ui.xs),
                contentAlignment = Alignment.Center
            ) { FitText(label, Ui.body, if (on) Tone.ink else Tone.soft, like = widest) }
        }
    }
}

/** Étiquette activable. Visible sur 40 dp, tactile sur 48 dp. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Chip(
    text: String, selected: Boolean, modifier: Modifier = Modifier, icon: ImageVector? = null, role: Role = Role.Checkbox,
    swatch: Color? = null, onLongClick: (() -> Unit)? = null, onClick: () -> Unit
) {
    Box(
        modifier
            .heightIn(min = Ui.touch)
            .combinedClickable(
                interactionSource = null, indication = ripple(bounded = false), role = role,
                onLongClick = onLongClick, onClick = onClick
            )
            .semantics { this.selected = selected },
        contentAlignment = Alignment.Center
    ) {
        Row(
            Modifier
                .then(if (modifier != Modifier) Modifier.fillMaxWidth() else Modifier)
                .heightIn(min = 40.dp)
                .background(if (selected) Tone.active else Tone.raised, Ui.radius)
                .padding(horizontal = Ui.md, vertical = Ui.xs),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
        ) {
            val ink = if (selected) Tone.ink else Tone.text
            if (swatch != null) { Box(Modifier.size(width = 14.dp, height = 4.dp).background(swatch)); Spacer(Modifier.width(6.dp)) }
            if (icon != null) { Icon(icon, null, tint = ink, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)) }
            Text(text, style = Ui.label.copy(fontSize = 16.sp), color = ink, maxLines = 1, softWrap = false)
        }
    }
}

/** Interrupteur or, ou blanc sur rouge dans les paramètres. */
@Composable
internal fun AppSwitch(checked: Boolean, red: Boolean = false) = Switch(
    checked = checked, onCheckedChange = null,
    colors = SwitchDefaults.colors(
        checkedThumbColor = if (red) Color.White else Tone.ink, checkedTrackColor = if (red) Tone.redSwitch else Tone.gold,
        uncheckedThumbColor = if (red) Tone.redSoft else Tone.soft, uncheckedTrackColor = if (red) Tone.redDeep else Color.Transparent,
        uncheckedBorderColor = if (red) Tone.redSwitch else Tone.control
    )
)

// ── Saisie ──────────────────────────────────────────────────

@Composable
internal fun AppField(
    value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier, placeholder: String? = null, label: String? = null,
    style: TextStyle = Ui.body, suffix: String? = null, isError: Boolean = false, enabled: Boolean = true,
    keyboard: KeyboardOptions = KeyboardOptions.Default, actions: KeyboardActions = KeyboardActions.Default
) = OutlinedTextField(
    value = value, onValueChange = onValueChange, modifier = modifier.fillMaxWidth(), singleLine = true, enabled = enabled, isError = isError,
    textStyle = style.copy(color = Tone.text), shape = Ui.radius, keyboardOptions = keyboard, keyboardActions = actions,
    placeholder = placeholder?.let { { Text(it, style = Ui.body, color = Tone.soft) } },
    label = label?.let { { Text(it, style = Ui.caption) } },
    suffix = suffix?.let { { Text(it, style = Ui.body, color = Tone.soft) } },
    colors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Tone.gold, unfocusedBorderColor = Tone.control, cursorColor = Tone.gold,
        focusedLabelColor = Tone.soft, unfocusedLabelColor = Tone.soft, errorBorderColor = Tone.warn, errorLabelColor = Tone.warn, errorCursorColor = Tone.warn
    )
)

// ── Fenêtres ────────────────────────────────────────────────

@Composable
internal fun AppDialog(
    title: String, confirm: String, dismiss: String?, onConfirm: () -> Unit, onDismiss: () -> Unit,
    danger: Boolean = false, confirmEnabled: Boolean = true, message: String? = null, content: (@Composable ColumnScope.() -> Unit)? = null
) = AlertDialog(
    modifier = Modifier.widthIn(max = (LocalConfiguration.current.screenWidthDp - 32).dp), // Marge gardée sur petit écran
    onDismissRequest = onDismiss, containerColor = Tone.panel, shape = Ui.radius, tonalElevation = 0.dp,
    title = { Text(title, style = Ui.heading, color = Tone.text) },
    text = {
        Column {
            if (message != null) Text(message, style = Ui.read, color = Tone.soft)
            if (content != null) { if (message != null) Spacer(Modifier.height(Ui.md)); content() }
        }
    },
    confirmButton = { TextAction(confirm, color = if (danger) Tone.loss else Tone.gold, enabled = confirmEnabled, onClick = onConfirm) },
    dismissButton = dismiss?.let { { TextAction(it, color = Tone.soft, onClick = onDismiss) } }
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppSheet(title: String, onDismiss: () -> Unit, action: @Composable () -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        modifier = Modifier.statusBarsPadding(), // Pleine hauteur : s'arrête sous la barre d'état
        onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Tone.panel, shape = Ui.sheet, tonalElevation = 0.dp,
        dragHandle = { Box(Modifier.padding(top = Ui.md, bottom = Ui.xs).size(width = 36.dp, height = 4.dp).background(Tone.control, Ui.radius)) }
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = Ui.screenH).padding(bottom = Ui.lg)) {
            Row(Modifier.fillMaxWidth().heightIn(min = Ui.touch), verticalAlignment = Alignment.CenterVertically) {
                Text(title.uppercase(), style = Ui.heading.copy(fontSize = 22.sp, lineHeight = 26.sp, fontStyle = FontStyle.Italic), color = Tone.text, modifier = Modifier.weight(1f).semantics { heading() })
                action()
            }
            Spacer(Modifier.height(Ui.sm))
            content()
        }
    }
}

// ── Messages passagers ──────────────────────────────────────

/** Résultat d'une action, avec annulation possible. */
internal class Notice(val text: String, val color: Color = Tone.text, val action: String? = null, val onAction: () -> Unit = {})

@Composable
internal fun NoticeHost(notice: Notice?, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val a11y = LocalAccessibilityManager.current
    LaunchedEffect(notice) {
        if (notice != null) {
            val base = if (notice.action != null) 6000L else 3500L
            // TalkBack et le réglage « délai d'action » d'Android peuvent allonger la durée
            delay(a11y?.calculateRecommendedTimeoutMillis(base, containsText = true, containsControls = notice.action != null) ?: base)
            onDone()
        }
    }
    if (notice == null) return
    Row(
        modifier
            .padding(horizontal = Ui.screenH, vertical = Ui.sm)
            .fillMaxWidth()
            .background(Tone.raised, Ui.radius)
            .border(1.dp, Tone.edge, Ui.radius)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(start = Ui.lg, end = Ui.xs)
            .heightIn(min = Ui.touch),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(notice.text, style = Ui.body, color = notice.color, modifier = Modifier.weight(1f).padding(vertical = Ui.md))
        if (notice.action != null) TextAction(notice.action) { notice.onAction(); onDone() }
    }
}
