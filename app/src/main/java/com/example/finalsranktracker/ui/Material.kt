package com.example.finalsranktracker.ui

import com.example.finalsranktracker.R
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.RadialGradient
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

// ─────────────────────────────────────────────────────────────
// Matière des rangs et fond du jeu (halo et fumée) (règles : docs/DESIGN_SYSTEM.md, « Matière »)
// ─────────────────────────────────────────────────────────────

/** Réglage Android « Supprimer les animations » : les effets en boucle restent immobiles. */
internal fun animationsOff(context: Context): Boolean =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

/**
 * Matière d'une ligue, relevée sur ses logos : [look] dit comment le nom, le score et la jauge sont taillés (voir Carve.kt).
 * [face] et [bar] ne servent qu'avant la taille, le temps d'une image ou deux, et pendant qu'un score défile.
 * La teinte la plus sombre reste à 2,5:1 au moins sur [Tone.panel] : le chiffre se lit d'un coup d'œil.
 */
internal class RankMaterial(val id: String, stops: List<Pair<Float, Color>>, val look: CarveLook, val shine: Float) {
    val gem = look is GemLook
    val face: Brush = Brush.verticalGradient(*stops.toTypedArray())
    val bar: Brush = face
}

private fun c(argb: Long) = Color(argb)

/** Métal : face éclairée en haut, ligne d'horizon sombre au milieu de la lettre, reflet du sol en bas, brossage. */
private fun metal(id: String, stops: List<Pair<Float, Color>>, shine: Float = 0.6f) =
    RankMaterial(id, stops, MetalLook(stops.map { (p, col) -> p to col.toArgb() }), shine)

private fun metal(id: String, hi: Long, light: Long, mid: Long, dark: Long, reflect: Long, rim: Long) =
    metal(id, listOf(0f to c(hi), 0.36f to c(light), 0.5f to c(mid), 0.54f to c(dark), 0.8f to c(reflect), 1f to c(rim)))

internal fun rankMaterial(rankName: String): RankMaterial = when (rankName.substringBefore(" ")) {
    "Bronze" -> metal("bronze", 0xFFF8E1CD, 0xFFE0B18D, 0xFFBC805C, 0xFFAA6D4C, 0xFFD09C7A, 0xFFEFCAAB)
    "Silver" -> metal("silver", 0xFFFFFFFF, 0xFFDDE0E4, 0xFFACAFB5, 0xFF96999F, 0xFFC6C9CE, 0xFFF0F2F4)
    "Gold" -> metal("gold", 0xFFFFF6D0, 0xFFEFCF76, 0xFFC69938, 0xFFAE832C, 0xFFDAB259, 0xFFF8E29E)
    // Platine : chrome poli, horizon plus franc que l'argent brossé
    "Platinum" -> metal(
        "platinum",
        listOf(0f to c(0xFFFFFFFF), 0.42f to c(0xFFEEEEF0), 0.49f to c(0xFFC6C6C9), 0.5f to c(0xFF858488), 0.58f to c(0xFF929195), 0.82f to c(0xFFDCDCDF), 1f to c(0xFFFFFFFF)),
        shine = 0.7f
    )
    // Pierres : la face est un morceau du logo, là où il ne montre que la pierre (ni le « A », ni le chiffre)
    "Diamond" -> RankMaterial(
        "diamond",
        listOf(0f to c(0xFFFFFFFF), 0.35f to c(0xFFD8EDFB), 0.5f to c(0xFFA3CAEC), 0.56f to c(0xFF8DB7E2), 0.8f to c(0xFFC4DDF5), 1f to c(0xFFEDF7FF)),
        GemLook(0xFF26378C.toInt(), 0xFF8CAAF0.toInt(), 0xFFFAFCFF.toInt(), 0xFF8FE0FF.toInt(), R.drawable.ic_diamond_1, Rect(280, 200, 620, 300)), 0.9f
    )
    "Ruby" -> RankMaterial(
        "ruby",
        listOf(0f to c(0xFFFFC2CC), 0.35f to c(0xFFFF7088), 0.5f to c(0xFFE53A56), 0.56f to c(0xFFD22B47), 0.8f to c(0xFFEE5069), 1f to c(0xFFFF9AAC)),
        GemLook(0xFF2D000A.toInt(), 0xFFC80C28.toInt(), 0xFFFF8098.toInt(), 0xFFFF2A40.toInt(), R.drawable.ic_ruby, Rect(260, 620, 760, 760)), 0.8f
    )
    else -> metal("neutral", 0xFFFFFFFF, 0xFFE6E8EB, 0xFFBFC3CB, 0xFFAEB2BA, 0xFFD4D7DC, 0xFFF4F5F7)
}

// ── Brossage ────────────────────────────────────────────────

internal const val BRUSH_W = 256
internal const val BRUSH_H = 48

