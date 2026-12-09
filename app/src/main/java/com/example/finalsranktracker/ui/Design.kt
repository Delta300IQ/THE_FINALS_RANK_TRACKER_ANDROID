package com.example.finalsranktracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.finalsranktracker.BarlowCondensed

/**
 * Système visuel de l'app (inspiré des menus de THE FINALS) :
 * — Barlow Condensed partout, chiffres tabulaires pour que les scores ne "dansent" pas.
 * — Coins presque droits (4 dp), coin coupé réservé aux actions principales.
 * — États actifs : bloc blanc + texte noir (comme les onglets du jeu). Jaune = action principale.
 * — Taille de texte minimale : 12 sp. Zones tactiles minimales : 48 dp.
 */
internal object Ui {
    // Espacements (grille de 4 dp)
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val screenH = 16.dp
    val touch = 48.dp

    // Couleurs de structure (complètent Palette)
    val ink = Color(0xFF14181E)        // Barre de navigation, champs
    val inkRaised = Color(0xFF1E242C)  // Boutons secondaires
    val line = Color(0xFF3A4250)       // Séparateurs discrets
    val idle = Color(0xFF9AA8B4)       // Texte inactif lisible sur fond sombre (contraste > 4.5:1)

    val radius = RoundedCornerShape(4.dp)
    val cut = CutCornerShape(topStart = 0.dp, topEnd = 10.dp, bottomEnd = 0.dp, bottomStart = 10.dp)

    // Échelle typographique
    private const val TNUM = "tnum"
    val display = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 52.sp, lineHeight = 54.sp, fontFeatureSettings = TNUM)
    val title = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic, fontSize = 30.sp, lineHeight = 32.sp, letterSpacing = 0.5.sp)
    val headline = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 24.sp, letterSpacing = 1.sp)
    val label = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 18.sp, letterSpacing = 1.2.sp)
    val body = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 21.sp)
    val caption = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 17.sp, letterSpacing = 0.3.sp)
    val number = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 16.sp, fontFeatureSettings = TNUM)
}

/** Bouton icône carré 48 dp (zone tactile accessible), bordure fine. */
@Composable
internal fun IconTile(
    icon: ImageVector,
    contentDescription: String,
    tint: Color = Color.White,
    enabled: Boolean = true,
    bordered: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(Ui.touch)
            .then(if (bordered) Modifier.border(1.dp, Ui.line, Ui.radius) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = if (enabled) tint else tint.copy(alpha = 0.3f), modifier = Modifier.size(22.dp))
    }
}

/** Bouton principal : bloc jaune, coin coupé, texte noir italique en capitales (style "PLAY" du jeu). */
@Composable
internal fun PrimaryButton(text: String, accent: Color, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .heightIn(min = 52.dp)
            .background(if (enabled) accent else accent.copy(alpha = 0.35f), Ui.cut)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = Ui.lg),
        contentAlignment = Alignment.Center
    ) {
        Text(text.uppercase(), style = Ui.label.copy(fontSize = 17.sp, fontStyle = FontStyle.Italic), color = Color.Black)
    }
}

/** Bouton secondaire : fond sombre, bordure, texte blanc. */
@Composable
internal fun SecondaryButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, textColor: Color = Color.White, onClick: () -> Unit) {
    Row(
        modifier = modifier
            .heightIn(min = 52.dp)
            .background(Ui.inkRaised, Ui.radius)
            .border(1.dp, Ui.line, Ui.radius)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Ui.lg),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = textColor, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(Ui.sm))
        }
        Text(text.uppercase(), style = Ui.label.copy(fontStyle = FontStyle.Italic), color = textColor)
    }
}

/** Ligne de lien / action (pleine largeur, 56 dp, chevron à droite). */
@Composable
internal fun LinkRow(text: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .background(Ui.ink, Ui.radius)
            .border(1.dp, Ui.line, Ui.radius)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Ui.lg),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text.uppercase(), style = Ui.label.copy(fontSize = 15.sp, fontStyle = FontStyle.Italic), color = Color.White, modifier = Modifier.weight(1f))
        Icon(icon, contentDescription = null, tint = Ui.idle, modifier = Modifier.size(20.dp))
    }
}
