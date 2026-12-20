package com.example.finalsranktracker

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.finalsranktracker.ui.FitText
import com.example.finalsranktracker.ui.Tone
import com.example.finalsranktracker.ui.Ui
import kotlinx.coroutines.delay

private const val SPLASH_MS = 1200L

private val MASCOTS = intArrayOf(
    R.drawable.namatama_splash, R.drawable.namatama_38, R.drawable.namatama_36, R.drawable.namatama_35, R.drawable.namatama_39,
    R.drawable.namatama_41, R.drawable.namatama_28, R.drawable.namatama_26, R.drawable.namatama_22, R.drawable.namatama_18,
    R.drawable.namatama_12, R.drawable.namatama_11, R.drawable.namatama_10, R.drawable.namatama_9, R.drawable.namatama_7,
    R.drawable.namatama_3, R.drawable.namatama_29, R.drawable.namatama_19, R.drawable.namatama_14, R.drawable.namatama_24
)

/** Mascotte au hasard, différente des cinq dernières. */
private fun pickMascot(c: Context): Int {
    val prefs = c.getSharedPreferences("mascot_prefs", Context.MODE_PRIVATE)
    val recent = prefs.getString("recent", "")!!.split(",").mapNotNull { it.toIntOrNull() }
    val pick = MASCOTS.indices.filterNot { it in recent }.random()
    prefs.edit().putString("recent", (recent + pick).takeLast(5).joinToString(",")).apply()
    return MASCOTS[pick]
}

/** Écran de démarrage (désactivable) : 1,2 s, se passe d'un toucher, sans fausse barre de chargement. */
@Composable
internal fun SplashUI(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val mascot = remember { pickMascot(ctx) }
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(320, easing = FastOutSlowInEasing)) }
    LaunchedEffect(Unit) { delay(SPLASH_MS); onDismiss() }
    Column(
        Modifier.fillMaxSize().background(Tone.base).clickable(remember { MutableInteractionSource() }, indication = null, onClick = onDismiss).padding(Ui.xl),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Image(painterResource(mascot), null, Modifier.weight(1f, fill = false).size(300.dp).graphicsLayer { alpha = enter.value; translationY = (1 - enter.value) * 24.dp.toPx() })
        Spacer(Modifier.height(Ui.xl))
        FitText("THE FINALS", Ui.title.copy(fontSize = 60.sp, lineHeight = 60.sp), Tone.text)
        FitText("RANK TRACKER", Ui.heading.copy(letterSpacing = 4.sp), Tone.gold)
    }
}
