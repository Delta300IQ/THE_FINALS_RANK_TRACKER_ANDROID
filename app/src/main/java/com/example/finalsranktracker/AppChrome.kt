package com.example.finalsranktracker

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.finalsranktracker.ui.*
import kotlin.math.abs

// ─────────────────────────────────────────────────────────────
// Cadre de l'app : barre du haut (saison, réglages) et barre du bas (onglets, ajout)
// ─────────────────────────────────────────────────────────────

/** La même partout, en blocs sombres sur le fond du jeu : la saison choisie s'applique aux trois onglets. */
@Composable
internal fun TopBar(season: Int, allSeasons: Map<Int, List<RankEntry>>, syncing: Boolean, s: Strings, onSeason: (Int) -> Unit, onSettings: () -> Unit) {
    val ctx = LocalContext.current
    val maxSeason = maxOf(CURRENT_SEASON, allSeasons.keys.maxOrNull() ?: CURRENT_SEASON)
    var menu by remember { mutableStateOf(false) }
    val daysLeft = if (season == CURRENT_SEASON) daysUntilSeasonEnd(ctx) else null
    val over = (seasonEndMillis(ctx, CURRENT_SEASON) ?: Long.MAX_VALUE) < System.currentTimeMillis()
    Column(Modifier.fillMaxWidth().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = Ui.screenH, vertical = Ui.xs), horizontalArrangement = Arrangement.spacedBy(Ui.sm)) {
            Row(Modifier.weight(1f).background(Tone.bar.copy(alpha = 0.85f), Ui.radius), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconTile(Icons.AutoMirrored.Filled.KeyboardArrowLeft, s.previousSeason, tint = Tone.gold, enabled = season > 1) { onSeason(season - 1) }
                Box {
                    Column(
                        Modifier.clip(Ui.radius).clickable(onClickLabel = s.chooseSeason, role = Role.DropdownList) { menu = true }
                            .heightIn(min = Ui.touch).widthIn(min = 112.dp).padding(horizontal = Ui.sm),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                    ) {
                        Text((s.season + " $season").uppercase(), style = Ui.heading.copy(fontStyle = FontStyle.Italic, lineHeight = 22.sp), color = Tone.text, maxLines = 1)
                        Text(
                            when {
                                season < CURRENT_SEASON || (season == CURRENT_SEASON && over) -> s.seasonEnded
                                season > CURRENT_SEASON && !over -> s.seasonUpcoming
                                daysLeft == null -> s.live
                                daysLeft == 1 -> s.daysLeftOne
                                else -> s.daysLeftMany.format(daysLeft)
                            },
                            style = Ui.caption.copy(lineHeight = 16.sp), color = if (daysLeft != null && daysLeft <= 7) Tone.warn else Tone.soft, maxLines = 1
                        )
                    }
                    DropdownMenu(menu, { menu = false }, containerColor = Tone.raised, shape = Ui.radius) {
                        for (n in maxSeason downTo 1) {
                            val count = allSeasons[n]?.size ?: 0
                            // Les saisons vides restent accessibles par les flèches
                            if (count == 0 && n != maxSeason && n != season) continue
                            DropdownMenuItem(
                                text = { Text(s.season + " $n", style = Ui.body, color = if (n == season) Tone.gold else Tone.text) },
                                trailingIcon = { Text("$count " + s.matches.lowercase(), style = Ui.label, color = Tone.soft) },
                                onClick = { menu = false; onSeason(n) }
                            )
                        }
                    }
                }
                IconTile(Icons.AutoMirrored.Filled.KeyboardArrowRight, s.nextSeason, tint = Tone.gold, enabled = season < maxSeason) { onSeason(season + 1) }
            }
            Box(Modifier.background(Tone.bar.copy(alpha = 0.85f), Ui.radius)) { IconTile(Icons.Filled.Settings, s.settingsTitle, onClick = onSettings) }
        }
        // Synchronisation : filet animé sous la barre, sans bloquer l'écran
        if (syncing) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp), color = Tone.gold, trackColor = Tone.raised)
        else Spacer(Modifier.height(2.dp))
    }
}

/** Onglets et ajout d'un match dans la même barre : le + ne recouvre plus rien et reste sous le pouce. */
@Composable
internal fun BottomBar(current: AppTab, s: Strings, onTab: (AppTab) -> Unit, onAdd: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(Tone.bar)) {
        Rule()
        // Le carré blanc glisse d'un onglet à l'autre, au rythme de la page qui change
        val slot by animateFloatAsState(current.ordinal.toFloat(), tween(Ui.SLIDE), label = "onglet")
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(Ui.sm).drawBehind {
                val w = (size.width - 3 * Ui.xs.toPx()) / 4
                drawRoundRect(Tone.active, Offset(slot * (w + Ui.xs.toPx()), 0f), Size(w, size.height), CornerRadius(4.dp.toPx()))
            },
            horizontalArrangement = Arrangement.spacedBy(Ui.xs)
        ) {
            val item = Modifier.weight(1f)
            // Icône et libellé foncent à mesure que le carré passe dessous
            val cover = { tab: AppTab -> (1f - abs(slot - tab.ordinal)).coerceIn(0f, 1f) }
            BarItem(Icons.Filled.Home, s.tabHome, current == AppTab.HOME, cover(AppTab.HOME), item) { onTab(AppTab.HOME) }
            BarItem(Glyph.stats, s.tabStats, current == AppTab.STATS, cover(AppTab.STATS), item) { onTab(AppTab.STATS) }
            BarItem(Icons.AutoMirrored.Filled.List, s.tabHistory, current == AppTab.HISTORY, cover(AppTab.HISTORY), item) { onTab(AppTab.HISTORY) }
            Column(
                item.height(56.dp).clip(Ui.cut).background(Tone.gold).clickable(onClickLabel = s.addMatchTitle, role = Role.Button, onClick = onAdd),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Filled.Add, null, tint = Tone.ink, modifier = Modifier.size(26.dp))
                BarLabel(s.navMatch, Tone.ink)
            }
        }
    }
}

@Composable
private fun BarItem(icon: ImageVector, label: String, selected: Boolean, cover: Float, modifier: Modifier, onClick: () -> Unit) {
    val ink: Color = lerp(Tone.soft, Tone.ink, cover)
    Column(
        modifier.height(56.dp).clip(Ui.radius).selectable(selected, role = Role.Tab, onClick = onClick).padding(horizontal = Ui.xs),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, tint = ink, modifier = Modifier.size(24.dp))
        BarLabel(label, ink)
    }
}

/** Le libellé suit la police du système jusqu'à +15 %, puis se réduit s'il ne tient pas dans sa case. */
@Composable
private fun BarLabel(text: String, color: Color) {
    val scale = LocalDensity.current.fontScale
    val size = 15f * minOf(scale, 1.15f) / scale
    FitText(text, Ui.label.copy(fontSize = size.sp, lineHeight = (size * 1.2f).sp, letterSpacing = 0.sp), color)
}
