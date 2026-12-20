package com.example.finalsranktracker.ui

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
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

/** Couleurs. Contrastes mesurés sur [base], [panel] et [raised] : texte ≥ 4,5:1, contours de contrôle ≥ 3:1. */
internal object Tone {
    // Surfaces, de la plus profonde à la plus proche
    val base = Color(0xFF161B22)    // Fond de l'app
    val panel = Color(0xFF1F2630)   // Groupe de contenu, feuille, dialogue
    val raised = Color(0xFF2B3440)  // Contrôle posé sur un groupe
    val line = Color(0xFF3A4655)    // Filet décoratif
    val control = Color(0xFF7B8BA0) // Contour d'un champ ou d'une case

    // Texte
    val text = Color(0xFFF5F7FA)
    val soft = Color(0xFFB3BECC)
    val ink = Color(0xFF161B22)     // Sur fond blanc ou or

    // Identité
    val gold = Color(0xFFF7BB2A)    // Action principale, prédiction
    val active = Color(0xFFFFFFFF)  // Élément sélectionné
    val brand = Color(0xFFD11E3C)   // Bandeau des réglages

    // Sens. Toujours doublés d'un signe, d'une flèche ou d'une forme.
    val gain = Color(0xFF4ADE80)
    val loss = Color(0xFFFF6B70)
    val warn = Color(0xFFFF9F43)

    // Saisons comparées (≥ 6,5:1 sur panel), dans cet ordre
    val series = listOf(Color(0xFF5CC8E8), Color(0xFFC79BFF), Color(0xFFFF8A5C), Color(0xFF8FD694), Color(0xFFFF8FC0), Color(0xFF9FB4FF))

    fun of(delta: Int?): Color = when {
        delta == null || delta == 0 -> soft
        delta > 0 -> gain
        else -> loss
    }
}

/** Teinte du métal de chaque ligue, mesurée sur les logos puis éclaircie pour rester lisible en texte. */
internal fun rankTone(rankName: String): Color = when (rankName.substringBefore(" ")) {
    "Bronze" -> Color(0xFFC99A77)
    "Silver" -> Color(0xFFC3C8D0)
    "Gold" -> Color(0xFFDDB866)
    "Platinum" -> Color(0xFFD5D0C6)
    "Diamond" -> Color(0xFF8CC0E6)
    "Ruby" -> Color(0xFFF0687F)
    else -> Color(0xFFB3BECC)
}

/** Espacements, formes et textes. */
internal object Ui {
    // Grille de 4 dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val section = 32.dp   // Entre deux sections d'un écran
    val screenH = 16.dp   // Marge latérale des écrans
    val touch = 48.dp     // Zone tactile minimale

    val radius = RoundedCornerShape(4.dp)
    val sheet = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
    val cut = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp) // Réservé à l'action principale

    // Mouvement : court, sans rebond. Compose suit le réglage Android « supprimer les animations ».
    const val FAST = 120
    const val NORMAL = 220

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

/** Thème Material aux couleurs de l'app : dialogues, calendrier, menus et champs suivent la même police. */
@Composable
internal fun FinalsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Tone.gold, onPrimary = Tone.ink, primaryContainer = Tone.raised, onPrimaryContainer = Tone.text,
            secondary = Tone.soft, onSecondary = Tone.ink, secondaryContainer = Tone.raised, onSecondaryContainer = Tone.text,
            background = Tone.base, onBackground = Tone.text,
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
