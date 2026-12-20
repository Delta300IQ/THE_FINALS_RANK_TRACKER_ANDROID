package com.example.finalsranktracker.ui

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.finalsranktracker.R

// ─────────────────────────────────────────────────────────────
// Jetons du système de design (règles d'usage : docs/DESIGN_SYSTEM.md)
// Aucun écran ne définit sa propre couleur, taille de texte ou rayon.
// ─────────────────────────────────────────────────────────────

internal val BarlowCondensed = FontFamily(
    Font(R.font.barlow_condensed_bold, FontWeight.Bold),
    Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_condensed_regular, FontWeight.Normal)
)

/**
 * Couleurs des menus de THE FINALS : fond ardoise, cartes sombres, or, et rouge pour les paramètres.
 * Le fond est trop clair pour du texte fin : tout se lit sur [bar], [panel] ou [raised] (texte ≥ 4,5:1, contours ≥ 3:1).
 */
internal object Tone {
    // Fond de l'app : halo clair au centre, ardoise sur les bords
    val glow = Color(0xFF8A9FB5)
    val slate = Color(0xFF525B6A)

    // Surfaces
    val bar = Color(0xFF14181E)     // Barres et cadres intérieurs
    val panel = Color(0xFF303039)   // Carte, feuille, dialogue
    val raised = Color(0xFF484D58)  // Contrôle posé sur une carte
    val line = Color(0xFF4C505B)    // Filet décoratif
    val edge = Color(0xFF6B7684)    // Contour d'une carte
    val control = Color(0xFF8F9BAB) // Contour d'un champ ou d'une case

    // Texte
    val text = Color(0xFFFFFFFF)
    val soft = Color(0xFFBFC3CB)
    val ink = Color(0xFF14181E)     // Sur fond blanc ou or

    // Identité
    val gold = Color(0xFFF7BB2A)    // Action principale, titres, prédiction
    val active = Color(0xFFFFFFFF)  // Élément sélectionné

    // Paramètres : le rouge du jeu
    val red = Color(0xFFD21F3C)
    val redEnd = Color(0xFFBE2E34)
    val redPanel = Color(0xFF651C2B)
    val redDeep = Color(0xFF491B26)
    val redSoft = Color(0xFFD8C6CA)
    val redSwitch = Color(0xFF9A6D78)

    // Sens. Le rouge vif du jeu sert aux aplats ; en texte fin il est éclairci pour rester lisible.
    val gain = Color(0xFF4ADE80)
    val loss = Color(0xFFFF6478)
    val lossFill = Color(0xFFFF0033)
    val warn = Color(0xFFFF9F43)

    // Saisons comparées (≥ 6,5:1 sur panel), dans cet ordre
    val series = listOf(Color(0xFF5CC8E8), Color(0xFFC79BFF), Color(0xFFFF8A5C), Color(0xFF8FD694), Color(0xFFFF8FC0), Color(0xFF9FB4FF))

    fun of(delta: Int?): Color = when {
        delta == null || delta == 0 -> soft
        delta > 0 -> gain
        else -> loss
    }

    /** Même sens que [of], pour une barre, une bougie ou une case. */
    fun fill(delta: Int): Color = if (delta == 0) soft else if (delta > 0) gain else lossFill
}

/** Reflet métallique de chaque ligue, mesuré sur les logos : nom du rang, score et jauge. */
internal class RankColors(private val light: Color, private val base: Color) {
    val text get() = Brush.verticalGradient(listOf(light, base))
    val bar get() = Brush.horizontalGradient(listOf(base, light))
}

internal fun rankColors(rankName: String): RankColors = when (rankName.substringBefore(" ")) {
    "Bronze" -> RankColors(Color(0xFFE3CEB7), Color(0xFFB98A68))
    "Silver" -> RankColors(Color(0xFFEEF1F3), Color(0xFFB4B7BD))
    "Gold" -> RankColors(Color(0xFFF0E3B4), Color(0xFFC9A455))
    "Platinum" -> RankColors(Color(0xFFF2F0EC), Color(0xFFB3AEA6))
    "Diamond" -> RankColors(Color(0xFFDDEFFA), Color(0xFF7FB3DA))
    "Ruby" -> RankColors(Color(0xFFF08B9C), Color(0xFFE0405A))
    else -> RankColors(Color.White, Color(0xFFBFC3CB))
}