/** Rayures fines et horizontales du métal brossé, de -1 (sombre) à 1 (claire), qui se répètent sans couture. */
internal val brushedValues: FloatArray by lazy {
    val r = Random(11)
    val v = FloatArray(BRUSH_W * BRUSH_H)
    for (y in 0 until BRUSH_H) {
        val tone = r.nextFloat() * 2f - 1f
        val waves = List(3) { Triple(1 + r.nextInt(6), r.nextFloat() * 6.283f, 0.3f + r.nextFloat() * 0.4f) }
        for (x in 0 until BRUSH_W) {
            var s = tone * 0.55f
            for ((k, phase, amp) in waves) s += amp * 0.45f * sin(6.283f * k * x / BRUSH_W + phase)
            v[y * BRUSH_W + x] = s.coerceIn(-1f, 1f)
        }
    }
    v
}

private val brushedTexture: ImageBitmap by lazy {
    val px = IntArray(BRUSH_W * BRUSH_H) { i ->
        val s = brushedValues[i]
        ((kotlin.math.abs(s) * 70).toInt() shl 24) or (if (s > 0) 0xFFFFFF else 0x000000)
    }
    Bitmap.createBitmap(px, BRUSH_W, BRUSH_H, Bitmap.Config.ARGB_8888).asImageBitmap()
}

private fun brushedBrush(stretch: Float): Brush = ShaderBrush(
    BitmapShader(brushedTexture.asAndroidBitmap(), android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT)
        .apply { setLocalMatrix(Matrix().apply { setScale(stretch, 1f) }) }
)

// ── Reflet ──────────────────────────────────────────────────

/** Durée totale d'un passage : le reflet traverse le nom, puis le score, puis la jauge. */
internal const val GLINT_SPAN = 1.5f

/** Reflet qui passe sur le rang peu après l'ouverture ou un changement de rang, puis toutes les 8 s. Immobile si les animations sont coupées. */
@Composable
internal fun rememberGlint(key: Any?): Animatable<Float, AnimationVector1D> {
    val anim = remember { Animatable(0f) }
    val context = LocalContext.current
    LaunchedEffect(key) {
        if (animationsOff(context)) return@LaunchedEffect
        delay(600)
        while (true) {
            anim.snapTo(0f)
            anim.animateTo(GLINT_SPAN, tween((GLINT_SPAN * 1100).toInt(), easing = LinearEasing))
            delay(8000)
        }
    }
    return anim
}

/** Position du reflet sur un élément qui le reçoit [delay] plus tard ; 0 ou 1 : pas de reflet. */
internal fun glintAt(value: Float, delay: Float): Float = FastOutSlowInEasing.transform(((value - delay)).coerceIn(0f, 1f))

/** Bande de lumière en biais, de gauche à droite sur [left]..[left]+[width]. */
internal fun DrawScope.drawGlint(t: Float, strength: Float, band: Float, left: Float = 0f, width: Float = size.width, blend: BlendMode = BlendMode.SrcOver) {
    if (t <= 0f || t >= 1f) return
    val cx = left - band + (width + 2 * band) * t
    val c = Offset(cx, size.height / 2)
    val d = Offset(0.94f * band, 0.34f * band)
    drawRect(
        Brush.linearGradient(
            0f to Color.Transparent, 0.42f to Color.White.copy(alpha = strength * 0.35f), 0.5f to Color.White.copy(alpha = strength),
            0.58f to Color.White.copy(alpha = strength * 0.35f), 1f to Color.Transparent, start = c - d, end = c + d
        ),
        blendMode = blend
    )
}

/** Brossage d'une barre de métal (rien sur une pierre), avant la taille. */
internal fun DrawScope.drawGrain(m: RankMaterial, topLeft: Offset, size: Size, alpha: Float) {
    if (!m.gem) drawRect(brushedBrush(3f), topLeft, size, alpha = alpha)
}

// ── Fumée ───────────────────────────────────────────────────

private var smokeTile: ImageBitmap? = null

/**
 * Fond des menus du jeu : halo ardoise et fumée blanche très légère, en deux nappes qui dérivent à des vitesses différentes.
 * Tout est peint au quart de la résolution dans un calque gardé en mémoire, puis agrandi : pendant un glissement,
 * le fond ne coûte qu'une image à recopier. Peinte à pleine résolution, la fumée faisait passer les images de
 * glissement de 14 à 18 ms sur le Redmi Note 11 Pro. Elle avance d'un pas toutes les 100 ms, moins d'un pixel,
 * et s'arrête avec l'écran.
 */
