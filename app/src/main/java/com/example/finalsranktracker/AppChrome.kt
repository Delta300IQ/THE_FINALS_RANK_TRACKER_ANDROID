package com.example.finalsranktracker

import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import com.example.finalsranktracker.ui.IconTile
import com.example.finalsranktracker.ui.Ui
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

// ─────────────────────────────────────────────────────────────
// Éléments communs : police, carte, en-tête, sélecteur de saison
// ─────────────────────────────────────────────────────────────
// Barlow Condensed — ajouter dans app/src/main/res/font/ :
// barlow_condensed_bold.ttf, barlow_condensed_semibold.ttf, barlow_condensed_regular.ttf
// puis dans themes.xml ou directement via FontFamily ci-dessous.
// Si les fichiers ne sont pas encore ajoutés, remplacer BarlowCondensed par FontFamily.Default.
internal val BarlowCondensed = androidx.compose.ui.text.font.FontFamily(
    androidx.compose.ui.text.font.Font(R.font.barlow_condensed_bold, FontWeight.Bold),
    androidx.compose.ui.text.font.Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold),
    androidx.compose.ui.text.font.Font(R.font.barlow_condensed_regular, FontWeight.Normal)
)

// Design plat The Finals — surface sombre
internal fun Modifier.finalsCard(
    palette: Palette,
    cornerRadius: androidx.compose.ui.unit.Dp = 4.dp,
    baseColor: Color? = null,
    accentColor: Color? = null
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    val bg = baseColor ?: palette.surface
    val borderColor = accentColor ?: palette.border
    return this
        .background(bg, shape)
        .border(1.dp, borderColor, shape)
}

@Composable
internal fun HeaderSection(eyebrow: String, title: String, playerProfile: PlayerProfile?, palette: Palette, settingsLabel: String, onSettingsClick: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(modifier = Modifier.weight(1f)) {
            // Ligne du haut : pseudo + place au classement (ou l'accroche si pas de profil)
            val hasName = playerProfile != null && playerProfile.name.isNotBlank()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (hasName) playerProfile!!.name.uppercase() else eyebrow.uppercase(),
                    style = Ui.caption.copy(letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold, fontSize = 14.sp),
                    color = Color.White, maxLines = 1
                )
                val globalRank = playerProfile?.globalRank
                if (hasName && globalRank != null && globalRank > 0) {
                    Spacer(Modifier.width(Ui.sm))
                    Text(text = "#${formatNum(globalRank)}", style = Ui.number.copy(fontSize = 14.sp), color = Color.White.copy(alpha = 0.8f))
                    val change = playerProfile.rankChange
                    if (change != null && change != 0) {
                        Text(text = (if (change > 0) " ▲" else " ▼") + abs(change), style = Ui.number.copy(fontSize = 13.sp), color = if (change > 0) palette.green else palette.red)
                    }
                }
            }
            Text(text = title.uppercase(), style = Ui.title, color = palette.accent)
        }
        IconTile(icon = Icons.Filled.Settings, contentDescription = settingsLabel, onClick = onSettingsClick)
    }
}

@Composable
internal fun SeasonLanguageSelector(selectedSeason: Int, isEnglish: Boolean, seasonLabel: String, palette: Palette, maxSeason: Int, onPreviousSeason: () -> Unit, onNextSeason: () -> Unit, onToggleLanguage: (Boolean) -> Unit) {
    // Sélecteur de saison pleine largeur : flèches de 48 dp, saison en cours signalée
    Row(
        modifier = Modifier.fillMaxWidth().background(Ui.ink.copy(alpha = 0.85f), Ui.radius),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconTile(
            icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
            contentDescription = stringsFor(isEnglish).previousSeason,
            tint = palette.accent, enabled = selectedSeason > 1, bordered = false, onClick = onPreviousSeason
        )
        Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text(text = "$seasonLabel $selectedSeason".uppercase(), style = Ui.label.copy(fontSize = 17.sp, fontStyle = FontStyle.Italic), color = Color.White)
            if (selectedSeason == CURRENT_SEASON) {
                // Jours restants avant la fin de saison (date de season.json) ; « LIVE » si la date est inconnue
                val ctx = LocalContext.current
                val daysLeft = remember(selectedSeason) { daysUntilSeasonEnd(ctx) }
                val str = stringsFor(isEnglish)
                val urgent = daysLeft != null && daysLeft <= 7
                Spacer(Modifier.width(Ui.sm))
                Text(
                    text = when (daysLeft) { null -> str.live; 1 -> str.daysLeftOne; else -> str.daysLeftMany.format(daysLeft) },
                    style = Ui.caption.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.sp),
                    color = if (urgent) Color.White else Color.Black,
                    modifier = Modifier
                        .background(if (urgent) palette.red else palette.accent, Ui.radius)
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                        .then(if (daysLeft != null) Modifier.semantics { contentDescription = str.seasonEndsIn.format(daysLeft) } else Modifier)
                )
            }
        }
        IconTile(
            icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = stringsFor(isEnglish).nextSeason,
            tint = palette.accent, enabled = selectedSeason < maxSeason, bordered = false, onClick = onNextSeason
        )
    }
}