/** Espacements, formes et textes. */
internal object Ui {
    // Grille de 4 dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val gap = 12.dp       // Entre deux cartes
    val screenH = 16.dp   // Marge latérale des écrans
    val touch = 48.dp     // Zone tactile minimale

    val radius = RoundedCornerShape(4.dp)
    val sheet = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
    val cut = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp) // Réservé à l'action principale

    // Mouvement : court, sans rebond. Compose suit le réglage Android « supprimer les animations ».
    const val FAST = 120
    const val NORMAL = 220
    const val SLIDE = 300 // Glissement d'une page entière

    // Textes. Barlow Condensed : titres, libellés, chiffres. [read] (police du système) : phrases à lire.
    private const val TNUM = "tnum" // Chiffres de largeur fixe : les scores ne bougent pas
    private fun barlow(size: Int, line: Int, weight: FontWeight, spacing: Float = 0f) =
        TextStyle(fontFamily = BarlowCondensed, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = spacing.sp, fontFeatureSettings = TNUM)

    val hero = barlow(68, 68, FontWeight.Bold)
    val figure = barlow(28, 32, FontWeight.Bold)
    val title = barlow(28, 32, FontWeight.Bold, 0.3f).copy(fontStyle = FontStyle.Italic)
    val heading = barlow(20, 24, FontWeight.Bold, 0.3f)
    val sectionTitle = barlow(18, 24, FontWeight.Bold, 0.8f).copy(fontStyle = FontStyle.Italic)
    val number = barlow(18, 24, FontWeight.Bold)
    val body = barlow(17, 22, FontWeight.SemiBold)
    val label = barlow(15, 20, FontWeight.SemiBold, 0.2f)
    val caption = barlow(14, 18, FontWeight.Normal, 0.2f)
    val read = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp)
}

/** Fond des menus du jeu. Le halo suit la taille de l'écran : il s'arrête toujours au bord du haut et du bas. */
internal fun Modifier.gameBackground(): Modifier = drawWithCache {
    val halo = Brush.radialGradient(listOf(Tone.glow, Tone.slate), radius = size.maxDimension / 2)
    onDrawBehind { drawRect(halo) }
}

/** Thème Material aux couleurs de l'app : dialogues, calendrier, menus et champs suivent la même police. */
@Composable
internal fun FinalsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Tone.gold, onPrimary = Tone.ink, primaryContainer = Tone.raised, onPrimaryContainer = Tone.text,
            secondary = Tone.soft, onSecondary = Tone.ink, secondaryContainer = Tone.raised, onSecondaryContainer = Tone.text,
            background = Tone.slate, onBackground = Tone.text,
            surface = Tone.panel, onSurface = Tone.text, surfaceVariant = Tone.raised, onSurfaceVariant = Tone.soft,
            surfaceContainer = Tone.panel, surfaceContainerHigh = Tone.panel, surfaceContainerHighest = Tone.raised,
            surfaceContainerLow = Tone.panel, surfaceTint = Color.Transparent,
            outline = Tone.control, outlineVariant = Tone.line, error = Tone.loss, onError = Tone.ink
        ),
        typography = Typography(
            headlineLarge = Ui.title, headlineMedium = Ui.title, headlineSmall = Ui.heading,
            titleLarge = Ui.heading, titleMedium = Ui.body, titleSmall = Ui.label,
            bodyLarge = Ui.body, bodyMedium = Ui.label, bodySmall = Ui.caption,
            labelLarge = Ui.label, labelMedium = Ui.caption, labelSmall = Ui.caption
        ),
        shapes = Shapes(extraSmall = Ui.radius, small = Ui.radius, medium = Ui.radius, large = Ui.radius, extraLarge = Ui.radius),
        content = content
    )
}