@Composable
internal fun GameBackdrop(modifier: Modifier = Modifier) {
    val tile by produceState(smokeTile) { if (value == null) value = withContext(Dispatchers.Default) { smokeTexture() }.also { smokeTile = it } }
    val context = LocalContext.current
    val still = remember { animationsOff(context) }
    var seconds by remember { mutableFloatStateOf(0f) }
    if (!still) LaunchedEffect(Unit) {
        while (true) {
            withFrameMillis { seconds = it / 1000f } // Suspendu tant que l'app n'est pas à l'écran
            delay(100)
        }
    }
    val px = LocalDensity.current.density / BACKDROP_ZOOM // Un dp, en pixels du calque réduit
    val near = remember { Matrix() }
    val far = remember { Matrix() }
    Box(modifier.fillMaxSize().clipToBounds()) {
        Spacer(
            Modifier.fillMaxSize(1f / BACKDROP_ZOOM)
                .graphicsLayer {
                    // Légèrement plus grand que l'écran : l'arrondi du quart de taille ne laisse pas de bord vide
                    scaleX = BACKDROP_ZOOM * 1.01f; scaleY = BACKDROP_ZOOM * 1.01f
                    transformOrigin = TransformOrigin(0f, 0f)
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithCache {
                    val halo = ShaderBrush(RadialGradient(size.width / 2, size.height / 2, size.maxDimension / 2, Tone.glow.toArgb(), Tone.slate.toArgb(), android.graphics.Shader.TileMode.CLAMP))
                    val shader = { tile?.let { BitmapShader(it.asAndroidBitmap(), android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT) } }
                    val nearSmoke = shader(); val farSmoke = shader()
                    onDrawBehind {
                        drawRect(halo)
                        if (nearSmoke == null || farSmoke == null) return@onDrawBehind
                        // Nappe proche : grandes volutes, lentes ; nappe lointaine : plus fines, en sens inverse
                        drawSmoke(nearSmoke, near, texel = 3.4f * px, dx = seconds * 3f * px, dy = seconds * 0.8f * px, shift = 0f, alpha = 0.11f)
                        drawSmoke(farSmoke, far, texel = 2.1f * px, dx = seconds * -5f * px, dy = seconds * 1.4f * px, shift = 0.37f, alpha = 0.07f)
                    }
                }
        )
    }
}

private fun DrawScope.drawSmoke(shader: BitmapShader, m: Matrix, texel: Float, dx: Float, dy: Float, shift: Float, alpha: Float) {
    val period = SMOKE_TILE * texel
    m.setScale(texel, texel)
    m.postTranslate(shift * period - wrap(dx, period), shift * period - wrap(dy, period))
    shader.setLocalMatrix(m)
    drawRect(ShaderBrush(shader), alpha = alpha)
}

/** Le fond est peint au quart de la taille de l'écran : halo et fumée sont assez flous pour ne rien y perdre. */
private const val BACKDROP_ZOOM = 4f

private const val SMOKE_TILE = 128

private fun wrap(v: Float, period: Float) = ((v % period) + period) % period

/** Volutes : bruit fractal périodique déformé par lui-même, pour des filets plutôt que des taches. */
private fun smokeTexture(n: Int = SMOKE_TILE): ImageBitmap {
    val r = Random(23)
    class Grid(val p: Int) {
        val v = FloatArray(p * p) { r.nextFloat() }
        fun at(x: Float, y: Float): Float {
            val gx = x / n * p; val gy = y / n * p
            val x0 = floor(gx).toInt(); val y0 = floor(gy).toInt()
            val fx = gx - x0; val fy = gy - y0
            val sx = fx * fx * (3 - 2 * fx); val sy = fy * fy * (3 - 2 * fy)
            fun g(i: Int, j: Int) = v[Math.floorMod(j, p) * p + Math.floorMod(i, p)]
            val a = g(x0, y0) + (g(x0 + 1, y0) - g(x0, y0)) * sx
            val b = g(x0, y0 + 1) + (g(x0 + 1, y0 + 1) - g(x0, y0 + 1)) * sx
            return a + (b - a) * sy
        }
    }
    val detail = listOf(Grid(4) to 0.5f, Grid(8) to 0.25f, Grid(16) to 0.15f, Grid(32) to 0.1f)
    val warpX = listOf(Grid(4) to 0.65f, Grid(8) to 0.35f)
    val warpY = listOf(Grid(4) to 0.65f, Grid(8) to 0.35f)
    fun sum(o: List<Pair<Grid, Float>>, x: Float, y: Float) = o.fold(0f) { acc, (g, a) -> acc + g.at(x, y) * a }
    val px = IntArray(n * n)
    for (y in 0 until n) for (x in 0 until n) {
        val qx = sum(warpX, x.toFloat(), y.toFloat()) - 0.5f
        val qy = sum(warpY, x.toFloat(), y.toFloat()) - 0.5f
        val v = sum(detail, x + 48f * qx, y + 48f * qy)
        val k = ((v - 0.47f) / 0.3f).coerceIn(0f, 1f)
        val a = (k * k * (3 - 2 * k) * 255).toInt()
        px[y * n + x] = (a shl 24) or 0xFFFFFF
    }
    return Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888).asImageBitmap()
}
